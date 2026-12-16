package com.cinema.data.api

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** One subtitle file from TSDB, ready to be handed to ExoPlayer ([localUri] is a file:// WebVTT). */
data class TsdbSubtitle(val localUri: String, val lang: String, val label: String)

/**
 * [subtitles] are ready local files. When the wanted language does not exist but English does,
 * [live] translates the English cues while the film plays; its finished result is saved to [liveCache].
 */
class TsdbResult(val subtitles: List<TsdbSubtitle>, val live: LiveTranslation?, val liveCache: File?)

/**
 * Subtitles from https://thesubtitledb.org (free, no key).
 *
 * Search:   GET https://api.thesubtitledb.org/v1/by-tmdb/movie/{tmdbId}?lang=xx
 *           (TV: see [searchUrl]; the exact episode path is a best guess, see NOTE).
 * Each result is downloaded, converted to WebVTT and cached in cacheDir/subs, so ExoPlayer
 * always receives a clean local .vtt file. When the wanted language is missing, the best
 * English file is translated line by line ([SubtitleTranslator]).
 *
 * NOTE: the public docs are rendered by JavaScript and could not be read while writing this,
 * so field names are read tolerantly (several spellings) and the download URL is tried in
 * several forms. If TSDB changes or differs, only [parseItems] / [downloadCandidates] need edits.
 * Everything is best effort: any failure returns an empty list and playback is never blocked.
 */
object TsdbApi {
    private const val BASE = "https://api.thesubtitledb.org/v1"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private class Item(val name: String, val format: String, val duration: String, val urls: List<String>)

    private fun searchUrl(tmdbId: String, season: Int?, episode: Int?, lang: String): String {
        val path = if (season != null && episode != null)
            "$BASE/by-tmdb/tv/$tmdbId/$season/$episode" else "$BASE/by-tmdb/movie/$tmdbId"
        return path.toHttpUrl().newBuilder().addQueryParameter("lang", lang).build().toString()
    }

    private fun get(url: String): String? = runCatching {
        client.newCall(Request.Builder().url(url).header("User-Agent", "Cinema/1.0").build())
            .execute().use { r -> if (r.isSuccessful) r.body?.string() else null }
    }.getOrNull()

    /** Accepts [..], {"files":[..]}, {"results":[..]}, {"subtitles":[..]} or {"data":[..]}. */
    private fun parseItems(body: String): List<Item> = parseItemsRaw(body).also { items ->
        // Helps to fix the field names if the real answer differs from what is expected here:
        // adb logcat -s CinemaSubs
        if (items.isEmpty()) Log.w("CinemaSubs", "TSDB: no files read from: " + body.take(400))
        else if (items.first().urls.isEmpty()) Log.w("CinemaSubs", "TSDB: no download address in: " + body.take(400))
    }

    private fun parseItemsRaw(body: String): List<Item> {
        val t = body.trim()
        val arr: JSONArray = runCatching {
            if (t.startsWith("[")) JSONArray(t) else {
                val o = JSONObject(t)
                listOf("files", "results", "subtitles", "data", "items")
                    .firstNotNullOfOrNull { o.optJSONArray(it) } ?: JSONArray()
            }
        }.getOrDefault(JSONArray())
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            fun s(vararg k: String) = k.firstNotNullOfOrNull { o.optString(it).takeIf { v -> v.isNotBlank() && v != "null" } }.orEmpty()
            val id = s("id", "file_id", "subtitle_id", "uuid", "hash")
            val direct = listOf(s("url"), s("download_url"), s("download"), s("link"), s("file"), s("path"))
                .filter { it.startsWith("http") }
            val guesses = if (id.isNotBlank()) listOf(
                "$BASE/download/$id", "$BASE/files/$id", "$BASE/subtitle/$id", "$BASE/subtitles/$id/download"
            ) else emptyList()
            Item(
                name = s("name", "file_name", "filename", "release", "title"),
                format = s("format", "ext", "type").lowercase().ifBlank { "srt" },
                duration = s("duration", "length"),
                urls = direct + guesses
            )
        }
    }

    /** Ranks by closeness to the playing release name, preferring non-HI and srt. */
    private fun rank(items: List<Item>, release: String): List<Item> {
        val words = release.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 }.toSet()
        fun score(i: Item): Int {
            val n = i.name.lowercase().split(Regex("[^a-z0-9]+")).toSet()
            return words.count { it in n } * 3 + (if (i.format == "srt") 1 else 0)
        }
        return items.sortedByDescending { score(it) }
    }

    private fun cacheFile(context: Context, key: String): File {
        val dir = File(context.cacheDir, "subs").apply { mkdirs() }
        val h = MessageDigest.getInstance("MD5").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, "$h.vtt")
    }

    private fun downloadAndConvert(item: Item): String? {
        fun download(url: String): String? = runCatching {
            client.newCall(Request.Builder().url(url).header("User-Agent", "Cinema/1.0").build())
                .execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body ?: return@use null
                    if (body.contentLength() > 12L * 1024L * 1024L) return@use null
                    val bytes = body.bytes()
                    if (bytes.isEmpty() || bytes.size > 12 * 1024 * 1024) return@use null
                    SubtitleConverter.decode(bytes, body.contentType()?.charset()?.name())
                }
        }.getOrNull()

        for (u in item.urls) {
            val raw = download(u) ?: continue
            // Some endpoints answer with JSON that holds the real link.
            val text = if (raw.trimStart().startsWith("{")) {
                val link = runCatching { JSONObject(raw).optString("url").ifBlank { JSONObject(raw).optString("link") } }.getOrDefault("")
                if (link.startsWith("http")) download(link) ?: continue else continue
            } else raw
            val vtt = SubtitleConverter.toVtt(text, item.format)
            if (vtt != null) return vtt
        }
        return null
    }

    /**
     * Returns local WebVTT files for [lang] (best match first). If none exists and
     * [translateFrom] language has results, that file is translated to [lang].
     */
    suspend fun fetch(
        context: Context, tmdbId: String, season: Int?, episode: Int?,
        lang: String, release: String = "", maxFiles: Int = 2
    ): TsdbResult = withContext(Dispatchers.IO) {
        runCatching {
            val out = mutableListOf<TsdbSubtitle>()
            var live: LiveTranslation? = null
            var liveCache: File? = null

            suspend fun load(l: String, translateTo: String?): List<TsdbSubtitle> {
                val body = get(searchUrl(tmdbId, season, episode, l)) ?: return emptyList()
                val ranked = rank(parseItems(body), release).take(4)
                val res = mutableListOf<TsdbSubtitle>()
                for (item in ranked) {
                    if (res.size >= maxFiles) break
                    val key = "$tmdbId-$season-$episode-$l-${translateTo ?: l}-${item.name}"
                    val f = cacheFile(context, key)
                    if (!f.exists() || f.length() == 0L) {
                        var vtt = downloadAndConvert(item) ?: continue
                        if (translateTo != null) vtt = SubtitleTranslator.translateVtt(vtt, translateTo) ?: continue
                        f.writeText(vtt)
                    }
                    val code = translateTo ?: l
                    val tag = if (translateTo != null) " (ترجمه خودکار)" else ""
                    res += TsdbSubtitle("file://${f.absolutePath}", code, (item.name.ifBlank { code }) + tag)
                }
                return res
            }

            if (lang.isNotBlank()) out += load(lang, null)
            if (lang.isNotBlank() && lang != "en" && out.isEmpty()) {
                // No file in the wanted language: translate the English one live while the film plays.
                val body = get(searchUrl(tmdbId, season, episode, "en"))
                val ranked = if (body != null) rank(parseItems(body), release).take(4) else emptyList()
                for (item in ranked) {
                    val tFile = cacheFile(context, "$tmdbId-$season-$episode-en-$lang-${item.name}")
                    if (tFile.exists() && tFile.length() > 0L) {                 // translated earlier: instant
                        out += TsdbSubtitle("file://${tFile.absolutePath}", lang, item.name.ifBlank { lang } + " (ترجمه خودکار)")
                        break
                    }
                    val oFile = cacheFile(context, "$tmdbId-$season-$episode-en-en-${item.name}")
                    val vtt = if (oFile.exists() && oFile.length() > 0L) oFile.readText()
                              else downloadAndConvert(item)?.also { oFile.writeText(it) }
                    if (vtt != null) {
                        val lt = LiveTranslation(vtt, lang)
                        if (!lt.isEmpty) { live = lt; liveCache = tFile }
                        break
                    }
                }
            }
            if (lang != "en") out += load("en", null).take(1)
            TsdbResult(out.distinctBy { it.localUri }, live, liveCache)
        }.getOrDefault(TsdbResult(emptyList(), null, null))
    }
}
