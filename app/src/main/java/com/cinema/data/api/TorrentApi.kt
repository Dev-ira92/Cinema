package com.cinema.data.api

import android.net.Uri
import com.cinema.data.AppPrefs
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap

/** One torrent result normalized across all search providers. */
data class TorrentOption(
    val quality: String,
    val type: String,
    val size: String,
    val seeds: Int,
    val magnet: String,
    val source: String = "",
    val title: String = "",
    val leechers: Int = 0,
    val sizeBytes: Long = 0L,
    val resolution: String = "نامشخص",
    val codec: String = "نامشخص",
    val hdr: String = "",
    val audioFormat: String = "",
    val releaseGroup: String = "",
    val score: Int = 0,
    val warnings: List<String> = emptyList()
)

data class TorrentSourceStatus(
    val source: String,
    val succeeded: Boolean,
    val resultCount: Int = 0,
    val durationMs: Long = 0L,
    val error: String? = null
)

private data class SourceExecution(
    val succeeded: Boolean,
    val items: List<TorrentOption>,
    val name: String,
    val durationMs: Long,
    val error: String? = null
)

data class TorrentSearchResponse(
    val options: List<TorrentOption>,
    val sources: List<TorrentSourceStatus>
) {
    val successfulSources: Int get() = sources.count { it.succeeded }
}

/**
 * Multi-source torrent search. Providers are queried independently so one unavailable
 * index does not prevent results from the others being shown.
 *
 * Supported public providers include YTS, Knaben, TorrentsCSV, APIBay, Nyaa, SubsPlease,
 * BitSearch and EZTV. This class only discovers releases;
 * the existing jlibtorrent engine remains responsible
 * for streaming the selected magnet.
 */
object TorrentApi {
    private data class ProviderHealth(
        var consecutiveFailures: Int = 0,
        var blockedUntilMs: Long = 0L
    )

    // Circuit breaker is intentionally in-memory: provider health is transient and must not
    // modify the user's enabled-provider preferences. A fresh app process starts probing again.
    private val providerHealth = ConcurrentHashMap<String, ProviderHealth>()
    private val providerHealthLock = Any()
    private const val PROVIDER_FAILURE_THRESHOLD = 3
    private const val PROVIDER_COOLDOWN_MS = 120_000L

    private val YTS_MIRRORS = listOf("https://yts.mx", "https://yts.lt", "https://yts.am")

    private val TRACKERS = listOf(
        "udp://open.demonii.com:1337/announce",
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://tracker.openbittorrent.com:80",
        "udp://p4p.arenabg.com:1337",
        "udp://tracker.torrent.eu.org:451/announce"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(9, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .callTimeout(22, TimeUnit.SECONDS)
        .build()

    /**
     * Search all configured sources. Provider failures remain in the response so the UI can
     * explain which source failed and why, including when every provider is unavailable.
     */
    suspend fun search(
        title: String,
        year: String,
        isTv: Boolean,
        imdbId: String?,
        season: Int?,
        episode: Int?,
        unit3dUrl: String? = null,
        unit3dToken: String? = null,
        enabledProviders: Set<String>? = null,
        providerOrder: List<String>? = null,
        jackettUrl: String? = null,
        jackettApiKey: String? = null,
        prowlarrUrl: String? = null,
        prowlarrApiKey: String? = null,
        pickRules: AppPrefs.PickRules = AppPrefs.PickRules()
    ): TorrentSearchResponse? = coroutineScope {
        val query = buildQuery(title, year, isTv, season, episode)
        if (query.isBlank()) return@coroutineScope TorrentSearchResponse(emptyList(), emptyList())

        val enabled = enabledProviders ?: setOf("knaben", "torrentscsv", "thepiratebay", "nyaa", "yts", "subsplease", "bitsearch", "eztv", "torrentfunk", "limetorrents", "unit3d", "jackett", "prowlarr")
        val order = providerOrder ?: listOf("knaben", "torrentscsv", "thepiratebay", "nyaa", "yts", "subsplease", "bitsearch", "eztv", "torrentfunk", "limetorrents", "unit3d", "jackett", "prowlarr")
        val jobs = mutableListOf<kotlinx.coroutines.Deferred<SourceExecution>>()
        order.forEach { provider ->
            if (provider !in enabled) return@forEach
            when (provider) {
                "knaben" -> jobs += async(Dispatchers.IO) { sourceResult("Knaben") { searchKnaben(query) } }
                "torrentscsv" -> jobs += async(Dispatchers.IO) { sourceResult("TorrentsCSV") { searchTorrentsCsv(query) } }
                "thepiratebay" -> jobs += async(Dispatchers.IO) { sourceResult("The Pirate Bay") { searchApiBay(query) } }
                "nyaa" -> jobs += async(Dispatchers.IO) { sourceResult("Nyaa") { searchNyaa(query) } }
                "yts" -> if (!isTv && !imdbId.isNullOrBlank()) jobs += async(Dispatchers.IO) { sourceResult("YTS") { searchYts(imdbId, title) } }
                "subsplease" -> if (isTv) jobs += async(Dispatchers.IO) { sourceResult("SubsPlease") { searchSubsPlease(query) } }
                "bitsearch" -> jobs += async(Dispatchers.IO) { sourceResult("BitSearch") { searchBitSearch(query, isTv) } }
                "eztv" -> if (isTv && !imdbId.isNullOrBlank()) jobs += async(Dispatchers.IO) { sourceResult("EZTV") { searchEztv(imdbId) } }
                "torrentfunk" -> jobs += async(Dispatchers.IO) { sourceResult("TorrentFunk") { searchTorrentFunk(query, isTv) } }
                "limetorrents" -> jobs += async(Dispatchers.IO) { sourceResult("LimeTorrents") { searchLimeTorrents(query, isTv) } }
                "unit3d" -> if (!unit3dUrl.isNullOrBlank() && !unit3dToken.isNullOrBlank()) {
                    jobs += async(Dispatchers.IO) { sourceResult("UNIT3D") { searchUnit3d(unit3dUrl, unit3dToken, query, imdbId) } }
                }
                "jackett" -> if (!jackettUrl.isNullOrBlank() && !jackettApiKey.isNullOrBlank()) {
                    jobs += async(Dispatchers.IO) { sourceResult("Jackett") { searchJackett(jackettUrl, jackettApiKey, query) } }
                }
                "prowlarr" -> if (!prowlarrUrl.isNullOrBlank() && !prowlarrApiKey.isNullOrBlank()) {
                    jobs += async(Dispatchers.IO) { sourceResult("Prowlarr") { searchProwlarr(prowlarrUrl, prowlarrApiKey, query) } }
                }
            }
        }
        if (jobs.isEmpty()) return@coroutineScope TorrentSearchResponse(emptyList(), emptyList())

        val results = jobs.awaitAll()
        val merged = results.flatMap { it.items }
            .filter { it.magnet.startsWith("magnet:?", ignoreCase = true) }
            .distinctBy { dedupeKey(it) }
            .map { rankOption(it, isTv, pickRules) }
            .filter { option ->
                !(pickRules.camReleaseMode == AppPrefs.CAM_MODE_EXCLUDE && option.warnings.any { it.contains("پرده‌ای") }) &&
                    (pickRules.maximumSizeGb <= 0 || option.sizeBytes <= 0L || option.sizeBytes <= pickRules.maximumSizeGb.toLong() * 1024L * 1024L * 1024L) &&
                    (pickRules.minimumSizeGb <= 0 || option.sizeBytes <= 0L || option.sizeBytes >= pickRules.minimumSizeGb.toLong() * 1024L * 1024L * 1024L) &&
                    (pickRules.blockedReleaseGroups.split(Regex("[,;\n]")).map { it.trim() }.filter { it.isNotEmpty() }.none { it.equals(option.releaseGroup, ignoreCase = true) }) &&
                    (pickRules.blockedKeywords.split(Regex("[,;\n]")).map { it.trim() }.filter { it.isNotEmpty() }.none { keyword -> option.title.contains(keyword, ignoreCase = true) }) &&
                    (pickRules.hdrMode != AppPrefs.HDR_MODE_REQUIRE_HDR || option.hdr.isNotBlank()) &&
                    (pickRules.hdrMode != AppPrefs.HDR_MODE_REQUIRE_DV || option.hdr == "Dolby Vision")
            }
            .sortedWith(compareByDescending<TorrentOption> { it.score }
                .thenBy { option ->
                    val id = when (option.source) {
                        "Knaben" -> "knaben"
                        "TorrentsCSV" -> "torrentscsv"
                        "The Pirate Bay" -> "thepiratebay"
                        "Nyaa" -> "nyaa"
                        "YTS" -> "yts"
                        "SubsPlease" -> "subsplease"
                        "BitSearch" -> "bitsearch"
                        "EZTV" -> "eztv"
                        "TorrentFunk" -> "torrentfunk"
                        "LimeTorrents" -> "limetorrents"
                        "UNIT3D" -> "unit3d"
                        "Jackett" -> "jackett"
                        "Prowlarr" -> "prowlarr"
                        else -> ""
                    }
                    order.indexOf(id).let { if (it < 0) Int.MAX_VALUE else it }
                }
                .thenByDescending { it.seeds }
                .thenBy { it.sizeBytes.takeIf { size -> size > 0L } ?: Long.MAX_VALUE })
            .take(80)

        TorrentSearchResponse(
            options = merged,
            sources = results.map { result ->
                TorrentSourceStatus(
                    source = result.name,
                    succeeded = result.succeeded,
                    resultCount = result.items.size,
                    durationMs = result.durationMs,
                    error = result.error
                )
            }
        )
    }

    /** Backwards-compatible entry point for any older caller. */
    suspend fun forMovie(imdbId: String, title: String): List<TorrentOption>? =
        search(title, "", false, imdbId, null, null)?.options

    private suspend fun sourceResult(
        name: String,
        block: suspend () -> List<TorrentOption>
    ): SourceExecution {
        val healthKey = name.trim().lowercase(Locale.ROOT)
        val now = System.currentTimeMillis()
        val remainingCooldown = synchronized(providerHealthLock) {
            providerHealth[healthKey]?.blockedUntilMs?.minus(now)?.coerceAtLeast(0L) ?: 0L
        }
        if (remainingCooldown > 0L) {
            return SourceExecution(
                succeeded = false,
                items = emptyList(),
                name = name,
                durationMs = 0L,
                error = "پس از خطاهای متوالی، منبع موقتاً در انتظار بازیابی است؛ حدود ${((remainingCooldown + 999L) / 1000L)} ثانیه دیگر دوباره آزمایش می‌شود"
            )
        }

        val startedAt = System.nanoTime()
        return try {
            var items: List<TorrentOption>? = null
            var lastError: Exception? = null
            // Retry only transient network/server failures once. A valid empty result is
            // still a successful response and is never retried.
            for (attempt in 0..1) {
                try {
                    items = block()
                    lastError = null
                    break
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    lastError = error
                    val message = error.message.orEmpty()
                    val serverError = Regex("HTTP\\s+5\\d{2}", RegexOption.IGNORE_CASE)
                        .containsMatchIn(message)
                    val transient = error is java.io.IOException || serverError
                    if (attempt == 0 && transient) {
                        delay(800L)
                    } else {
                        break
                    }
                }
            }
            lastError?.let { throw it }
            val successfulItems = items.orEmpty()
            synchronized(providerHealthLock) {
                providerHealth[healthKey] = ProviderHealth()
            }
            SourceExecution(
                succeeded = true, items = successfulItems, name = name,
                durationMs = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0L)
            )
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val reason = when (error) {
                is java.net.SocketTimeoutException -> "مهلت پاسخ تمام شد"
                is java.net.UnknownHostException -> "دامنه منبع پیدا نشد"
                is java.io.IOException -> "خطای ارتباط شبکه"
                else -> {
                    val message = error.message.orEmpty()
                    val httpCode = Regex("HTTP\\s+(\\d{3})", RegexOption.IGNORE_CASE)
                        .find(message)?.groupValues?.getOrNull(1)
                    if (httpCode != null) "پاسخ ناموفق سرور (HTTP $httpCode)"
                    else "خطا در دریافت یا پردازش پاسخ"
                }
            }
            val enteredCooldown = synchronized(providerHealthLock) {
                val health = providerHealth.getOrPut(healthKey) { ProviderHealth() }
                health.consecutiveFailures += 1
                if (health.consecutiveFailures >= PROVIDER_FAILURE_THRESHOLD) {
                    health.consecutiveFailures = 0
                    health.blockedUntilMs = System.currentTimeMillis() + PROVIDER_COOLDOWN_MS
                    true
                } else false
            }
            val displayedReason = if (enteredCooldown) "$reason؛ منبع پس از ۳ خطای متوالی برای ۲ دقیقه متوقف شد" else reason
            SourceExecution(
                succeeded = false, items = emptyList(), name = name,
                durationMs = ((System.nanoTime() - startedAt) / 1_000_000L).coerceAtLeast(0L),
                error = displayedReason
            )
        }
    }

    private fun buildQuery(title: String, year: String, isTv: Boolean, season: Int?, episode: Int?): String {
        val base = title.trim()
        if (base.isBlank()) return ""
        if (isTv && season != null && episode != null) {
            return "$base S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
        }
        return if (!isTv && year.isNotBlank()) "$base $year" else base
    }

    private fun searchKnaben(query: String): List<TorrentOption> {
        val body = JSONObject().apply {
            put("search_type", "100%")
            put("search_field", "title")
            put("query", query)
            put("order_by", "seeders")
            put("order_direction", "desc")
            put("size", 60)
            put("hide_unsafe", true)
            put("hide_xxx", true)
        }.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder()
            .url("https://api.knaben.org/v1")
            .post(body)
            .header("User-Agent", USER_AGENT)
            .build()
        val root = executeJsonObject(request)
        val hits = root.optJSONArray("hits") ?: JSONArray()
        val out = mutableListOf<TorrentOption>()
        for (i in 0 until hits.length()) {
            val item = hits.optJSONObject(i) ?: continue
            val name = item.optString("title").trim()
            val hash = item.optString("hash").trim()
            val magnet = item.optString("magnetUrl").takeIf { it.startsWith("magnet:") }
                ?: hash.takeIf { it.isNotBlank() }?.let { magnet(it, name) }
                ?: continue
            if (name.isBlank()) continue
            val bytes = item.optLong("bytes", 0L)
            out += option(name, "Knaben", item.optInt("seeders"), 0, bytes, magnet)
        }
        return out
    }

    private fun searchTorrentsCsv(query: String): List<TorrentOption> {
        val url = okhttp3.HttpUrl.Builder()
            .scheme("https").host("torrents-csv.com").addPathSegments("service/search")
            .addQueryParameter("q", query)
            .addQueryParameter("size", "50")
            .build()
        val request = Request.Builder().url(url).get().header("User-Agent", USER_AGENT).build()
        val root = executeJsonObject(request)
        val torrents = root.optJSONArray("torrents") ?: JSONArray()
        val out = mutableListOf<TorrentOption>()
        for (i in 0 until torrents.length()) {
            val item = torrents.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            val hash = item.optString("infohash").trim()
            if (name.isBlank() || hash.isBlank()) continue
            val bytes = item.optLong("size_bytes", 0L)
            out += option(
                name, "TorrentsCSV", item.optInt("seeders"), item.optInt("leechers"),
                bytes, magnet(hash, name)
            )
        }
        return out
    }

    private fun searchApiBay(query: String): List<TorrentOption> {
        val url = okhttp3.HttpUrl.Builder()
            .scheme("https").host("apibay.org").addPathSegments("q.php")
            .addQueryParameter("q", query)
            .build()
        val request = Request.Builder().url(url).get().header("User-Agent", USER_AGENT).build()
        val array = executeJsonArray(request)
        val out = mutableListOf<TorrentOption>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            val hash = item.optString("info_hash").trim()
            if (name.isBlank() || hash.isBlank() || hash.all { it == '0' }) continue
            val bytes = item.optLong("size", 0L)
            out += option(
                name, "The Pirate Bay", item.optInt("seeders"), item.optInt("leechers"),
                bytes, magnet(hash, name)
            )
        }
        return out
    }

    /** BitSearch public REST API. No account or API key is required for its free tier. */
    private fun searchBitSearch(query: String, isTv: Boolean): List<TorrentOption> {
        val url = okhttp3.HttpUrl.Builder()
            .scheme("https").host("bitsearch.eu").addPathSegments("api/v1/search")
            .addQueryParameter("q", query)
            .addQueryParameter("category", if (isTv) "3" else "2")
            .addQueryParameter("sort", "seeders")
            .addQueryParameter("order", "desc")
            .addQueryParameter("limit", "50")
            .build()
        val request = Request.Builder().url(url).get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT).build()
        val root = executeJsonObject(request)
        if (!root.optBoolean("success", true)) error("BitSearch API returned an unsuccessful response")
        val results = root.optJSONArray("results") ?: JSONArray()
        val out = mutableListOf<TorrentOption>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val name = item.optString("title").trim()
            val hash = item.optString("infohash").trim()
            if (name.isBlank() || !hash.matches(Regex("(?i)^[a-f0-9]{40}$"))) continue
            val swarm = item.optJSONObject("swarm")
            val seeds = item.optInt("seeders", swarm?.optInt("seeders") ?: 0)
            val leechers = item.optInt("leechers", swarm?.optInt("leechers") ?: 0)
            val bytes = item.optLong("size", 0L)
            out += option(name, "BitSearch", seeds, leechers, bytes, magnet(hash, name))
        }
        return out
    }

    /** EZTV's public IMDb lookup API; only used for TV results with a known IMDb ID. */
    private fun searchEztv(imdbId: String): List<TorrentOption> {
        val normalizedId = imdbId.trim().removePrefix("tt")
        if (!normalizedId.matches(Regex("^[0-9]{5,}$"))) return emptyList()
        val url = okhttp3.HttpUrl.Builder()
            .scheme("https").host("eztvx.to").addPathSegments("api/get-torrents")
            .addQueryParameter("imdb_id", normalizedId)
            .addQueryParameter("limit", "100")
            .addQueryParameter("page", "1")
            .build()
        val request = Request.Builder().url(url).get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT).build()
        val root = executeJsonObject(request)
        val torrents = root.optJSONArray("torrents") ?: JSONArray()
        val out = mutableListOf<TorrentOption>()
        for (i in 0 until torrents.length()) {
            val item = torrents.optJSONObject(i) ?: continue
            val name = item.optString("title").ifBlank { item.optString("filename") }.trim()
            if (name.isBlank()) continue
            val suppliedMagnet = item.optString("magnet_url").takeIf { it.startsWith("magnet:?") }
            val hash = item.optString("hash").trim()
            val link = suppliedMagnet ?: hash.takeIf { it.matches(Regex("(?i)^[a-f0-9]{40}$")) }?.let { magnet(it, name) }
                ?: continue
            val bytes = item.optLong("size_bytes", item.optLong("size", 0L))
            out += option(name, "EZTV", item.optInt("seeds", item.optInt("seeders")),
                item.optInt("peers", item.optInt("leechers")), bytes, link)
        }
        return out
    }

    /**
     * TorrentFunk public HTML index. The index page exposes release details; each detail
     * page is inspected for a magnet URI or a valid BitTorrent info-hash.
     */
    private fun searchTorrentFunk(query: String, isTv: Boolean): List<TorrentOption> {
        val category = if (isTv) "television" else "movie"
        val slug = query.trim().replace(Regex("\\s+"), "-")
        val hosts = listOf("www.torrentfunk.com", "www.torrentfunk2.com")
        var lastError: Exception? = null
        var receivedSearchPage = false
        for (host in hosts) {
            val searchUrl = okhttp3.HttpUrl.Builder().scheme("https").host(host)
                .addPathSegments("$category/torrents").addPathSegment("$slug.html")
                .build()
            val html = try {
                fetchHtml(searchUrl.toString()).also { receivedSearchPage = true }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                lastError = error
                continue
            }
            val doc = Jsoup.parse(html, searchUrl.toString())
            val rows = doc.select("table tr")
            val candidates = rows.mapNotNull { row ->
                val anchor = row.selectFirst("a[href]") ?: return@mapNotNull null
                val name = anchor.text().trim()
                val href = anchor.absUrl("href")
                if (name.isBlank() || href.isBlank() || href.contains("/category/")) return@mapNotNull null
                val cells = row.select("td").map { it.text().trim() }
                Triple(name, href, cells)
            }.distinctBy { it.second }.take(18)
            val out = mutableListOf<TorrentOption>()
            for ((name, detailUrl, cells) in candidates) {
                val detail = try {
                    fetchHtml(detailUrl)
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    lastError = error
                    continue
                }
                val magnetLink = extractMagnetFromHtml(detail, name) ?: continue
                val numbers = cells.mapNotNull { Regex("[0-9][0-9,]*").find(it)?.value?.replace(",", "")?.toIntOrNull() }
                val seeds = numbers.getOrNull(1) ?: 0
                val leechers = numbers.getOrNull(2) ?: 0
                val bytes = cells.firstNotNullOfOrNull { parseHumanSize(it) } ?: 0L
                out += option(name, "TorrentFunk", seeds, leechers, bytes, magnetLink)
            }
            if (out.isNotEmpty()) return out
        }
        if (!receivedSearchPage) lastError?.let { throw it }
        return emptyList()
    }

    /** LimeTorrents public HTML index. Magnet links are resolved from release detail pages. */
    private fun searchLimeTorrents(query: String, isTv: Boolean): List<TorrentOption> {
        val category = if (isTv) "tv" else "movies"
        val slug = query.trim().replace(Regex("\\s+"), "-")
        val hosts = listOf("www.limetorrents.eu", "www.limetorrents.cc")
        var lastError: Exception? = null
        var receivedSearchPage = false
        for (host in hosts) {
            val searchUrl = okhttp3.HttpUrl.Builder().scheme("https").host(host)
                .addPathSegments("search/$category").addPathSegment(slug).build()
            val html = try {
                fetchHtml(searchUrl.toString()).also { receivedSearchPage = true }
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                lastError = error
                continue
            }
            val doc = Jsoup.parse(html, searchUrl.toString())
            val rows = doc.select("table.table2 tbody tr, table tbody tr")
            val candidates = rows.mapNotNull { row ->
                val anchor = row.selectFirst(".tt-name a[href], a[href$='.html']") ?: return@mapNotNull null
                val name = anchor.text().trim().ifBlank { anchor.attr("title").trim() }
                val href = anchor.absUrl("href")
                if (name.isBlank() || href.isBlank()) return@mapNotNull null
                Triple(name, href, row.text())
            }.distinctBy { it.second }.take(18)
            val out = mutableListOf<TorrentOption>()
            for ((name, detailUrl, rowText) in candidates) {
                val detail = try {
                    fetchHtml(detailUrl)
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    lastError = error
                    continue
                }
                val magnetLink = extractMagnetFromHtml(detail, name) ?: continue
                val nums = Regex("[0-9][0-9,]*").findAll(rowText).mapNotNull { it.value.replace(",", "").toIntOrNull() }.toList()
                val bytes = parseHumanSize(rowText) ?: 0L
                out += option(name, "LimeTorrents", nums.getOrNull(1) ?: 0, nums.getOrNull(2) ?: 0, bytes, magnetLink)
            }
            if (out.isNotEmpty()) return out
        }
        if (!receivedSearchPage) lastError?.let { throw it }
        return emptyList()
    }

    private fun fetchHtml(url: String): String {
        val request = Request.Builder().url(url).get()
            .header("Accept", "text/html,application/xhtml+xml")
            .header("User-Agent", USER_AGENT).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            return response.body?.string().orEmpty()
        }
    }

    private fun extractMagnetFromHtml(html: String, displayName: String): String? {
        val doc = Jsoup.parse(html)
        doc.select("a[href^=magnet:]").firstOrNull()?.attr("href")?.let { return it }
        val hash = Regex("(?i)(?:btih:|info[_-]?hash[\\\"' :=]+)([a-f0-9]{40})")
            .find(html)?.groupValues?.getOrNull(1)
        return hash?.let { magnet(it, displayName) }
    }

    private fun parseHumanSize(value: String): Long? {
        val match = Regex("(?i)([0-9]+(?:\\.[0-9]+)?)\\s*(TB|GB|MB|KB)").find(value) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].uppercase(Locale.ROOT)) {
            "TB" -> 1024.0 * 1024 * 1024 * 1024
            "GB" -> 1024.0 * 1024 * 1024
            "MB" -> 1024.0 * 1024
            else -> 1024.0
        }
        return (amount * multiplier).toLong()
    }

    /** Nyaa's public RSS search feed. Swarm counts and info-hash are supplied by the feed. */
    private fun searchNyaa(query: String): List<TorrentOption> {
        val url = okhttp3.HttpUrl.Builder()
            .scheme("https").host("nyaa.si")
            .addQueryParameter("page", "rss")
            .addQueryParameter("q", query)
            .addQueryParameter("c", "1_0")
            .addQueryParameter("f", "0")
            .build()
        val request = Request.Builder().url(url).get().header("User-Agent", USER_AGENT).build()
        val xml = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val out = mutableListOf<TorrentOption>()
        var event = parser.eventType
        var inItem = false
        var currentTag = ""
        var name = ""
        var hash = ""
        var seeds = 0
        var leechers = 0
        var bytes = 0L
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    if (tag.equals("item", true)) {
                        inItem = true
                        name = ""; hash = ""; seeds = 0; leechers = 0; bytes = 0L
                    }
                    if (inItem) currentTag = tag
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (inItem) {
                    val value = parser.text.orEmpty().trim()
                    when (currentTag.lowercase(Locale.ROOT)) {
                        "title" -> if (value.isNotBlank()) name = value
                        "infohash" -> if (value.isNotBlank()) hash = value
                        "seeders" -> seeds = value.toIntOrNull() ?: seeds
                        "leechers" -> leechers = value.toIntOrNull() ?: leechers
                        "size" -> bytes = value.toLongOrNull() ?: bytes
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.substringAfter(':')
                    if (tag.equals("item", true) && inItem) {
                        if (name.isNotBlank() && hash.matches(Regex("(?i)[a-f0-9]{32,40}"))) {
                            out += option(name, "Nyaa", seeds, leechers, bytes, magnet(hash, name))
                        }
                        inItem = false
                        currentTag = ""
                    } else if (inItem && currentTag == tag) currentTag = ""
                }
            }
            event = parser.next()
        }
        return out
    }

    /** SubsPlease JSON API; it does not publish swarm counts, so none are fabricated. */
    private fun searchSubsPlease(query: String): List<TorrentOption> {
        val url = okhttp3.HttpUrl.Builder()
            .scheme("https").host("subsplease.org").addPathSegments("api/")
            .addQueryParameter("f", "search")
            .addQueryParameter("s", query)
            .addQueryParameter("tz", "UTC")
            .build()
        val request = Request.Builder().url(url).get().header("User-Agent", USER_AGENT).build()
        val root = executeJsonObject(request)
        val results = root.optJSONObject("results") ?: JSONObject()
        val out = mutableListOf<TorrentOption>()
        val keys = results.keys()
        while (keys.hasNext()) {
            val item = results.optJSONObject(keys.next()) ?: continue
            val show = item.optString("show").ifBlank { item.optString("title") }
            val episode = item.optString("episode")
            val downloads = item.optJSONArray("downloads") ?: continue
            for (i in 0 until downloads.length()) {
                val download = downloads.optJSONObject(i) ?: continue
                if (download.optString("res") != "1080") continue
                val link = download.optString("magnet").takeIf { it.startsWith("magnet:?", true) } ?: continue
                val uri = Uri.parse(link)
                val displayName = uri.getQueryParameter("dn")
                    ?: listOf(show, episode.takeIf { it.isNotBlank() }?.let { "- $it" }, "1080p")
                        .filterNotNull().joinToString(" ")
                val sizeBytes = uri.getQueryParameter("xl")?.toLongOrNull() ?: 0L
                out += TorrentOption(
                    quality = "1080P", type = "SubsPlease", size = formatSize(sizeBytes),
                    seeds = 0, magnet = link, source = "SubsPlease", title = displayName,
                    sizeBytes = sizeBytes,
                    warnings = listOf("اطلاعات سید و لیچر توسط منبع ارائه نمی‌شود")
                )
            }
        }
        return out
    }

    /** Search a user-configured UNIT3D tracker through its documented JSON API. */
    private fun searchUnit3d(baseUrl: String, apiToken: String, query: String, imdbId: String?): List<TorrentOption> {
        val normalized = baseUrl.trim().trimEnd('/')
        val parsed = normalized.toHttpUrlOrNull() ?: error("Invalid UNIT3D URL")
        if (parsed.scheme != "https") error("UNIT3D tracker must use HTTPS")
        val url = parsed.newBuilder()
            .addPathSegments("api/torrents/filter")
            .addQueryParameter("name", query)
            .addQueryParameter("perPage", "50")
            .addQueryParameter("sortField", "seeders")
            .addQueryParameter("sortDirection", "desc")
            .apply { if (!imdbId.isNullOrBlank()) addQueryParameter("imdbId", imdbId.removePrefix("tt")) }
            .build()
        val request = Request.Builder().url(url).get()
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $apiToken")
            .header("User-Agent", USER_AGENT)
            .build()
        val root = executeJsonObject(request)
        val data = root.optJSONArray("data") ?: JSONArray()
        val out = mutableListOf<TorrentOption>()
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            val attrs = item.optJSONObject("attributes") ?: item
            val name = attrs.optString("name").trim()
            if (name.isBlank()) continue
            // UNIT3D's API commonly exposes an authenticated .torrent download URL rather
            // than a public magnet. Only add a result when the API also supplies a hash/magnet.
            val existingMagnet = attrs.optString("magnet_link").ifBlank { attrs.optString("magnet") }
            val hash = listOf("info_hash", "infohash", "hash").firstNotNullOfOrNull { key ->
                attrs.optString(key).takeIf { value -> value.matches(Regex("(?i)^[a-f0-9]{40}$")) }
            }
            val magnetLink = existingMagnet.takeIf { it.startsWith("magnet:", true) }
                ?: hash?.let { magnet(it, name) }
                ?: continue
            val bytes = attrs.optLong("size", attrs.optLong("size_bytes", 0L))
            out += option(name, "UNIT3D", attrs.optInt("seeders"), attrs.optInt("leechers"), bytes, magnetLink)
        }
        return out
    }

    /** Query Jackett's documented aggregate Torznab feed (XML). */
    private fun searchJackett(baseUrl: String, apiKey: String, query: String): List<TorrentOption> {
        val base = requireSecureIndexerUrl(baseUrl, "Jackett")
        val url = base.newBuilder()
            .addPathSegments("api/v2.0/indexers/all/results/torznab/api")
            .addQueryParameter("apikey", apiKey)
            .addQueryParameter("t", "search")
            .addQueryParameter("q", query)
            .build()
        val request = Request.Builder().url(url).get()
            .header("Accept", "application/xml, text/xml")
            .header("User-Agent", USER_AGENT).build()
        val xml = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            response.body?.string().orEmpty()
        }
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val out = mutableListOf<TorrentOption>()
        var event = parser.eventType
        var inItem = false
        var currentTag = ""
        var name = ""
        var magnetValue = ""
        var hash = ""
        var seeds = 0
        var leechers = 0
        var bytes = 0L
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = parser.name.substringAfter(':').lowercase(Locale.ROOT)
                    if (tag == "item") {
                        inItem = true; name = ""; magnetValue = ""; hash = ""
                        seeds = 0; leechers = 0; bytes = 0L
                    }
                    if (inItem) {
                        currentTag = tag
                        if (tag == "enclosure") {
                            parser.getAttributeValue(null, "url")?.takeIf { it.startsWith("magnet:", true) }?.let { magnetValue = it }
                        }
                        if (tag == "attr") {
                            val attrName = parser.getAttributeValue(null, "name")?.lowercase(Locale.ROOT).orEmpty()
                            val attrValue = parser.getAttributeValue(null, "value").orEmpty()
                            when (attrName) {
                                "magneturl", "magnet" -> if (attrValue.startsWith("magnet:", true)) magnetValue = attrValue
                                "infohash" -> hash = attrValue
                                "seeders" -> seeds = attrValue.toIntOrNull() ?: seeds
                                "peers", "leechers" -> leechers = attrValue.toIntOrNull() ?: leechers
                                "size" -> bytes = attrValue.toLongOrNull() ?: bytes
                            }
                        }
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (inItem) {
                    val value = parser.text.orEmpty().trim()
                    when (currentTag) {
                        "title" -> if (value.isNotBlank()) name = value
                        "link" -> if (value.startsWith("magnet:", true)) magnetValue = value
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = parser.name.substringAfter(':').lowercase(Locale.ROOT)
                    if (tag == "item" && inItem) {
                        val magnetLink = magnetValue.takeIf { it.startsWith("magnet:", true) }
                            ?: hash.takeIf { it.matches(Regex("(?i)^[a-f0-9]{40}$")) }?.let { magnet(it, name) }
                        if (name.isNotBlank() && magnetLink != null) {
                            out += option(name, "Jackett", seeds, leechers, bytes, magnetLink)
                        }
                        inItem = false; currentTag = ""
                    } else if (inItem && currentTag == tag) currentTag = ""
                }
            }
            event = parser.next()
        }
        return out
    }

    /** Query a self-hosted Prowlarr instance using its API-key header. */
    private fun searchProwlarr(baseUrl: String, apiKey: String, query: String): List<TorrentOption> {
        val base = requireSecureIndexerUrl(baseUrl, "Prowlarr")
        val url = base.newBuilder()
            .addPathSegments("api/v1/search")
            .addQueryParameter("query", query)
            .addQueryParameter("type", "search")
            .addQueryParameter("indexerIds", "-2")
            .addQueryParameter("limit", "50")
            .build()
        val request = Request.Builder().url(url).get()
            .header("Accept", "application/json")
            .header("X-Api-Key", apiKey)
            .header("User-Agent", USER_AGENT).build()
        val results = executeJsonArray(request)
        val out = mutableListOf<TorrentOption>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val name = item.optString("title").trim()
            if (name.isBlank()) continue
            val magnetValue = item.optString("magnetUrl").ifBlank { item.optString("magnet") }
            val hash = extractInfoHash(magnetValue)
                ?: item.optString("infoHash").takeIf { it.matches(Regex("(?i)^[a-f0-9]{40}$")) }
            val magnetLink = magnetValue.takeIf { it.startsWith("magnet:", true) }
                ?: hash?.let { magnet(it, name) } ?: continue
            out += option(name, "Prowlarr", item.optInt("seeders"), item.optInt("leechers"), item.optLong("size"), magnetLink)
        }
        return out
    }

    private fun requireSecureIndexerUrl(value: String, label: String): okhttp3.HttpUrl {
        val parsed = value.trim().trimEnd('/').toHttpUrlOrNull() ?: error("Invalid $label URL")
        if (parsed.scheme != "https") error("$label server must use HTTPS")
        return parsed
    }

    private fun extractInfoHash(magnetLink: String): String? =
        Regex("(?i)xt=urn:btih:([a-f0-9]{40})").find(magnetLink)?.groupValues?.getOrNull(1)

    private fun searchYts(imdbId: String, title: String): List<TorrentOption> {
        var lastError: Exception? = null
        for (host in YTS_MIRRORS) {
            val url = okhttp3.HttpUrl.Builder()
                .scheme("https").host(host.removePrefix("https://"))
                .addPathSegments("api/v2/list_movies.json")
                .addQueryParameter("query_term", imdbId)
                .addQueryParameter("limit", "5")
                .build()
            val request = Request.Builder().url(url).get().header("User-Agent", USER_AGENT).build()
            val root = try {
                executeJsonObject(request)
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                lastError = error
                continue
            }
            val movies = root.optJSONObject("data")?.optJSONArray("movies") ?: JSONArray()
            val out = mutableListOf<TorrentOption>()
            for (i in 0 until movies.length()) {
                val movie = movies.optJSONObject(i) ?: continue
                if (!movie.optString("imdb_code").equals(imdbId, ignoreCase = true)) continue
                val torrents = movie.optJSONArray("torrents") ?: continue
                for (j in 0 until torrents.length()) {
                    val torrent = torrents.optJSONObject(j) ?: continue
                    val hash = torrent.optString("hash").trim()
                    if (hash.isBlank()) continue
                    val name = movie.optString("title_long").ifBlank { title }
                    val quality = torrent.optString("quality").ifBlank { qualityFrom(name) }
                    out += TorrentOption(
                        quality = quality,
                        type = torrent.optString("type").ifBlank { "YTS" },
                        size = torrent.optString("size"),
                        seeds = torrent.optInt("seeds"),
                        magnet = magnet(hash, name),
                        source = "YTS",
                        title = name,
                        leechers = torrent.optInt("peers")
                    )
                }
            }
            return out
        }
        throw lastError ?: IllegalStateException("YTS sources unavailable")
    }

    private fun executeJsonObject(request: Request): JSONObject {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            return JSONObject(response.body?.string().orEmpty())
        }
    }

    private fun executeJsonArray(request: Request): JSONArray {
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            return JSONArray(response.body?.string().orEmpty())
        }
    }

    private fun option(
        name: String,
        source: String,
        seeds: Int,
        leechers: Int,
        bytes: Long,
        magnet: String
    ) = TorrentOption(
        quality = qualityFrom(name),
        type = source,
        size = formatSize(bytes),
        seeds = seeds,
        magnet = magnet,
        source = source,
        title = name,
        leechers = leechers,
        sizeBytes = bytes
    )

    private fun qualityFrom(name: String): String {
        val value = name.uppercase(Locale.ROOT)
        return when {
            Regex("\\b(2160P|4K|UHD)\\b").containsMatchIn(value) -> "2160p"
            Regex("\\b1440[PI]?\\b").containsMatchIn(value) -> "1440p"
            Regex("\\b1080[PI]?\\b").containsMatchIn(value) -> "1080p"
            Regex("\\b720[PI]?\\b").containsMatchIn(value) -> "720p"
            Regex("\\b480[PI]?\\b").containsMatchIn(value) -> "480p"
            Regex("\\b360[PI]?\\b").containsMatchIn(value) -> "360p"
            else -> "کیفیت نامشخص"
        }
    }

    private fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> "حجم نامشخص"
        bytes >= 1L shl 30 -> "%.2f GB".format(Locale.US, bytes / (1L shl 30).toDouble())
        bytes >= 1L shl 20 -> "%.0f MB".format(Locale.US, bytes / (1L shl 20).toDouble())
        else -> "${bytes / 1024} KB"
    }

    /** Extract release metadata and assign a balanced quality/availability score. */
    private fun rankOption(option: TorrentOption, isTv: Boolean, rules: AppPrefs.PickRules): TorrentOption {
        val name = option.title
        val text = "$name ${option.quality} ${option.type}".uppercase(Locale.ROOT)
        val resolution = when {
            Regex("\\b(2160P|4K|UHD)\\b").containsMatchIn(text) -> "2160p"
            Regex("\\b1440[PI]?\\b").containsMatchIn(text) -> "1440p"
            Regex("\\b1080[PI]?\\b").containsMatchIn(text) -> "1080p"
            Regex("\\b720[PI]?\\b").containsMatchIn(text) -> "720p"
            Regex("\\b480[PI]?\\b").containsMatchIn(text) -> "480p"
            Regex("\\b(360P|CAM|TS|TC|TELESYNC|TELECINE)\\b").containsMatchIn(text) -> "پایین"
            else -> "نامشخص"
        }
        val codec = when {
            Regex("\\b(AV1)\\b").containsMatchIn(text) -> "AV1"
            Regex("\\b(X265|H\\.?265|HEVC)\\b").containsMatchIn(text) -> "HEVC"
            Regex("\\b(X264|H\\.?264|AVC)\\b").containsMatchIn(text) -> "H.264"
            else -> "نامشخص"
        }
        val hdr = when {
            Regex("\\b(DOLBY[ ._-]?VISION|DV)\\b").containsMatchIn(text) -> "Dolby Vision"
            Regex("\\b(HDR10\\+?)\\b").containsMatchIn(text) -> "HDR"
            Regex("\\b(HDR)\\b").containsMatchIn(text) -> "HDR"
            else -> ""
        }
        val audioFormat = when {
            Regex("\\b(DOLBY[ ._-]?ATMOS|ATMOS)\\b").containsMatchIn(text) -> "Dolby Atmos"
            else -> ""
        }
        val group = Regex("-([A-Z0-9][A-Z0-9._-]{1,24})$", RegexOption.IGNORE_CASE).find(name.trim())?.groupValues?.getOrNull(1).orEmpty()
        val warnings = mutableListOf<String>()
        val camLike = Regex("\\b(CAM|HDCAM|HDTS|TS|TELESYNC|TELECINE|WORKPRINT)\\b").containsMatchIn(text)
        if (camLike) warnings += "نسخه پرده‌ای/کیفیت نامطمئن"
        if (Regex("\\b(3D|SBS|TAB)\\b").containsMatchIn(text)) warnings += "نسخه سه‌بعدی"
        if (option.sizeBytes <= 0L) warnings += "حجم ثبت نشده"

        var score = when (resolution) {
            "2160p" -> 38
            "1440p" -> 36
            "1080p" -> 34
            "720p" -> 25
            "480p" -> 12
            "پایین" -> 0
            else -> 17
        }
        // Seed availability is logarithmic so very large counts do not dominate quality.
        score += when {
            option.seeds >= 100 -> 24
            option.seeds >= 50 -> 21
            option.seeds >= 20 -> 17
            option.seeds >= 10 -> 14
            option.seeds >= 5 -> 10
            option.seeds >= 1 -> 6
            else -> 0
        }
        if (option.seeds == 0) warnings += "بدون سید"
        score += when (codec) { "AV1" -> 5; "HEVC" -> 4; "H.264" -> 2; else -> 0 }

        // Language tags in release names are not universal. Only adjust ranking when
        // the release explicitly identifies an audio/subtitle language; unknown tags
        // never cause a release to be hidden or penalized.
        val audioLanguage = detectReleaseLanguage(text, subtitle = false)
        val subtitleLanguage = detectReleaseLanguage(text, subtitle = true)
        if (rules.preferredAudioLanguage != "any" && audioLanguage != "unknown") {
            score += if (audioLanguage == rules.preferredAudioLanguage) 16 else -5
        }
        if (rules.preferredSubtitleLanguage != "any" && subtitleLanguage != "unknown") {
            score += if (subtitleLanguage == rules.preferredSubtitleLanguage) 12 else -4
        }
        when (rules.hdrMode) {
            AppPrefs.HDR_MODE_PREFER_HDR -> if (hdr.isNotBlank()) score += 10
            AppPrefs.HDR_MODE_PREFER_DV -> score += if (hdr == "Dolby Vision") 16 else if (hdr == "HDR") 5 else 0
            AppPrefs.HDR_MODE_ANY, AppPrefs.HDR_MODE_REQUIRE_HDR, AppPrefs.HDR_MODE_REQUIRE_DV -> Unit
        }
        if (rules.preferAtmos && audioFormat == "Dolby Atmos") score += 12
        val preferredGroups = rules.preferredReleaseGroups.split(Regex("[,;\n]")).map { it.trim() }.filter { it.isNotEmpty() }
        if (group.isNotBlank() && preferredGroups.any { it.equals(group, ignoreCase = true) }) score += 18
        // Strict HDR modes are filtered after merging; preference modes only affect ranking.
        // A preferred resolution changes ranking, never removes other quality levels.
        when (rules.preferredResolution) {
            "2160p" -> score += if (resolution == "2160p") 22 else if (resolution == "1080p") -6 else -10
            "1080p" -> score += if (resolution == "1080p") 22 else if (resolution == "2160p") -2 else -8
            "720p" -> score += if (resolution == "720p") 22 else if (resolution == "1080p") -3 else -7
            else -> Unit // auto: keep the base quality/availability ranking.
        }
        if (rules.minimumSeeds > 0 && option.seeds < rules.minimumSeeds) {
            score -= 12
            warnings += "سید کمتر از حداقل انتخاب‌شده"
        }
        if (option.leechers > 0 && option.seeds > 0 && option.leechers > option.seeds * 3) score -= 3

        val gib = option.sizeBytes / (1024.0 * 1024.0 * 1024.0)
        if (option.sizeBytes > 0L) {
            val plausible = if (isTv) when (resolution) {
                "2160p" -> gib in 0.7..8.0
                "1440p" -> gib in 0.5..6.0
                "1080p" -> gib in 0.25..5.0
                "720p" -> gib in 0.12..2.5
                else -> gib in 0.08..1.5
            } else when (resolution) {
                "2160p" -> gib in 3.0..35.0
                "1440p" -> gib in 2.0..24.0
                "1080p" -> gib in 1.0..18.0
                "720p" -> gib in 0.5..10.0
                "480p" -> gib in 0.25..4.0
                else -> gib in 0.2..25.0
            }
            if (plausible) score += 4 else {
                score -= 4
                warnings += "حجم غیرمعمول برای این کیفیت"
            }
        }
        when (rules.camReleaseMode) {
            AppPrefs.CAM_MODE_PREFER_NON_CAM -> if (camLike) score -= 35
            AppPrefs.CAM_MODE_SHOW_ALL -> Unit
            AppPrefs.CAM_MODE_EXCLUDE -> Unit // Removed by the shared post-merge filter above.
        }
        if (Regex("\\b(REMUX)\\b").containsMatchIn(text)) score += 3
        return option.copy(
            resolution = resolution,
            codec = codec,
            hdr = hdr,
            audioFormat = audioFormat,
            releaseGroup = group,
            score = score.coerceIn(0, 100),
            warnings = warnings
        )
    }

    /** Detect only explicit language labels, keeping unknown releases neutral. */
    private fun detectReleaseLanguage(text: String, subtitle: Boolean): String {
        val value = text.uppercase(Locale.ROOT)
        val markers = if (subtitle) {
            listOf(
                "fa" to Regex("\\b(PERSIAN|FARSI|FAS)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(PERSIAN|FARSI|FAS)\\b"),
                "en" to Regex("\\b(ENGLISH|ENG)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(ENGLISH|ENG)\\b"),
                "ar" to Regex("\\b(ARABIC|ARA)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(ARABIC|ARA)\\b"),
                "tr" to Regex("\\b(TURKISH|TUR)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(TURKISH|TUR)\\b"),
                "ja" to Regex("\\b(JAPANESE|JPN)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(JAPANESE|JPN)\\b"),
                "fr" to Regex("\\b(FRENCH|FRA)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(FRENCH|FRA)\\b"),
                "de" to Regex("\\b(GERMAN|DEU)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(GERMAN|DEU)\\b"),
                "ru" to Regex("\\b(RUSSIAN|RUS)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(RUSSIAN|RUS)\\b"),
                "es" to Regex("\\b(SPANISH|SPA)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(SPANISH|SPA)\\b"),
                "hi" to Regex("\\b(HINDI|HIN)\\s*(SUB|SUBS|SUBTITLE|SUBTITLES)\\b|\\b(SUB|SUBS|SUBTITLE|SUBTITLES)\\s*(HINDI|HIN)\\b")
            )
        } else {
            listOf(
                "fa" to Regex("\\b(PERSIAN|FARSI|FAS)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(PERSIAN|FARSI|FAS)\\b"),
                "en" to Regex("\\b(ENGLISH|ENG)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(ENGLISH|ENG)\\b"),
                "ar" to Regex("\\b(ARABIC|ARA)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(ARABIC|ARA)\\b"),
                "tr" to Regex("\\b(TURKISH|TUR)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(TURKISH|TUR)\\b"),
                "ja" to Regex("\\b(JAPANESE|JPN)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(JAPANESE|JPN)\\b"),
                "fr" to Regex("\\b(FRENCH|FRA)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(FRENCH|FRA)\\b"),
                "de" to Regex("\\b(GERMAN|DEU)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(GERMAN|DEU)\\b"),
                "ru" to Regex("\\b(RUSSIAN|RUS)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(RUSSIAN|RUS)\\b"),
                "es" to Regex("\\b(SPANISH|SPA)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(SPANISH|SPA)\\b"),
                "hi" to Regex("\\b(HINDI|HIN)[ ._-]*(DUB|DUBBED|AUDIO)\\b|\\b(DUB|DUBBED)[ ._-]*(HINDI|HIN)\\b")
            )
        }
        return markers.firstOrNull { (_, regex) -> regex.containsMatchIn(value) }?.first ?: "unknown"
    }

    /**
     * Prefer the torrent info-hash. Without it, create a normalized title fingerprint
     * that ignores common technical tags and trailing release-group labels.
     */
    private fun dedupeKey(option: TorrentOption): String {
        val hash = Regex("(?i)btih:([a-f0-9]{32,40})").find(option.magnet)?.groupValues?.getOrNull(1)
        if (!hash.isNullOrBlank()) return "hash:${hash.lowercase(Locale.ROOT)}"

        var title = option.title.uppercase(Locale.ROOT).trim()
        title = title.replace(Regex("\\[[^]]{1,60}]"), " ")
        title = title.replace(Regex("\\((?:2160P|1080P|720P|4K|WEB[- .]?DL|BLURAY|BRRIP|HDR10?\\+?|DOLBY[ ._-]?VISION|REMUX|X26[45]|H\\.?26[45]|HEVC|AV1|AAC|DTS|DDP?5?\\.?1|ATMOS)[^)]*\\)"), " ")
        title = title.replace(Regex("\\b(2160P|1080[PI]?|720[PI]?|480[PI]?|4K|UHD|WEB[- .]?DL|WEBRIP|BLURAY|BRRIP|BDRIP|HDR10?\\+?|DOLBY[ ._-]?VISION|REMUX|X26[45]|H\\.?26[45]|HEVC|AV1|AAC|DTS|DDP?5?\\.?1|ATMOS|PROPER|REPACK|EXTENDED|UNRATED|LIMITED|MULTI|DUAL)\\b"), " ")
        title = title.replace(Regex("-[A-Z0-9][A-Z0-9._-]{1,24}$"), " ")
        val normalized = title.replace(Regex("[^\\p{L}\\p{N}]"), "")
        return "title:${normalized.ifBlank { option.title.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]"), "") }}"
    }

    private fun magnet(hash: String, name: String): String = buildString {
        append("magnet:?xt=urn:btih:").append(hash)
        if (name.isNotBlank()) append("&dn=").append(Uri.encode(name))
        TRACKERS.forEach { append("&tr=").append(Uri.encode(it)) }
    }

    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36"
}
