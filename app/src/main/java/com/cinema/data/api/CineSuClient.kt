package com.cinema.data.api

/**
 * Direct Android-side URL builder for CineSu's public HLS manifest pattern.
 * No Node.js process, browser automation, proxy, or page scraping is used.
 */
object CineSuClient {
    private const val BASE_URL = "https://cine.su/v1/stream/master"

    private fun validTmdbId(tmdbId: String?): String? =
        tmdbId?.trim()?.takeIf { it.matches(Regex("\\d{1,20}")) }

    fun movieUrl(tmdbId: String?): String? {
        val id = validTmdbId(tmdbId) ?: return null
        return "$BASE_URL/movie/$id.m3u8"
    }

    fun tvUrl(tmdbId: String?, season: Int, episode: Int): String? {
        val id = validTmdbId(tmdbId) ?: return null
        if (season !in 0..99 || episode !in 1..9999) return null
        return "$BASE_URL/tv/$id/$season/$episode.m3u8"
    }
}
