package com.cinema.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Direct Android client for the public VidApi stream endpoint. No Node/Playwright backend. */
object VidApiPlaybackClient {
    const val REFERER = "https://brightpathsignals.com/"
    const val ORIGIN = "https://brightpathsignals.com"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36"
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<List<CineProResolvedSource>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(tmdbId.matches(Regex("\\d{1,20}"))) { "شناسه TMDB معتبر نیست." }
                if (isTv) require(season in 0..99 && episode in 1..9999) { "فصل یا قسمت معتبر نیست." }
                val url = okhttp3.HttpUrl.Builder()
                    .scheme("https").host("streamdata.vaplayer.ru").addPathSegment("api.php")
                    .addQueryParameter("tmdb", tmdbId)
                    .addQueryParameter("type", if (isTv) "tv" else "movie")
                    .apply { if (isTv) { addQueryParameter("season", season.toString()); addQueryParameter("episode", episode.toString()) } }
                    .build()
                val request = Request.Builder().url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Referer", REFERER)
                    .header("Origin", ORIGIN)
                    .header("Accept", "*/*")
                    .get().build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    check(response.isSuccessful) { "VidApi پاسخ نداد (HTTP ${response.code})." }
                    val json = JSONObject(body)
                    check(json.optString("status_code") == "200") { "VidApi منبعی برنگرداند (وضعیت ${json.optString("status_code", "نامشخص")})." }
                    val data = json.optJSONObject("data") ?: error("پاسخ VidApi ناقص است.")
                    val urls = data.optJSONArray("stream_urls") ?: error("لینک پخش در پاسخ VidApi وجود ندارد.")
                    buildList {
                        for (i in 0 until urls.length()) {
                            val stream = urls.optString(i).trim()
                            val parsed = stream.toHttpUrlOrNull() ?: continue
                            if (parsed.isHttps) add(CineProResolvedSource(
                                id = "vidapi_$i", provider = "VidApi", quality = data.optString("file_name", "کیفیت نامشخص"),
                                type = if (stream.substringBefore('?').endsWith(".mp4", true)) "mp4" else "hls", url = stream
                            ))
                        }
                    }.distinctBy { it.url }.also { check(it.isNotEmpty()) { "VidApi لینک HTTPS قابل پخش ارائه نکرد." } }
                }
            }
        }
}

/** Per-playback request headers; applied to the master playlist and its child HLS requests. */
object PlaybackRequestHeaders {
    private val registered = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
    fun register(url: String, headers: Map<String, String>) { registered[url] = headers }
    fun headersFor(url: String): Map<String, String>? = registered[url]
    fun isRegistered(url: String): Boolean = registered.containsKey(url)
}
