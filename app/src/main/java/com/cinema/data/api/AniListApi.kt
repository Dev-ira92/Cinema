package com.cinema.data.api

import com.cinema.data.model.AnimeItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object AniListApi {

    private const val URL = "https://graphql.anilist.co"

    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    suspend fun popular(page: Int = 1, perPage: Int = 24): List<AnimeItem> =
        withContext(Dispatchers.IO) {
            val query = """
                query (${'$'}page: Int, ${'$'}perPage: Int) {
                  Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                    media(sort: POPULARITY_DESC, type: ANIME, isAdult: false) {
                      id title { romaji english } coverImage { large }
                      averageScore episodes startDate { year }
                    }
                  }
                }
            """.trimIndent()
            val vars = """{"page":$page,"perPage":$perPage}"""
            graphql(query, vars)
                .optJSONObject("data")
                ?.optJSONObject("Page")
                ?.optJSONArray("media")
                ?.let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        arr.optJSONObject(i)?.toAnimeItem()
                    }
                } ?: emptyList()
        }

    suspend fun search(title: String, page: Int = 1): List<AnimeItem> =
        withContext(Dispatchers.IO) {
            val query = """
                query (${'$'}search: String, ${'$'}page: Int) {
                  Page(page: ${'$'}page, perPage: 24) {
                    media(search: ${'$'}search, type: ANIME, isAdult: false) {
                      id title { romaji english } coverImage { large }
                      averageScore episodes startDate { year }
                    }
                  }
                }
            """.trimIndent()
            val vars = """{"search":${JSONObject.quote(title)},"page":$page}"""
            graphql(query, vars)
                .optJSONObject("data")
                ?.optJSONObject("Page")
                ?.optJSONArray("media")
                ?.let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        arr.optJSONObject(i)?.toAnimeItem()
                    }
                } ?: emptyList()
        }

    /** sort: TRENDING_DESC | POPULARITY_DESC | SCORE_DESC | START_DATE_DESC, status: RELEASING | NOT_YET_RELEASED | null */
    suspend fun browse(sort: String, status: String? = null, page: Int = 1, perPage: Int = 20): List<AnimeItem> =
        withContext(Dispatchers.IO) {
            val statusArg = if (status != null) ", status: $status" else ""
            val query = """
                query (${'$'}page: Int, ${'$'}perPage: Int) {
                  Page(page: ${'$'}page, perPage: ${'$'}perPage) {
                    media(sort: $sort, type: ANIME, isAdult: false$statusArg) {
                      id title { romaji english } coverImage { large }
                      averageScore episodes startDate { year }
                    }
                  }
                }
            """.trimIndent()
            val vars = """{"page":$page,"perPage":$perPage}"""
            graphql(query, vars)
                .optJSONObject("data")
                ?.optJSONObject("Page")
                ?.optJSONArray("media")
                ?.let { arr ->
                    (0 until arr.length()).mapNotNull { i ->
                        arr.optJSONObject(i)?.toAnimeItem()
                    }
                } ?: emptyList()
        }

    /** Full info for the anime page. Null on network error. */
    suspend fun details(id: Int): com.cinema.data.model.AnimeDetails? = withContext(Dispatchers.IO) {
        runCatching {
            val query = """
                query (${'$'}id: Int) {
                  Media(id: ${'$'}id, type: ANIME) {
                    description(asHtml: false) genres status format duration episodes season seasonYear
                    studios(isMain: true) { nodes { name } }
                    nextAiringEpisode { episode timeUntilAiring }
                    recommendations(perPage: 12, sort: RATING_DESC) {
                      nodes { mediaRecommendation {
                        id title { romaji english } coverImage { large }
                        averageScore episodes startDate { year }
                      } }
                    }
                  }
                }
            """.trimIndent()
            val media = graphql(query, """{"id":$id}""").optJSONObject("data")?.optJSONObject("Media")
                ?: return@runCatching null

            val total = media.optInt("episodes", 0)
            val status = media.str("status")
            val next = media.optJSONObject("nextAiringEpisode")
            val nextEp = next?.optInt("episode", 0) ?: 0
            val days = next?.optInt("timeUntilAiring", -1)?.let { if (it >= 0) it / 86400 else -1 } ?: -1
            val available = when {
                status == "NOT_YET_RELEASED" -> 0
                status == "RELEASING" && nextEp > 1 -> nextEp - 1
                else -> total
            }
            val genres = media.optJSONArray("genres")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
            val studio = media.optJSONObject("studios")?.optJSONArray("nodes")?.optJSONObject(0)?.optString("name").orEmpty()
            val season = listOf(media.str("season"), media.optInt("seasonYear", 0).takeIf { it > 0 }?.toString().orEmpty())
                .filter { it.isNotBlank() && it != "null" }.joinToString(" ")
            val recs = media.optJSONObject("recommendations")?.optJSONArray("nodes")?.let { arr ->
                (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.optJSONObject("mediaRecommendation")?.toAnimeItem()
                }
            }.orEmpty()

            com.cinema.data.model.AnimeDetails(
                description = cleanHtml(media.str("description")),
                genres = genres,
                status = status,
                format = media.str("format"),
                studio = studio,
                durationMin = media.optInt("duration", 0),
                totalEpisodes = total,
                available = available,
                nextEpisode = nextEp,
                daysToNext = days,
                season = season,
                recommendations = recs
            )
        }.getOrNull()
    }

    private fun JSONObject.str(name: String): String = if (isNull(name)) "" else optString(name)

    private fun cleanHtml(raw: String): String =
        raw.replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&quot;", "\"").replace("&amp;", "&").replace("&#039;", "'")
            .replace("&lt;", "<").replace("&gt;", ">")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

    private fun graphql(query: String, variables: String): JSONObject {
        val body = """{"query":${JSONObject.quote(query)},"variables":$variables}"""
            .toRequestBody("application/json".toMediaType())
        val req = Request.Builder().url(URL).post(body).build()
        http.newCall(req).execute().use { resp ->
            val str = resp.body?.string() ?: return JSONObject()
            return JSONObject(str)
        }
    }

    private fun JSONObject.toAnimeItem(): AnimeItem? {
        val id = optInt("id", -1).takeIf { it > 0 } ?: return null
        val titleObj = optJSONObject("title")
        val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() }
            ?: titleObj?.optString("romaji") ?: return null
        val poster = optJSONObject("coverImage")?.optString("large")
        val score = optInt("averageScore", 0).takeIf { it > 0 }
            ?.let { String.format("%.1f", it / 10.0) } ?: ""
        val episodes = optInt("episodes", 0)
        val year = optJSONObject("startDate")?.optInt("year", 0)
            ?.takeIf { it > 0 }?.toString() ?: ""
        return AnimeItem(
            anilistId = id,
            title     = title,
            posterUrl = poster,
            rating    = score,
            episodes  = episodes,
            year      = year
        )
    }
}
