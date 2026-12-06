package com.cinema.data.api

import android.net.Uri
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** یک نتیجه‌ی تورنت قابل دانلود / پخش */
data class TorrentOption(
    val quality : String,
    val type    : String,
    val size    : String,
    val seeds   : Int,
    val magnet  : String,
    val source  : String = "YTS"
)

/**
 * جستجوی موازی در ۶ منبع:
 *   YTS      — API رسمی         (فیلم)
 *   EZTV     — API رسمی         (سریال)
 *   1337x    — scrape HTML       (فیلم + سریال)
 *   Seedmivo — scrape HTML       (فیلم + سریال)
 *   TorrentGalaxy — scrape HTML  (فیلم + سریال)
 *   LimeTorrents  — scrape HTML  (فیلم + سریال)
 *
 * null = هیچ منبعی reach نشد. لیست خالی = reach شد ولی نتیجه‌ای نبود.
 */
object TorrentApi {

    // ── YTS mirrors ───────────────────────────────────────────────────────────
    private val YTS_MIRRORS = listOf("https://yts.mx", "https://yts.lt", "https://yts.am")

    // ── EZTV mirrors ──────────────────────────────────────────────────────────
    private val EZTV_MIRRORS = listOf("https://eztv.re", "https://eztv.wf", "https://eztv.yt")

    // ── 1337x mirrors ─────────────────────────────────────────────────────────
    private val X1337_MIRRORS = listOf(
        "https://www.1337x.to",
        "https://1337x.to",
        "https://www.1337xx.to"
    )

    // ── TorrentGalaxy mirrors ─────────────────────────────────────────────────
    private val TGX_MIRRORS = listOf(
        "https://torrentgalaxy.to",
        "https://torrentgalaxy.mx"
    )

    // ── NYAA mirrors ──────────────────────────────────────────────────────────
    private val NYAA_MIRRORS = listOf("https://nyaa.si", "https://nyaa.land")

    // ── LimeTorrents mirrors ──────────────────────────────────────────────────
    private val LIME_MIRRORS = listOf(
        "https://www.limetorrents.lol",
        "https://limetorrents.cc",
        "https://limetorrent.ws"
    )

    // ── trackers مشترک برای ساخت magnet ──────────────────────────────────────
    private val TRACKERS = listOf(
        "udp://open.demonii.com:1337/announce",
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://tracker.openbittorrent.com:80",
        "udp://p4p.arenabg.com:1337",
        "udp://tracker.leechers-paradise.org:6969",
        "udp://exodus.desync.com:6969/announce",
        "udp://tracker.internetwarriors.net:1337/announce"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                    )
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()
            )
        }
        .build()

    // ── Public API ────────────────────────────────────────────────────────────

    suspend fun forMovie(imdbId: String, title: String): List<TorrentOption>? =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val yts   = async { runCatching { queryYts(imdbId, title) }.getOrNull() }
                val seed  = async { runCatching { querySeedmivo(title, isTv = false) }.getOrNull() }
                val x1337 = async { runCatching { query1337x(title, isTv = false) }.getOrNull() }
                val tgx   = async { runCatching { queryTorrentGalaxy(title, isTv = false) }.getOrNull() }
                val lime  = async { runCatching { queryLime(title, isTv = false) }.getOrNull() }

                val results = listOf(yts, seed, x1337, tgx, lime).awaitAll()
                if (results.all { it == null }) null
                else results.filterNotNull().flatten()
                    .sortedByDescending { it.seeds }
                    .distinctBy { it.magnet }
            }
        }

    /**
     * جستجو در NYAA برای انیمه.
     * title = نام انگلیسی یا رومانیزه‌شده‌ی انیمه
     * episode = null → همه اپیزودها / batch
     * trusted = فقط آپلودرهای تأییدشده (f=2)
     */
    suspend fun forAnime(title: String, episode: Int? = null, trusted: Boolean = true): List<TorrentOption>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val query = if (episode != null) "$title %02d".format(episode) else title
                queryNyaa(query, trusted)
            }.getOrNull()
        }

    suspend fun forTv(imdbId: String, title: String, season: Int, episode: Int): List<TorrentOption>? =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val query = "$title S%02dE%02d".format(season, episode)
                val eztv  = async { runCatching { queryEztv(imdbId, season, episode) }.getOrNull() }
                val seed  = async { runCatching { querySeedmivo(title, isTv = true, season = season, episode = episode) }.getOrNull() }
                val x1337 = async { runCatching { query1337x(query, isTv = true) }.getOrNull() }
                val tgx   = async { runCatching { queryTorrentGalaxy(query, isTv = true) }.getOrNull() }
                val lime  = async { runCatching { queryLime(query, isTv = true) }.getOrNull() }

                val results = listOf(eztv, seed, x1337, tgx, lime).awaitAll()
                if (results.all { it == null }) null
                else results.filterNotNull().flatten()
                    .sortedByDescending { it.seeds }
                    .distinctBy { it.magnet }
            }
        }

    // ── YTS (API رسمی) ────────────────────────────────────────────────────────

    private fun queryYts(imdbId: String, title: String): List<TorrentOption> {
        for (host in YTS_MIRRORS) {
            val r = runCatching { queryYtsMirror(host, imdbId, title) }.getOrNull()
            if (r != null) return r
        }
        return emptyList()
    }

    private fun queryYtsMirror(host: String, imdbId: String, title: String): List<TorrentOption> {
        val body = httpGet("$host/api/v2/list_movies.json?query_term=$imdbId&limit=5")
            ?: error("no response")
        val data    = JSONObject(body).optJSONObject("data")
        val movies  = data?.optJSONArray("movies") ?: return emptyList()
        val out     = mutableListOf<TorrentOption>()
        for (i in 0 until movies.length()) {
            val m = movies.getJSONObject(i)
            if (!m.optString("imdb_code").equals(imdbId, ignoreCase = true)) continue
            val torrents = m.optJSONArray("torrents") ?: continue
            for (j in 0 until torrents.length()) {
                val t    = torrents.getJSONObject(j)
                val hash = t.optString("hash").ifBlank { continue }
                out += TorrentOption(
                    quality = t.optString("quality"),
                    type    = t.optString("type"),
                    size    = t.optString("size"),
                    seeds   = t.optInt("seeds"),
                    magnet  = buildMagnet(hash, m.optString("title_long").ifBlank { title }),
                    source  = "YTS"
                )
            }
        }
        return out
    }

    // ── EZTV (API رسمی — سریال) ───────────────────────────────────────────────
    // GET /api/get-torrents?imdb_id={digits}&limit=30&page=1

    private fun queryEztv(imdbId: String, season: Int, episode: Int): List<TorrentOption> {
        val digits = imdbId.filter { it.isDigit() }
        for (host in EZTV_MIRRORS) {
            val r = runCatching { queryEztvMirror(host, digits, season, episode) }.getOrNull()
            if (r != null) return r
        }
        return emptyList()
    }

    private fun queryEztvMirror(host: String, imdbDigits: String, season: Int, episode: Int): List<TorrentOption> {
        val body = httpGet("$host/api/get-torrents?imdb_id=$imdbDigits&limit=100&page=1")
            ?: error("no response")
        val root     = JSONObject(body)
        val torrents = root.optJSONArray("torrents") ?: return emptyList()
        val out      = mutableListOf<TorrentOption>()
        for (i in 0 until torrents.length()) {
            val t  = torrents.getJSONObject(i)
            val s  = t.optString("season").toIntOrNull() ?: continue
            val e  = t.optString("episode").toIntOrNull() ?: continue
            if (s != season || e != episode) continue

            val magnet = t.optString("magnet_url").ifBlank { continue }
            val title  = t.optString("title")
            val quality = Regex("""(2160p|1080p|720p|480p)""", RegexOption.IGNORE_CASE)
                .find(title)?.groupValues?.get(1) ?: "?"
            val bytes  = t.optString("size_bytes").toLongOrNull() ?: 0L

            out += TorrentOption(
                quality = quality,
                type    = "WEB",
                size    = formatBytes(bytes),
                seeds   = t.optInt("seeds"),
                magnet  = magnet,
                source  = "EZTV"
            )
        }
        return out
    }

    // ── 1337x (scrape) ────────────────────────────────────────────────────────

    private fun query1337x(query: String, isTv: Boolean): List<TorrentOption> {
        val category = if (isTv) "TV" else "Movies"
        for (host in X1337_MIRRORS) {
            val r = runCatching { query1337xMirror(host, query, category) }.getOrNull()
            if (r != null) return r
        }
        return emptyList()
    }

    private fun query1337xMirror(host: String, query: String, category: String): List<TorrentOption> {
        val html = httpGet("$host/category-search/${Uri.encode(query)}/$category/1/")
            ?: error("no response")
        val links = Regex("""href="(/torrent/\d+/[^/"]+/)" """)
            .findAll(html)
            .map { "$host${it.groupValues[1]}" }
            .distinct().take(8).toList()
        return links.mapNotNull { runCatching { scrape1337xPage(it) }.getOrNull() }
    }

    private fun scrape1337xPage(pageUrl: String): TorrentOption? {
        val html   = httpGet(pageUrl) ?: return null
        val magnet = Regex("""href="(magnet:\?xt=[^"]+)"""").find(html)?.groupValues?.get(1) ?: return null
        val name   = Regex("""<title>([^<]+)</title>""").find(html)?.groupValues?.get(1)?.trim() ?: ""
        val quality = Regex("""(2160p|1080p|720p|480p|4K)""", RegexOption.IGNORE_CASE).find(name)?.groupValues?.get(1) ?: "?"
        val size    = Regex("""<strong>(\d+\.?\d*\s*(?:GB|MB))</strong>""", RegexOption.IGNORE_CASE).find(html)?.groupValues?.get(1) ?: ""
        val seeds   = Regex("""<span class="seeds">(\d+)</span>""").find(html)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val type    = when { "BluRay" in name || "BDRip" in name -> "BluRay"; "WEB" in name -> "WEB"; else -> "?" }
        return TorrentOption(quality = quality, type = type, size = size, seeds = seeds, magnet = magnet, source = "1337x")
    }

    // ── Seedmivo (scrape) ─────────────────────────────────────────────────────

    private fun querySeedmivo(title: String, isTv: Boolean, season: Int? = null, episode: Int? = null): List<TorrentOption> {
        val section = if (isTv) "series" else "movies"
        val html    = httpGet("https://seedmivo.st/$section?q=${Uri.encode(title)}") ?: return emptyList()

        val links = Regex("""href="/(movies|series)/([^"]+)"""")
            .findAll(html)
            .map { "https://seedmivo.st/${it.groupValues[1]}/${it.groupValues[2]}" }
            .distinct().take(3).toList()

        val pages = links.ifEmpty {
            val slug = title.lowercase()
                .replace(Regex("[^a-z0-9\\s-]"), "").trim()
                .replace(Regex("\\s+"), "-")
            listOf("https://seedmivo.st/$section/$slug")
        }

        return pages.flatMap { url -> runCatching { scrapeSeedmivoPage(url) }.getOrDefault(emptyList()) }
    }

    private fun scrapeSeedmivoPage(url: String): List<TorrentOption> {
        val html = httpGet(url) ?: return emptyList()
        return Regex("""href="(magnet:\?xt=[^"]+)"""").findAll(html).map { match ->
            val magnet  = match.groupValues[1]
            val ctx     = html.substring(maxOf(0, match.range.first - 300), minOf(html.length, match.range.last + 100))
            val quality = Regex("""(2160p|1080p|720p|480p|4K|HDR)""", RegexOption.IGNORE_CASE).find(ctx)?.groupValues?.get(1) ?: "?"
            val size    = Regex("""(\d+\.?\d*\s*(?:GB|MB))""", RegexOption.IGNORE_CASE).find(ctx)?.groupValues?.get(1) ?: ""
            val seeds   = Regex("""seeds?\D{0,10}(\d+)""", RegexOption.IGNORE_CASE).find(ctx)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            TorrentOption(quality = quality, type = "WEB", size = size, seeds = seeds, magnet = magnet, source = "Seedmivo")
        }.toList()
    }

    // ── TorrentGalaxy (scrape) ────────────────────────────────────────────────
    // جستجو: /torrents.php?search={query}&cat=3  (cat=3=Movies, cat=41=TV)

    private fun queryTorrentGalaxy(query: String, isTv: Boolean): List<TorrentOption> {
        val cat = if (isTv) 41 else 3
        for (host in TGX_MIRRORS) {
            val r = runCatching { queryTgxMirror(host, query, cat) }.getOrNull()
            if (r != null) return r
        }
        return emptyList()
    }

    private fun queryTgxMirror(host: String, query: String, cat: Int): List<TorrentOption> {
        val html = httpGet("$host/torrents.php?search=${Uri.encode(query)}&cat=$cat")
            ?: error("no response")

        // هر ردیف: <div class="tgxtablerow txlight">
        // magnet در همان صفحه: href="magnet:?..."
        // اندازه: <span class="badge badge-secondary txlight">X.X GB</span>
        // seeds: <font color="green"><b>NNN</b>
        val out = mutableListOf<TorrentOption>()
        val rows = html.split("""class="tgxtablerow""")
        for (row in rows.drop(1).take(10)) {
            val magnet  = Regex("""href="(magnet:\?xt=[^"]+)"""").find(row)?.groupValues?.get(1) ?: continue
            val name    = Regex("""title="([^"]+)"""").find(row)?.groupValues?.get(1) ?: ""
            val quality = Regex("""(2160p|1080p|720p|480p|4K|HDR)""", RegexOption.IGNORE_CASE).find(name)?.groupValues?.get(1) ?: "?"
            val size    = Regex("""<span[^>]*>(\d+\.?\d*\s*(?:GB|MB))</span>""", RegexOption.IGNORE_CASE).find(row)?.groupValues?.get(1) ?: ""
            val seeds   = Regex("""color="green"[^>]*><b>(\d+)</b>""").find(row)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val type    = when { "BluRay" in name -> "BluRay"; "WEB" in name -> "WEB"; "HDTV" in name -> "HDTV"; else -> "?" }
            out += TorrentOption(quality = quality, type = type, size = size, seeds = seeds, magnet = magnet, source = "TGalaxy")
        }
        return out
    }

    // ── LimeTorrents (scrape) ─────────────────────────────────────────────────
    // جستجو: /search/all/{query}/seeds/1/
    // صفحه نتیجه: لینک‌های /torrent/{category}/{name}/{hash}/
    // magnet از hash: magnet:?xt=urn:btih:{hash}

    private fun queryLime(query: String, isTv: Boolean): List<TorrentOption> {
        val cat = if (isTv) "tv" else "movies"
        for (host in LIME_MIRRORS) {
            val r = runCatching { queryLimeMirror(host, query, cat) }.getOrNull()
            if (r != null) return r
        }
        return emptyList()
    }

    private fun queryLimeMirror(host: String, query: String, cat: String): List<TorrentOption> {
        val html = httpGet("$host/search/$cat/${Uri.encode(query)}/seeds/1/")
            ?: error("no response")

        // هر ردیف: <tr class="odd"> یا <tr class="even">
        // لینک صفحه torrent: /torrent/cat/name/HASH/
        // seeds: <td class="tdseeds">NNN</td>
        // size: <td class="tdnormal">X.X GB</td>
        val out   = mutableListOf<TorrentOption>()
        val rows  = Regex("""<tr class="(?:odd|even)">(.*?)</tr>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).take(10)

        for (m in rows) {
            val row     = m.groupValues[1]
            val hash    = Regex("""/torrent/[^/]+/[^/]+/([a-fA-F0-9]{40})/""").find(row)?.groupValues?.get(1) ?: continue
            val name    = Regex("""class="title-1"[^>]*>([^<]+)<""").find(row)?.groupValues?.get(1)?.trim() ?: ""
            val quality = Regex("""(2160p|1080p|720p|480p|4K)""", RegexOption.IGNORE_CASE).find(name)?.groupValues?.get(1) ?: "?"
            val seeds   = Regex("""class="tdseeds"[^>]*>(\d+)""").find(row)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val size    = Regex("""class="tdnormal"[^>]*>(\d+\.?\d*\s*(?:GB|MB))""").find(row)?.groupValues?.get(1) ?: ""
            val type    = when { "BluRay" in name -> "BluRay"; "WEB" in name -> "WEB"; else -> "?" }
            out += TorrentOption(
                quality = quality, type = type, size = size, seeds = seeds,
                magnet  = buildMagnet(hash, name),
                source  = "LimeTorrents"
            )
        }
        return out
    }

    // ── NYAA (RSS — انیمه) ────────────────────────────────────────────────────
    // RSS endpoint: /?page=rss&q={query}&c=1_2&f={0|2}
    // c=1_2 = Anime English Translated  |  f=2 = Trusted only
    // فیلدهای RSS: title، nyaa:infoHash، nyaa:seeders، nyaa:size، nyaa:magnet

    private fun queryNyaa(query: String, trusted: Boolean): List<TorrentOption> {
        val filter = if (trusted) 2 else 0
        for (host in NYAA_MIRRORS) {
            val r = runCatching { queryNyaaMirror(host, query, filter) }.getOrNull()
            if (r != null) return r
        }
        return emptyList()
    }

    private fun queryNyaaMirror(host: String, query: String, filter: Int): List<TorrentOption> {
        // c=1_2 = Anime/English-translated  |  c=1_0 = همه‌ی anime
        val url  = "$host/?page=rss&q=${Uri.encode(query)}&c=1_2&f=$filter"
        val body = httpGet(url) ?: error("no response")
        return parseNyaaRss(body)
    }

    private fun parseNyaaRss(xml: String): List<TorrentOption> {
        val out = mutableListOf<TorrentOption>()
        try {
            val parser = Xml.newPullParser()
            parser.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(xml.reader())

            var title   = ""
            var hash    = ""
            var seeders = 0
            var size    = ""
            var magnet  = ""
            var inItem  = false

            var eventType = parser.eventType
            while (eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                val tag = parser.name ?: ""
                when (eventType) {
                    org.xmlpull.v1.XmlPullParser.START_TAG -> when (tag) {
                        "item"              -> { inItem = true; title = ""; hash = ""; seeders = 0; size = ""; magnet = "" }
                        "title"             -> if (inItem) title   = parser.nextText()
                        "nyaa:infoHash"     -> hash    = parser.nextText().lowercase()
                        "nyaa:seeders"      -> seeders = parser.nextText().toIntOrNull() ?: 0
                        "nyaa:size"         -> size    = parser.nextText()   // e.g. "1.4 GiB"
                        "nyaa:magnetLink"   -> magnet  = parser.nextText()
                    }
                    org.xmlpull.v1.XmlPullParser.END_TAG -> if (tag == "item" && inItem) {
                        inItem = false
                        // magnet field absent on some mirrors → build from hash
                        val mag = magnet.ifBlank {
                            if (hash.isNotBlank()) buildMagnet(hash, title) else return@END_TAG
                        }
                        val quality = Regex("""(2160p|1080p|720p|480p|4K|BD|BDRip|WEB)""", RegexOption.IGNORE_CASE)
                            .find(title)?.groupValues?.get(1) ?: "?"
                        // نام گروه ترجمه معمولاً در [] آخر عنوان هست
                        val group = Regex("""\[([^\[\]]{1,20})\]\s*$""").find(title)?.groupValues?.get(1) ?: ""
                        out += TorrentOption(
                            quality = quality,
                            type    = if (group.isNotBlank()) group else "Sub",
                            size    = size,
                            seeds   = seeders,
                            magnet  = mag,
                            source  = "NYAA"
                        )
                    }
                }
                eventType = parser.next()
            }
        } catch (_: Exception) { /* XML ناقص یا تغییر ساختار — لیست فعلی رو برمیگردونیم */ }
        return out
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    private fun httpGet(url: String): String? = runCatching {
        client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }.getOrNull()

    private fun buildMagnet(hash: String, name: String): String = buildString {
        append("magnet:?xt=urn:btih:").append(hash)
        append("&dn=").append(Uri.encode(name))
        TRACKERS.forEach { append("&tr=").append(Uri.encode(it)) }
    }

    private fun formatBytes(bytes: Long): String = when {
        bytes <= 0           -> ""
        bytes < 1024 * 1024  -> "${bytes / 1024} KB"
        bytes < 1024L * 1024 * 1024 -> "${"%.1f".format(bytes / 1_048_576.0)} MB"
        else                 -> "${"%.2f".format(bytes / 1_073_741_824.0)} GB"
    }
}
