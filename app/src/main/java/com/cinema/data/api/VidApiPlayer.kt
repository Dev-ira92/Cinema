package com.cinema.data.api

import android.net.Uri

/** One embeddable player site. Both servers are played by the in-app player after the video link is extracted. */
data class EmbedServer(val id: String, val label: String, val host: String)

object Server2 {

    const val HOST = "player.cinezo.live"
    const val HOST2 = "vidfast.pro"

    val servers = listOf(
        EmbedServer("s1", "سرور ۱", HOST),
        EmbedServer("s2", "سرور ۲", HOST2)
    )

    // vidfast.pro redirects to vidfast.vc
    private val ALLOWED_HOSTS = setOf(HOST, HOST2, "vidfast.vc")

    private fun digits(id: String?): String? = id?.filter { it.isDigit() }?.ifBlank { null }

    /** Subtitle language for Server 1's own player ("" = off). */
    private fun langQuery(lang: String): String = if (lang.isBlank()) "" else "?lang=$lang"

    // ── Server 1 (Cinezo) ────────────────────────────────────────────────────

    fun movieUrl(tmdbId: String?, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return "https://$HOST/embed/movie/$id${langQuery(subLang)}"
    }

    fun tvUrl(tmdbId: String?, season: Int, episode: Int, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return "https://$HOST/embed/tv/$id/$season/$episode${langQuery(subLang)}"
    }

    // ── Any server by index ──────────────────────────────────────────────────

    fun movieUrlFor(index: Int, tmdbId: String?, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return when (servers.getOrNull(index)?.id) {
            "s1" -> movieUrl(id, subLang)
            "s2" -> "https://$HOST2/movie/$id?autoPlay=true"
            else -> null
        }
    }

    fun tvUrlFor(index: Int, tmdbId: String?, season: Int, episode: Int, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return when (servers.getOrNull(index)?.id) {
            "s1" -> tvUrl(id, season, episode, subLang)
            "s2" -> "https://$HOST2/tv/$id/$season/$episode?autoPlay=true"
            else -> null
        }
    }

    // ── Page rules ───────────────────────────────────────────────────────────

    fun isAllowedUrl(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host in ALLOWED_HOSTS
    }

    /** Both servers are extracted silently, so no page needs the user. */
    @Suppress("UNUSED_PARAMETER")
    fun isInteractive(url: String): Boolean = false

    /** The page that makes the video requests: its address must be the Referer of the video requests. */
    fun refererFor(pageUrl: String): String {
        val host = Uri.parse(pageUrl).host.orEmpty()
        return if (host.startsWith("vidfast")) "https://vidfast.vc/" else "https://$HOST/"
    }
}
