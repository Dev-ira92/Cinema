package com.cinema.data.api

import android.net.Uri

object Server2 {

    const val HOST = "player.cinezo.live"

    /** Second server. Its page shows a rotate-captcha the user solves by hand, so it opens as a visible page. */
    const val HOST2 = "streamimdb.ru"
    private val ALLOWED_HOSTS = setOf(HOST, HOST2, "nextgencloudfabric.com")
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

    fun movieUrl2(tmdbId: String?): String? {
        val id = tmdbId?.filter { it.isDigit() }?.ifBlank { null } ?: return null
        return "https://$HOST2/embed/movie/$id"
    }

    fun tvUrl2(tmdbId: String?, season: Int, episode: Int): String? {
        val id = tmdbId?.filter { it.isDigit() }?.ifBlank { null } ?: return null
        return "https://$HOST2/embed/tv/$id/$season/$episode"
    }

    /** True for pages that need the user (captcha): they are shown as a visible page, never extracted silently. */
    fun isInteractive(url: String): Boolean = Uri.parse(url).host == HOST2

    fun isAllowedUrl(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host in ALLOWED_HOSTS
    }
}
