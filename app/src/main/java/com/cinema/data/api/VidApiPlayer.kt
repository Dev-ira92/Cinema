package com.cinema.data.api

import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** An embeddable streaming provider shown in the source picker. */
data class EmbedServer(val id: String, val label: String, val host: String)

object Server2 {
    const val HOST = "player.cinezo.live"
    const val HOST2 = "vidfast.pro"
    const val HOST3 = "vaplayer.ru"
    const val VIDLINK_HOST = "vidlink.pro"

    /** VidLink is the first source; the legacy sources keep stable IDs. */
    val servers = listOf(
        EmbedServer("vidlink", "VidLink", VIDLINK_HOST),
        EmbedServer("s2", "Vidfast", HOST2),
        EmbedServer("s1", "Cinezo", HOST),
        EmbedServer("s3", "VAPLayer", HOST3)
    )

    /** Cinezo remains the only legacy provider whose media URL is supported by the extractor. */
    val extractableIndex: Int get() = servers.indexOfFirst { it.id == "s1" }.coerceAtLeast(0)

    private val ALLOWED_HOSTS = setOf(HOST, HOST2, "vidfast.vc", HOST3, VIDLINK_HOST, "www.vidlink.pro")
    private fun digits(id: String?): String? = id?.filter { it.isDigit() }?.ifBlank { null }
    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
    private fun vidLinkOptions(title: String? = null, poster: String? = null, tv: Boolean = false): String {
        val q = linkedMapOf(
            "primaryColor" to "FFD700",
            "secondaryColor" to "1A1A1D",
            "iconColor" to "FFFFFF",
            "icons" to "default",
            "title" to "true",
            "poster" to "true",
            "autoplay" to "false"
        )
        if (tv) q["nextbutton"] = "true"
        if (!title.isNullOrBlank()) q["title"] = enc(title)
        if (!poster.isNullOrBlank()) q["poster"] = enc(poster)
        return q.entries.joinToString("&") { "${it.key}=${it.value}" }
    }

    fun movieUrl(tmdbId: String?, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        return "https://$HOST/embed/movie/$id" + if (subLang.isBlank()) "" else "?lang=$subLang"
    }

    fun tvUrl(tmdbId: String?, season: Int, episode: Int, subLang: String = ""): String? {
        val id = digits(tmdbId) ?: return null
        if (season < 0 || episode < 1) return null
        return "https://$HOST/embed/tv/$id/$season/$episode" + if (subLang.isBlank()) "" else "?lang=$subLang"
    }

    fun movieUrlFor(index: Int, tmdbId: String?, subLang: String = "", imdbId: String? = null): String? {
        val id = digits(tmdbId)
        return when (servers.getOrNull(index)?.id) {
            "vidlink" -> id?.let { "https://$VIDLINK_HOST/movie/$it?${vidLinkOptions()}" }
            "s1" -> id?.let { movieUrl(it, subLang) }
            "s2" -> id?.let { "https://$HOST2/movie/$it?autoPlay=true" }
            "s3" -> (imdbId ?: id)?.let { "https://$HOST3/embed/movie/$it${dsLang(subLang)}" }
            else -> null
        }
    }

    fun tvUrlFor(index: Int, tmdbId: String?, season: Int, episode: Int, subLang: String = "", imdbId: String? = null): String? {
        val id = digits(tmdbId)
        if (season < 0 || episode < 1) return null
        return when (servers.getOrNull(index)?.id) {
            "vidlink" -> id?.let { "https://$VIDLINK_HOST/tv/$it/$season/$episode?${vidLinkOptions(tv = true)}" }
            "s1" -> id?.let { tvUrl(it, season, episode, subLang) }
            "s2" -> id?.let { "https://$HOST2/tv/$it/$season/$episode?autoPlay=true" }
            "s3" -> (imdbId ?: id)?.let { "https://$HOST3/embed/tv/$it/$season/$episode${dsLang(subLang)}" }
            else -> null
        }
    }

    /** VidLink anime URLs require a MyAnimeList ID (not a TMDB or IMDb ID). */
    fun animeUrl(malId: String?, episode: Int, subOrDub: String = "sub", fallback: Boolean = true): String? {
        val id = digits(malId) ?: return null
        if (episode < 1) return null
        val mode = subOrDub.lowercase().takeIf { it == "sub" || it == "dub" } ?: return null
        return "https://$VIDLINK_HOST/anime/$id/$episode/$mode" + if (fallback) "?fallback=true" else ""
    }

    private fun dsLang(lang: String): String = if (lang.isBlank()) "" else "?ds_lang=$lang"

    fun isAllowedUrl(url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        return uri.scheme in setOf("https", "http") && uri.host?.lowercase() in ALLOWED_HOSTS
    }

    /** VidLink is an interactive embed and must be rendered in the in-app WebView. */
    fun isInteractive(url: String): Boolean =
        runCatching { Uri.parse(url).host?.lowercase() in setOf(VIDLINK_HOST, "www.$VIDLINK_HOST") }.getOrDefault(false)

    fun refererFor(pageUrl: String): String {
        val host = Uri.parse(pageUrl).host.orEmpty()
        return when {
            host == VIDLINK_HOST || host == "www.$VIDLINK_HOST" -> "https://$VIDLINK_HOST/"
            host.startsWith("vidfast") -> "https://vidfast.vc/"
            host.endsWith(HOST3) -> "https://$HOST3/"
            else -> "https://$HOST/"
        }
    }
}
