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
