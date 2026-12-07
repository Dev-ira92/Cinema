package com.cinema.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class TorrentOption(
    val quality : String,
    val type    : String,
    val size    : String,
    val seeds   : Int,
    val magnet  : String,
    val source  : String,
)

object TorrentApi {

    private val client = OkHttpClient()

    suspend fun forMovie(imdbId: String, title: String): List<TorrentOption>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://yts.mx/api/v2/list_movies.json?query_term=${imdbId.ifBlank { enc(title) }}&limit=20"
                val body = client.newCall(Request.Builder().url(url).build()).execute()
                    .use { it.body?.string() } ?: return@runCatching emptyList()
                val movies = JSONObject(body)
                    .getJSONObject("data")
                    .optJSONArray("movies") ?: return@runCatching emptyList()
                val result = mutableListOf<TorrentOption>()
                for (i in 0 until movies.length()) {
                    val torrents = movies.getJSONObject(i).optJSONArray("torrents") ?: continue
                    for (j in 0 until torrents.length()) {
                        val t = torrents.getJSONObject(j)
                        result += TorrentOption(
                            quality = t.optString("quality"),
                            type    = t.optString("type", "web"),
                            size    = t.optString("size", ""),
                            seeds   = t.optInt("seeds", 0),
                            magnet  = buildMagnet(t.optString("hash"), title),
                            source  = "YTS",
                        )
                    }
                }
                result.sortedByDescending { it.seeds }
            }.getOrNull()
        }

    suspend fun forTv(
        imdbId  : String,
        title   : String,
        season  : Int,
        episode : Int,
    ): List<TorrentOption>? = withContext(Dispatchers.IO) {
        runCatching {
            val q = "$title S%02dE%02d".format(season, episode)
            searchSeedmivo(q) ?: emptyList()
        }.getOrNull()
    }

    suspend fun forAnime(title: String, episode: Int?, trusted: Boolean): List<TorrentOption>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val q   = if (episode != null) "$title $episode" else title
                val url = "https://nyaa.si/?f=${if (trusted) "2" else "0"}&c=1_2&q=${enc(q)}&page=rss"
                val body = client.newCall(Request.Builder().url(url).build()).execute()
                    .use { it.body?.string() } ?: return@runCatching null
                parseNyaaRss(body)
            }.getOrNull()
        }

    // ── Seedmivo ──────────────────────────────────────────────────────────────

    private suspend fun searchSeedmivo(query: String): List<TorrentOption>? =
        runCatching {
            val url  = "https://seedmivo.st/api/search?q=${enc(query)}&limit=15"
            val body = client.newCall(Request.Builder().url(url).build()).execute()
                .use { it.body?.string() } ?: return@runCatching null
            val arr  = JSONArray(body)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                TorrentOption(
                    quality = obj.optString("quality", ""),
                    type    = obj.optString("type", ""),
                    size    = obj.optString("size", ""),
                    seeds   = obj.optInt("seeds", 0),
                    magnet  = obj.optString("magnet", ""),
                    source  = "Seedmivo",
                )
            }.filter { it.magnet.startsWith("magnet:") }
        }.getOrNull()

    // ── NYAA RSS parser ───────────────────────────────────────────────────────

    private fun parseNyaaRss(xml: String): List<TorrentOption> {
        val result = mutableListOf<TorrentOption>()
        val items  = xml.split("<item>").drop(1)
        for (item in items) {
            val title  = item.substringAfterTagOrBlank("title")
            val magnet = item.substringAfterTagOrBlank("nyaa:infoHash")
                .let { if (it.isNotBlank()) buildMagnet(it, title) else "" }
                .ifBlank { item.substringAfterTagOrBlank("link") }
            val seeds  = item.substringAfterTagOrBlank("nyaa:seeders").toIntOrNull() ?: 0
            val size   = item.substringAfterTagOrBlank("nyaa:size")
            if (magnet.startsWith("magnet:")) {
                result += TorrentOption("", "anime", size, seeds, magnet, "NYAA")
            }
        }
        return result.sortedByDescending { it.seeds }
    }

    private fun String.substringAfterTagOrBlank(tag: String): String =
        substringAfter("<$tag>", "").substringBefore("</$tag>").trim()
            .removePrefix("<![CDATA[").removeSuffix("]]>").trim()

    private fun buildMagnet(hash: String, name: String): String {
        if (hash.startsWith("magnet:")) return hash
        val trackers = listOf(
            "udp://open.demonii.com:1337/announce",
            "udp://tracker.openbittorrent.com:80",
            "udp://tracker.coppersurfer.tk:6969",
            "udp://glotorrents.pw:6969/announce",
        )
        val dn = enc(name)
        val tr = trackers.joinToString("") { "&tr=${enc(it)}" }
        return "magnet:?xt=urn:btih:$hash&dn=$dn$tr"
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
