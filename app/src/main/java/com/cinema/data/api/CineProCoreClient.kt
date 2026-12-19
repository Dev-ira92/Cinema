package com.cinema.data.api

import com.cinema.data.AppPrefs
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/** OMSS-compatible client for a privately hosted CinePro Core instance. */
data class CineProResolvedSource(
    val id: String,
    val provider: String,
    val quality: String,
    val type: String,
    val url: String
)

object CineProCoreClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(100, TimeUnit.SECONDS)
        .build()

    fun isConfigured(context: Context): Boolean = validBase(AppPrefs.cineProBaseUrl(context))

    fun configuredHost(context: Context): String? = runCatching {
        URI(AppPrefs.cineProBaseUrl(context)).host?.lowercase()
    }.getOrNull()

    fun validBase(value: String): Boolean = runCatching {
        val uri = URI(value.trim().trimEnd('/'))
        uri.scheme in setOf("https", "http") && !uri.host.isNullOrBlank() &&
            uri.userInfo == null && uri.query == null && uri.fragment == null
    }.getOrDefault(false)

    suspend fun health(context: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = AppPrefs.cineProBaseUrl(context)
            require(validBase(base)) { "آدرس CinePro Core تنظیم نشده است." }
            val request = Request.Builder().url("$base/").get().build()
            client.newCall(request).execute().use { response ->
                check(response.isSuccessful) { "HTTP ${response.code}" }
                val json = JSONObject(response.body?.string().orEmpty())
                check(json.optString("spec") == "omss" || json.has("status")) { "پاسخ سرور OMSS معتبر نیست." }
                json.optString("name", "CinePro Core") + " · " + json.optString("status", "connected")
            }
        }
    }

    suspend fun resolve(
        context: Context, tmdbId: String, isTv: Boolean, season: Int, episode: Int
    ): Result<List<CineProResolvedSource>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = AppPrefs.cineProBaseUrl(context)
            require(validBase(base)) { "ابتدا آدرس سرور CinePro Core را در تنظیمات پخش وارد کن." }
            require(tmdbId.matches(Regex("\\d{1,20}"))) { "شناسه TMDB معتبر نیست." }
            val path = if (isTv) {
                require(season in 0..99 && episode in 1..9999) { "شماره فصل یا قسمت معتبر نیست." }
                "/v1/tv/$tmdbId/seasons/$season/episodes/$episode"
            } else "/v1/movies/$tmdbId"
            val request = Request.Builder().url(base + path).get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                check(response.isSuccessful) {
                    val message = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                    message?.takeIf { it.isNotBlank() } ?: "CinePro Core پاسخ نداد (HTTP ${response.code})."
                }
                val json = JSONObject(body)
                val array = json.optJSONArray("sources")
                val result = buildList {
                    if (array != null) for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val raw = item.optString("url").takeIf { it.isNotBlank() } ?: continue
                        val resolved = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else base + "/" + raw.trimStart('/')
                        val provider = item.optJSONObject("provider")?.optString("name")?.takeIf { it.isNotBlank() } ?: "CinePro Source ${i + 1}"
                        add(CineProResolvedSource(
                            id = item.optString("id", "source_$i"),
                            provider = provider,
                            quality = item.optString("quality", "نامشخص"),
                            type = item.optString("type", "stream"),
                            url = resolved
                        ))
                    }
                }.distinctBy { it.url }
                check(result.isNotEmpty()) { "برای این عنوان منبع پخشی پیدا نشد." }
                result
            }
        }
    }
}
