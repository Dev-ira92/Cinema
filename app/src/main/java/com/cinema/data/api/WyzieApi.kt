package com.cinema.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

/** A subtitle file found by title id. [lang] is a language code ("fa", "en"…). */
data class SubtitleFile(val url: String, val lang: String, val label: String, val format: String)

/**
 * Subtitle search by TMDB id (the same service the vidfast player uses: its "wyzie?id=…" request).
 * Best-effort: any failure returns an empty list, playback never depends on it.
 */
object WyzieApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun search(
        tmdbId: String, season: Int?, episode: Int?, language: String, releaseTitle: String = ""
    ): List<SubtitleFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val b = "https://sub.wyzie.ru/search".toHttpUrl().newBuilder()
                    .addQueryParameter("id", tmdbId)
                    .addQueryParameter("format", "srt")
                    .addQueryParameter("encoding", "utf-8")
                if (language.isNotBlank()) b.addQueryParameter("language", language)
                if (season != null && episode != null) {
                    b.addQueryParameter("season", season.toString())
                    b.addQueryParameter("episode", episode.toString())
                }
                client.newCall(Request.Builder().url(b.build()).build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<SubtitleFile>()
                    val arr = JSONArray(resp.body?.string().orEmpty())
                    (0 until arr.length()).mapNotNull { i ->
                        val o = arr.optJSONObject(i) ?: return@mapNotNull null
                        val url = o.optString("url").takeIf { it.startsWith("http") } ?: return@mapNotNull null
                        val lang = o.optString("language").ifBlank { language }
                        SubtitleFile(
                            url = url,
                            lang = lang,
                            label = o.optString("display").ifBlank { lang },
                            format = o.optString("format").ifBlank { "srt" }.lowercase()
                        )
                    }
                        .map { file -> file to SubtitleMatcher.score(file.label, releaseTitle, season, episode, file.format) }
                        .filter { (_, score) -> score != Int.MIN_VALUE }
                        .sortedByDescending { (_, score) -> score }
                        .map { (file, _) -> file }
                }
            }.getOrDefault(emptyList())
        }
}
