package com.cinema.data.api

import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Direct, keyless TSDB client. All traffic originates from the user's device. */
class SubtitleApi(
    private val client: OkHttpClient = defaultClient
) {
    companion object {
        private const val BASE = "https://api.thesubtitledb.org"
        private val defaultClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(35, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    suspend fun lookupByImdb(imdbId: String, lang: String = "fa", season: Int? = null, episode: Int? = null): SubtitleLookupResult {
        val id = imdbId.trim().removePrefix("tt").let { "tt$it" }
        val path = if (season != null && episode != null) "/v1/by-imdb/$id/season/$season/episode/$episode" else "/v1/by-imdb/$id"
        return lookup(path, mapOf("lang" to lang, "format" to "srt", "limit" to "20"))
    }

    suspend fun lookupByTmdb(tmdbId: Int, type: String, lang: String = "fa", season: Int? = null, episode: Int? = null): SubtitleLookupResult {
        val mediaType = if (type.equals("tv", true) || type.equals("series", true)) "tv" else "movie"
        val path = if (mediaType == "tv" && season != null && episode != null)
            "/v1/by-tmdb/tv/$tmdbId/season/$season/episode/$episode"
        else "/v1/by-tmdb/$mediaType/$tmdbId"
        return lookup(path, mapOf("lang" to lang))
    }

    suspend fun lookupByReleaseName(releaseName: String, lang: String = "fa"): SubtitleLookupResult =
        lookup("/v1/by-releasename", mapOf("release" to releaseName))

    suspend fun searchByTitle(query: String, lang: String = "fa"): SubtitleLookupResult =
        lookup("/v1/by-search", mapOf("q" to query))

    suspend fun downloadSubtitle(downloadUrl: String, format: String = "vtt"): ByteArray {
        val parsed = downloadUrl.toHttpUrl()
        require(parsed.isHttps && parsed.host == "api.thesubtitledb.org") { "Untrusted subtitle download host" }
        val url = parsed.newBuilder().removeAllQueryParameters("format").addQueryParameter("format", format).build()
        return executeBytes(url.toString())
    }

    private suspend fun lookup(path: String, params: Map<String, String>): SubtitleLookupResult {
        val base = "$BASE$path".toHttpUrl().newBuilder()
        params.forEach { (k, v) -> if (v.isNotBlank()) base.addQueryParameter(k, v) }
        val bytes = executeBytes(base.build().toString(), notFoundIsEmpty = true)
        if (bytes.isEmpty()) return SubtitleLookupResult.empty()
        return runCatching { com.google.gson.Gson().fromJson(String(bytes, Charsets.UTF_8), SubtitleLookupResult::class.java) }
            .getOrNull() ?: SubtitleLookupResult.empty()
    }

    private suspend fun executeBytes(url: String, notFoundIsEmpty: Boolean = false): ByteArray {
        var networkAttempt = 0
        var serviceAttempt = 0
        while (true) {
            try {
                val request = Request.Builder().url(url)
                    .header("User-Agent", "Cinema/1.0 (Android)")
                    .header("Accept", "application/json, text/vtt, text/plain, */*")
                    .build()
                var retryDelaySeconds: Long? = null
                var payload: ByteArray? = null
                client.newCall(request).execute().use { response ->
                    when {
                        response.code == 404 && notFoundIsEmpty -> payload = ByteArray(0)
                        response.code == 429 || response.code == 503 -> {
                            if (serviceAttempt >= 2) throw IOException("TSDB temporarily unavailable (${response.code})")
                            retryDelaySeconds = response.header("Retry-After")?.toLongOrNull()?.coerceIn(1, 300)
                                ?: (2L shl serviceAttempt)
                            serviceAttempt++
                        }
                        !response.isSuccessful -> throw IOException("TSDB HTTP ${response.code}")
                        else -> {
                            val body = response.body
                            if (body != null && body.contentLength() > 16L * 1024L * 1024L) throw IOException("Subtitle response is too large")
                            val bytes = body?.bytes() ?: ByteArray(0)
                            if (bytes.size > 16 * 1024 * 1024) throw IOException("Subtitle response is too large")
                            payload = bytes
                        }
                    }
                }
                if (retryDelaySeconds != null) {
                    delay(retryDelaySeconds!! * 1000L)
                    continue
                }
                return payload ?: ByteArray(0)
            } catch (e: IOException) {
                if (networkAttempt >= 2) throw e
                delay(500L shl networkAttempt)
                networkAttempt++
            }
        }
    }

}
