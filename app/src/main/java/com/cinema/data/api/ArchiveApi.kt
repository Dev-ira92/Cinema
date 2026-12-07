package com.cinema.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class ArchiveResult(val id: String, val title: String, val year: String)
data class ArchiveVideo(val name: String, val url: String, val size: Long)
data class ArchiveDetail(val videos: List<ArchiveVideo>, val subtitles: List<ArchiveVideo>)

object ArchiveApi {

    private val client = OkHttpClient()

    suspend fun search(title: String, year: String): List<ArchiveResult>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val q   = "${title.take(60)} ${year.take(4)}".trim()
                val url = "https://archive.org/advancedsearch.php?q=${q.urlEncode()}" +
                    "&fl=identifier,title,year&rows=12&output=json&mediatype=movies"
                val body = client.newCall(Request.Builder().url(url).build()).execute()
                    .use { it.body?.string() } ?: return@runCatching null
                val docs = JSONObject(body).getJSONObject("response").getJSONArray("docs")
                (0 until docs.length()).map { i ->
                    val d = docs.getJSONObject(i)
                    ArchiveResult(
                        id    = d.optString("identifier"),
                        title = d.optString("title", title),
                        year  = d.optString("year"),
                    )
                }
            }.getOrNull()
        }

    suspend fun details(id: String): ArchiveDetail? =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = client.newCall(
                    Request.Builder().url("https://archive.org/metadata/$id").build()
                ).execute().use { it.body?.string() } ?: return@runCatching null

                val files = JSONObject(body).optJSONArray("files") ?: return@runCatching null
                val base  = "https://archive.org/download/$id"
                val videos = mutableListOf<ArchiveVideo>()
                val subs   = mutableListOf<ArchiveVideo>()

                for (i in 0 until files.length()) {
                    val f    = files.getJSONObject(i)
                    val name = f.optString("name")
                    val size = f.optLong("size", 0L)
                    val ext  = name.substringAfterLast('.').lowercase()
                    val url  = "$base/${name.urlEncode()}"
                    when {
                        ext in setOf("mp4", "mkv", "avi", "ogv", "webm") ->
                            videos += ArchiveVideo(name, url, size)
                        ext in setOf("srt", "vtt", "sub") ->
                            subs += ArchiveVideo(name, url, size)
                    }
                }
                ArchiveDetail(videos, subs)
            }.getOrNull()
        }

    private fun String.urlEncode() =
        java.net.URLEncoder.encode(this, "UTF-8").replace("+", "%20")
}
