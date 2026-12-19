package com.cinema.data.api

import android.content.Context
import com.cinema.data.AppPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

/** Client for the user's separately hosted VidSrc Playwright service. */
object VidSrcScraperClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .callTimeout(130, TimeUnit.SECONDS)
        .build()

    fun validBase(value: String): Boolean = runCatching {
        val uri = URI(value.trim().trimEnd('/'))
        uri.scheme in setOf("https", "http") && !uri.host.isNullOrBlank() &&
            uri.userInfo == null && uri.query == null && uri.fragment == null
    }.getOrDefault(false)

    fun isConfigured(context: Context): Boolean = validBase(AppPrefs.vidSrcScraperBaseUrl(context))

    suspend fun health(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = AppPrefs.vidSrcScraperBaseUrl(context)
            require(validBase(base)) { "آدرس VidSrc Scraper تنظیم نشده است." }
            val request = Request.Builder().url("$base/").get().build()
            client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code}" }
                "VidSrc Scraper · connected"
            }
        }
    }

    suspend fun resolve(context: Context, tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<List<CineProResolvedSource>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val base = AppPrefs.vidSrcScraperBaseUrl(context)
                require(validBase(base)) { "ابتدا آدرس VidSrc Scraper را در تنظیمات پخش وارد کن." }
                require(tmdbId.matches(Regex("\\d{1,20}"))) { "شناسه TMDB معتبر نیست." }
                val query = buildString {
                    append("type=").append(if (isTv) "tv" else "movie")
                    append("&tmdb_id=").append(URLEncoder.encode(tmdbId, StandardCharsets.UTF_8.name()))
                    if (isTv) { append("&season=").append(season); append("&episode=").append(episode) }
                }
                val request = Request.Builder().url("$base/extract?$query").get().build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    check(response.isSuccessful) { "VidSrc Scraper پاسخ نداد (HTTP ${response.code})." }
                    val json = JSONObject(body)
                    val results = json.optJSONObject("results")
                    val sources = buildList {
                        if (results != null) {
                            val keys = results.keys()
                            while (keys.hasNext()) {
                                val domain = keys.next()
                                val entry = results.optJSONObject(domain) ?: continue
                                val stream = entry.optString("hls_url").takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: continue
                                add(CineProResolvedSource(domain, domain.removePrefix("https://").removePrefix("http://"), "HLS", "hls", stream))
                            }
                        }
                    }.distinctBy { it.url }
                    check(sources.isNotEmpty()) { "هیچ‌یک از دامنه‌های VidSrc منبع HLS قابل پخش برنگرداند." }
                    sources
                }
            }
        }
}
