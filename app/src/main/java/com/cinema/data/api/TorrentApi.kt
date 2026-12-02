package com.cinema.data.api

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One downloadable torrent for a movie. */
data class TorrentOption(
    val quality: String,
    val type   : String,
    val size   : String,
    val seeds  : Int,
    val magnet : String
)

/**
 * Looks up torrents for a movie by IMDb id (YTS public API, movies only) and builds magnet links.
 * Returns null when no mirror could be reached (network error), an empty list when the movie has no torrents.
 */
object TorrentApi {
    private val MIRRORS = listOf("https://yts.mx", "https://yts.lt", "https://yts.am")

    private val TRACKERS = listOf(
        "udp://open.demonii.com:1337/announce",
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://tracker.openbittorrent.com:80",
        "udp://tracker.coppersurfer.tk:6969",
        "udp://p4p.arenabg.com:1337",
        "udp://tracker.leechers-paradise.org:6969"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun forMovie(imdbId: String, title: String): List<TorrentOption>? =
        withContext(Dispatchers.IO) {
            for (host in MIRRORS) {
                val result = runCatching { query(host, imdbId, title) }.getOrNull()
                if (result != null) return@withContext result
            }
            null
        }

    private fun query(host: String, imdbId: String, title: String): List<TorrentOption> {
        val req = Request.Builder()
            .url("$host/api/v2/list_movies.json?query_term=$imdbId&limit=5")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("http ${resp.code}")
            val data   = JSONObject(resp.body?.string().orEmpty()).optJSONObject("data")
            val movies = data?.optJSONArray("movies") ?: return emptyList()
            val out = mutableListOf<TorrentOption>()
            for (i in 0 until movies.length()) {
                val m = movies.getJSONObject(i)
                if (!m.optString("imdb_code").equals(imdbId, ignoreCase = true)) continue
                val torrents = m.optJSONArray("torrents") ?: continue
                for (j in 0 until torrents.length()) {
                    val t    = torrents.getJSONObject(j)
                    val hash = t.optString("hash")
                    if (hash.isBlank()) continue
                    out += TorrentOption(
                        quality = t.optString("quality"),
                        type    = t.optString("type"),
                        size    = t.optString("size"),
                        seeds   = t.optInt("seeds"),
                        magnet  = magnet(hash, m.optString("title_long").ifBlank { title })
                    )
                }
            }
            return out
        }
    }

    private fun magnet(hash: String, name: String): String =
        buildString {
            append("magnet:?xt=urn:btih:").append(hash)
            append("&dn=").append(Uri.encode(name))
            TRACKERS.forEach { append("&tr=").append(Uri.encode(it)) }
        }
}
