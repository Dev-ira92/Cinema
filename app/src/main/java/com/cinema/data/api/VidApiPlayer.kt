package com.cinema.data.api

import android.net.Uri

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

    fun animeUrl(anilistId: Int, episode: Int, dub: Boolean = false): String =
        "$BASE/anime/$anilistId/$episode?dub=$dub"

    fun isAllowedUrl(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host == HOST
    }
}
