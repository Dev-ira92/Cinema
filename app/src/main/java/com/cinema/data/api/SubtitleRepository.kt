package com.cinema.data.api

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/** Caches metadata for five minutes and stores downloaded WebVTT files in app-private storage. */
class SubtitleRepository(
    private val api: SubtitleApi = SubtitleApi(),
    private val cacheTtlMs: Long = 300_000L,
    private val appContext: Context? = null
) {
    private data class Cached(val at: Long, val result: SubtitleLookupResult)
    companion object { private val lookupCache = ConcurrentHashMap<String, Cached>() }

    suspend fun lookup(videoId: VideoId, lang: String): SubtitleLookupResult = withContext(Dispatchers.IO) {
        val key = "$videoId|$lang"
        val now = System.currentTimeMillis()
        lookupCache[key]?.takeIf { now - it.at < cacheTtlMs }?.let { return@withContext it.result }
        val result = when (videoId) {
            is VideoId.Imdb -> api.lookupByImdb(videoId.id, lang, videoId.season, videoId.episode)
            is VideoId.Tmdb -> api.lookupByTmdb(videoId.id, videoId.type, lang, videoId.season, videoId.episode)
            is VideoId.ReleaseName -> api.lookupByReleaseName(videoId.name, lang)
            is VideoId.Title -> api.searchByTitle(videoId.query, lang)
        }
        lookupCache[key] = Cached(now, result)
        result
    }

    fun rank(items: List<SubtitleItem>, preferredLanguage: String, playerFormat: String = "vtt", wantsHi: Boolean = false): List<SubtitleItem> =
        items.sortedWith(compareByDescending<SubtitleItem> { it.language.equals(preferredLanguage, true) }
            .thenByDescending { it.format.equals(playerFormat, true) || (playerFormat == "vtt" && it.format.equals("vtt", true)) }
            .thenBy { if (wantsHi) !it.hearingImpaired else it.hearingImpaired })

    suspend fun downloadSubtitle(context: Context, item: SubtitleItem, format: String = "vtt"): SubtitleFile? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = api.downloadSubtitle(item.downloadUrl.ifBlank { "https://api.thesubtitledb.org/get/${item.id}" }, format)
            require(bytes.isNotEmpty()) { "Empty subtitle" }
            val raw = SubtitleConverter.decode(bytes)
            val vtt = if (format == "vtt") {
                if (raw.trimStart().startsWith("WEBVTT")) raw else SubtitleConverter.toVtt(raw, item.format)
            } else SubtitleConverter.toVtt(raw, item.format)
            require(!vtt.isNullOrBlank() && vtt.startsWith("WEBVTT")) { "Invalid subtitle content" }
            val digest = MessageDigest.getInstance("SHA-256").digest("${item.id}|$format".toByteArray()).joinToString("") { "%02x".format(it) }
            val dir = File(context.filesDir, "subtitles/tsdb").apply { mkdirs() }
            val file = File(dir, "$digest.vtt")
            if (!file.exists() || file.length() == 0L) file.writeText(vtt, Charsets.UTF_8)
            SubtitleFile("file://${file.absolutePath}", file.absolutePath, item.language, "vtt", item.releaseName, item.hearingImpaired)
        }.getOrNull()
    }

    suspend fun searchAndDownload(context: Context, videoId: VideoId, lang: String, maxFiles: Int = 8): List<SubtitleFile> = withContext(Dispatchers.IO) {
        val result = runCatching { lookup(videoId, lang) }.getOrNull() ?: return@withContext emptyList()
        val downloaded = rank(result.items, lang).take(maxFiles).mapNotNull { item -> downloadSubtitle(context, item) }
        persistSaved(context, videoId, downloaded)
        downloaded
    }

    fun saved(context: Context, videoId: VideoId): List<SubtitleFile> {
        val raw = context.getSharedPreferences("tsdb_subtitles", Context.MODE_PRIVATE)
            .getString(storageKey(videoId), null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val path = item.optString("path")
            val file = File(path)
            if (!file.isFile || file.length() == 0L) return@mapNotNull null
            SubtitleFile("file://${file.absolutePath}", file.absolutePath, item.optString("language", "und"), "vtt", item.optString("release"), item.optBoolean("hi"))
        }
    }

    private fun persistSaved(context: Context, videoId: VideoId, files: List<SubtitleFile>) {
        val array = JSONArray()
        files.forEach { file ->
            array.put(JSONObject().put("path", file.localPath).put("language", file.language)
                .put("release", file.releaseName).put("hi", file.hearingImpaired))
        }
        context.getSharedPreferences("tsdb_subtitles", Context.MODE_PRIVATE).edit()
            .putString(storageKey(videoId), array.toString()).apply()
    }

    private fun storageKey(videoId: VideoId): String = MessageDigest.getInstance("SHA-256")
        .digest(videoId.toString().toByteArray()).joinToString("") { "%02x".format(it) }

    suspend fun fetchSubtitleForVideo(videoId: VideoId, lang: String): Result<SubtitleFile> = withContext(Dispatchers.IO) {
        val context = appContext ?: return@withContext Result.failure(IllegalStateException("Create SubtitleRepository with an application Context"))
        runCatching {
            val results = searchAndDownload(context, videoId, lang, 20)
            results.firstOrNull() ?: throw IllegalStateException("No matching subtitle found")
        }
    }

    suspend fun fetchSubtitleForVideo(context: Context, videoId: VideoId, lang: String): Result<SubtitleFile> =
        SubtitleRepository(api, cacheTtlMs, context.applicationContext).fetchSubtitleForVideo(videoId, lang)
}
