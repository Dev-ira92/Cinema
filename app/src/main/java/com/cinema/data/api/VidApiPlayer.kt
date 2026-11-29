package com.cinema.data.api

import android.net.Uri

/**
 * Cinezo embed server.
 *   فیلم:  https://player.cinezo.live/embed/movie/{tmdbId}
 *   سریال: https://player.cinezo.live/embed/tv/{tmdbId}/{season}/{episode}
 *
 * برای سریال season و episode اجباری هستن.
 * از TMDB numeric ID استفاده می‌کنه، نه IMDb tt-prefix.
 */
object Server2 {

    const val HOST = "player.cinezo.live"

    private const val BASE = "https://$HOST/embed"

    fun movieUrl(tmdbId: String?): String? {
        val id = tmdbId?.filter { it.isDigit() }?.ifBlank { null } ?: return null
        return "$BASE/movie/$id"
    }

    fun tvUrl(tmdbId: String?, season: Int, episode: Int): String? {
        val id = tmdbId?.filter { it.isDigit() }?.ifBlank { null } ?: return null
        return "$BASE/tv/$id/$season/$episode"
    }

    fun isAllowedUrl(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host == HOST
    }
}
