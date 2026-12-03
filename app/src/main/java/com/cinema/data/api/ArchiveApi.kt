package com.cinema.data.api

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ArchiveResult(val id: String, val title: String, val year: String)

data class ArchiveDetail(
    val id: String,
    val videos: List<ArchiveVideo>,
    val subtitles: List<ArchiveVideo>
)

data class ArchiveVideo(val name: String, val size: Long, val url: String)

/**
 * Internet Archive (archive.org): legal, mostly public-domain films and series.
 * Files are plain MP4/MKV/WebM, so they stream directly and download without a torrent client.
 */
object ArchiveApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val VIDEO_EXT = listOf(".mp4", ".m4v", ".mkv", ".webm")
    private val SUB_EXT = listOf(".srt", ".vtt")

    /** Returns null on a network error, an empty list when nothing matches. */
    suspend fun search(title: String, year: String = ""): List<ArchiveResult>? = withContext(Dispatchers.IO) {
        val clean = title.replace(Regex("[\"():\\[\\]{}\\\\/]"), " ").replace(Regex("\\s+"), " ").trim()
        if (clean.isBlank()) return@withContext emptyList()
        runCatching {
            val url = "https://archive.org/advancedsearch.php".toHttpUrl().newBuilder()
                .addQueryParameter("q", "title:(\"$clean\") AND mediatype:(movies)")
                .addQueryParameter("fl[]", "identifier")
                .addQueryParameter("fl[]", "title")
                .addQueryParameter("fl[]", "year")
                .addQueryParameter("sort[]", "downloads desc")
                .addQueryParameter("rows", "15")
                .addQueryParameter("page", "1")
                .addQueryParameter("output", "json")
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) error("http ${resp.code}")
                val docs = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("response")?.optJSONArray("docs") ?: return@use emptyList<ArchiveResult>()
                (0 until docs.length()).mapNotNull { i ->
                    val d = docs.optJSONObject(i) ?: return@mapNotNull null
                    val id = d.optString("identifier").ifBlank { return@mapNotNull null }
                    ArchiveResult(id, first(d.opt("title")).ifBlank { id }, first(d.opt("year")))
                }
            }
        }.getOrNull()
    }

    /** Lists playable video files and subtitle files of one archive item. Null on network error. */
    suspend fun details(id: String): ArchiveDetail? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("https://archive.org/metadata/${Uri.encode(id)}").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("http ${resp.code}")
                val files = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files") ?: JSONArray()
                val videos = mutableListOf<ArchiveVideo>()
                val subs = mutableListOf<ArchiveVideo>()
                for (i in 0 until files.length()) {
                    val f = files.optJSONObject(i) ?: continue
                    val name = f.optString("name")
                    val lower = name.lowercase()
                    val size = f.optString("size").toLongOrNull() ?: 0L
                    val item = ArchiveVideo(name, size, "https://archive.org/download/$id/${Uri.encode(name, "/")}")
                    when {
                        VIDEO_EXT.any { lower.endsWith(it) } -> videos += item
                        SUB_EXT.any { lower.endsWith(it) } -> subs += item
                    }
                }
                ArchiveDetail(id, videos.sortedByDescending { it.size }.take(6), subs.take(8))
            }
        }.getOrNull()
    }

    private fun first(v: Any?): String = when (v) {
        is JSONArray -> if (v.length() > 0) v.optString(0) else ""
        null -> ""
        else -> v.toString()
    }
}
