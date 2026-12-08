package com.cinema.data.api

import android.net.Uri

/** One embeddable player site. [auto] = the link can be extracted silently (only server 1). */
data class EmbedServer(val id: String, val label: String, val host: String, val auto: Boolean)

/**
 * Play servers. Server 1 (Cinezo) is played by the in-app player after the video link is extracted.
 * All other servers are opened as a visible page (some show a captcha you solve by hand).
 * Which of them have a given title depends on the server itself.
 */
object Server2 {

    const val HOST = "player.cinezo.live"
    const val HOST2 = "streamimdb.ru"

    val servers = listOf(
        EmbedServer("s1", "سرور ۱", HOST, true),
        EmbedServer("s2", "سرور ۲", HOST2, false),
        EmbedServer("s3", "سرور ۳", "vidsrc.to", false),
        EmbedServer("s4", "سرور ۴", "vidsrc.cc", false),
        EmbedServer("s5", "سرور ۵", "embed.su", false),
        EmbedServer("s6", "سرور ۶", "www.2embed.cc", false),
        EmbedServer("s7", "سرور ۷", "vidlink.pro", false),
        EmbedServer("s8", "سرور ۸", "multiembed.mov", false)
    )

    private val ALLOWED_HOSTS: Set<String> =
        servers.map { it.host }.toSet() + setOf("nextgencloudfabric.com", "2embed.cc")

    private fun digits(id: String?): String? = id?.filter { it.isDigit() }?.ifBlank { null }

    /** Subtitle language for Server 1's own player ("" = off). */
    private fun langQuery(lang: String): String =
        if (lang.isBlank()) "" else "?lang=$lang"

    // ── Server 1 (Cinezo) ────────────────────────────────────────────────────

    fun movieUrl(tmdbId: String?, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return "https://$HOST/embed/movie/$id${langQuery(subLang)}"
    }

    fun tvUrl(tmdbId: String?, season: Int, episode: Int, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return "https://$HOST/embed/tv/$id/$season/$episode${langQuery(subLang)}"
    }

    fun animeUrl(anilistId: Int, episode: Int, dub: Boolean = false, subLang: String = ""): String =
        "https://$HOST/embed/anime/$anilistId/$episode?dub=$dub" + (if (subLang.isBlank()) "" else "&lang=$subLang")

    // ── Any server by index ──────────────────────────────────────────────────

    fun movieUrlFor(index: Int, tmdbId: String?, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return when (servers.getOrNull(index)?.id) {
            "s1" -> movieUrl(id, subLang)
            "s2" -> "https://$HOST2/embed/movie/$id"
            "s3" -> "https://vidsrc.to/embed/movie/$id"
            "s4" -> "https://vidsrc.cc/v2/embed/movie/$id"
            "s5" -> "https://embed.su/embed/movie/$id"
            "s6" -> "https://www.2embed.cc/embed/$id"
            "s7" -> "https://vidlink.pro/movie/$id"
            "s8" -> "https://multiembed.mov/?video_id=$id&tmdb=1"
            else -> null
        }
    }

    fun tvUrlFor(index: Int, tmdbId: String?, season: Int, episode: Int, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return when (servers.getOrNull(index)?.id) {
            "s1" -> tvUrl(id, season, episode, subLang)
            "s2" -> "https://$HOST2/embed/tv/$id/$season/$episode"
            "s3" -> "https://vidsrc.to/embed/tv/$id/$season/$episode"
            "s4" -> "https://vidsrc.cc/v2/embed/tv/$id/$season/$episode"
            "s5" -> "https://embed.su/embed/tv/$id/$season/$episode"
            "s6" -> "https://www.2embed.cc/embedtv/$id&s=$season&e=$episode"
            "s7" -> "https://vidlink.pro/tv/$id/$season/$episode"
            "s8" -> "https://multiembed.mov/?video_id=$id&tmdb=1&s=$season&e=$episode"
            else -> null
        }
    }

    // ── Page rules ───────────────────────────────────────────────────────────

    fun isAllowedUrl(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host in ALLOWED_HOSTS
    }

    /** True for every server except Server 1: shown as a visible page, never extracted silently. */
    fun isInteractive(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host != HOST && host in ALLOWED_HOSTS
    }
}
