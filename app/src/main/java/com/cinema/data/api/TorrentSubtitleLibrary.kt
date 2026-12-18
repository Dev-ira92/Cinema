package com.cinema.data.api

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Search results downloaded into app-private persistent storage for offline torrent playback. */
object TorrentSubtitleLibrary {
    data class Item(
        val localUri: String,
        val label: String,
        val language: String,
        val source: String
    )

    private const val PREFS = "torrent_subtitle_library"
    private const val INDEX = "items"

    private fun key(tmdbId: String, season: Int?, episode: Int?) = "$tmdbId|${season ?: 0}|${episode ?: 0}"
    private fun safe(value: String) = value.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").take(70).ifBlank { "subtitle" }

    fun saved(context: Context, tmdbId: String, season: Int?, episode: Int?): List<Item> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key(tmdbId, season, episode), null)
            ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val path = o.optString("path")
            if (path.isBlank() || !File(path).isFile) return@mapNotNull null
            Item("file://$path", o.optString("label", "زیرنویس"), o.optString("lang", ""), o.optString("source", "Local"))
        }
    }

    private fun persistIndex(context: Context, tmdbId: String, season: Int?, episode: Int?, items: List<Item>) {
        val arr = JSONArray()
        items.forEach { item ->
            val path = Uri.parse(item.localUri).path ?: return@forEach
            arr.put(JSONObject().put("path", path).put("label", item.label).put("lang", item.language).put("source", item.source))
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(key(tmdbId, season, episode), arr.toString()).apply()
    }

    private fun keep(context: Context, tmdbId: String, season: Int?, episode: Int?, label: String,
                     lang: String, source: String, vtt: String): Item? = runCatching {
        if (!vtt.startsWith("WEBVTT")) return null
        val dir = File(context.filesDir, "torrent_subtitles/library").apply { mkdirs() }
        val digest = MessageDigest.getInstance("SHA-256").digest("$tmdbId|$season|$episode|$label|$lang".toByteArray())
            .joinToString("") { "%02x".format(it) }
        val file = File(dir, "${safe(label)}_$digest.vtt")
        if (!file.exists() || file.length() == 0L) file.writeText(vtt, Charsets.UTF_8)
        Item("file://${file.absolutePath}", label.ifBlank { "زیرنویس $lang" }, lang, source)
    }.getOrNull()

    /** Uses only the existing free TSDB and Wyzie sources; no account, key or paid API. */
    suspend fun search(
        context: Context, tmdbId: String, season: Int?, episode: Int?, releaseTitle: String,
        preferredLanguage: String
    ): List<Item> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (tmdbId.isBlank()) return@withContext saved(context, tmdbId, season, episode)
        val old = saved(context, tmdbId, season, episode).toMutableList()
        val found = old.toMutableList()
        val languages = listOf(preferredLanguage, "fa", "en").filter { it.isNotBlank() }.distinct().take(3)

        for (lang in languages) {
            runCatching {
                val result = TsdbApi.fetch(context, tmdbId, season, episode, lang, releaseTitle, maxFiles = 2)
                result.subtitles.forEach { sub ->
                    val path = Uri.parse(sub.localUri).path ?: return@forEach
                    val vtt = runCatching { File(path).takeIf { it.isFile }?.readText(Charsets.UTF_8) }.getOrNull() ?: return@forEach
                    keep(context, tmdbId, season, episode, sub.label, sub.lang, "TSDB", vtt)?.let(found::add)
                }
            }
            runCatching {
                WyzieApi.search(tmdbId, season, episode, lang, releaseTitle).take(3).forEach { sub ->
                    val cached = SubtitleFileCache.download(context, sub.url, sub.label, sub.lang, sub.format) ?: return@forEach
                    val path = Uri.parse(cached.localUri).path ?: return@forEach
                    val vtt = runCatching { File(path).takeIf { it.isFile }?.readText(Charsets.UTF_8) }.getOrNull() ?: return@forEach
                    keep(context, tmdbId, season, episode, sub.label, sub.lang, "Wyzie", vtt)?.let(found::add)
                }
            }
        }
        val unique = found.distinctBy { it.localUri }.take(20)
        persistIndex(context, tmdbId, season, episode, unique)
        unique
    }
}
