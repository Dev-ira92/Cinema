package com.cinema.data.api

import android.net.Uri

/**
 * Zendaya / cinezo embed server.
 *   movie: https://player.cinezo.live/embed/movie/{tmdb_id}
 *   tv:    https://player.cinezo.live/embed/tv/{tmdb_id}
 *
 * Uses TMDB numeric IDs — NOT IMDb tt-prefixed IDs.
 * The player internally calls proxy.yenime.net with sources=zendaya.
 */
object Server2 {

    const val HOST = "player.cinezo.live"

    private const val BASE = "https://$HOST/embed"

    /** Build a watch URL from a TMDB numeric id (e.g. "128077"). */
    fun watchUrl(tmdbId: String?, isTv: Boolean): String? {
        val id = tmdbId?.filter { it.isDigit() }?.ifBlank { null } ?: return null
        return if (isTv) "$BASE/tv/$id" else "$BASE/movie/$id"
    }

    fun isAllowedUrl(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host == HOST || host == "proxy.yenime.net"
    }
}
