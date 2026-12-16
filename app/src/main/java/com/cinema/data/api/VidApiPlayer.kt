package com.cinema.data.api

import android.net.Uri

/** One embeddable player site. Both servers are played by the in-app player after the video link is extracted. */
data class EmbedServer(val id: String, val label: String, val host: String)

object Server2 {

    const val HOST = "player.cinezo.live"
    const val HOST2 = "vidfast.pro"

    /** The first server of the original app (VidAPI player). It takes an IMDb id (tt…) or a TMDB id and `ds_lang` for subtitles. */
    const val HOST3 = "vaplayer.ru"

    /** Display order: vidfast first, Cinezo second. Code must look servers up by id, never by position. */
    val servers = listOf(
        EmbedServer("s2", "سرور ۱", HOST2),
        EmbedServer("s1", "سرور ۲", HOST),
        EmbedServer("s3", "سرور ۳", HOST3)
    )

    /** Index of Cinezo ("s1"): the only server whose video link the downloader can extract. */
    val extractableIndex: Int get() = servers.indexOfFirst { it.id == "s1" }.coerceAtLeast(0)

    // vidfast.pro redirects to vidfast.vc
    private val ALLOWED_HOSTS = setOf(HOST, HOST2, "vidfast.vc", HOST3)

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

    fun movieUrlFor(index: Int, tmdbId: String?, subLang: String = "", imdbId: String? = null): String? {
        val id = digits(tmdbId)
        return when (servers.getOrNull(index)?.id) {
            "s1" -> id?.let { movieUrl(it, subLang) }
            "s2" -> id?.let { "https://$HOST2/movie/$it?autoPlay=true" }
            "s3" -> (imdbId ?: id)?.let { "https://$HOST3/embed/movie/$it${dsLang(subLang)}" }
            else -> null
        }
    }

    fun tvUrlFor(index: Int, tmdbId: String?, season: Int, episode: Int, subLang: String = "", imdbId: String? = null): String? {
        val id = digits(tmdbId)
        return when (servers.getOrNull(index)?.id) {
            "s1" -> id?.let { tvUrl(it, season, episode, subLang) }
            "s2" -> id?.let { "https://$HOST2/tv/$it/$season/$episode?autoPlay=true" }
            "s3" -> (imdbId ?: id)?.let { "https://$HOST3/embed/tv/$it/$season/$episode${dsLang(subLang)}" }
            else -> null
        }
    }

    private fun dsLang(lang: String): String = if (lang.isBlank()) "" else "?ds_lang=$lang"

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
        return when {
            host.startsWith("vidfast") -> "https://vidfast.vc/"
            host.endsWith(HOST3) -> "https://$HOST3/"
            else -> "https://$HOST/"
        }
    }
}
