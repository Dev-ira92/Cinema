package com.cinema.data.api

import android.net.Uri
import android.content.Context
import com.cinema.data.AppPrefs
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** An embeddable streaming provider shown in the source picker. */
data class EmbedServer(val id: String, val label: String, val host: String)

object Server2 {
    const val HOST = "player.cinezo.live"
    const val HOST2 = "vidfast.pro"
    const val HOST3 = "vaplayer.ru"
    const val VIDLINK_HOST = "vidlink.pro"
    const val VIDSRC_HOST = "vidsrc.sh"

    /** VidLink is first; VidSrc is second; existing providers retain their stable IDs. */
    val servers = listOf(
        EmbedServer("vidlink", "VidLink", VIDLINK_HOST),
        EmbedServer("vidsrc", "VidSrc", VIDSRC_HOST),
        EmbedServer("s2", "Vidfast", HOST2),
        EmbedServer("s1", "Cinezo", HOST),
        EmbedServer("s3", "VAPLayer", HOST3)
    )

    /** Cinezo remains the only legacy provider whose media URL is supported by the extractor. */
    val extractableIndex: Int get() = servers.indexOfFirst { it.id == "s1" }.coerceAtLeast(0)

    private val ALLOWED_HOSTS = setOf(HOST, HOST2, "vidfast.vc", HOST3, VIDLINK_HOST, "www.vidlink.pro", VIDSRC_HOST, "www.$VIDSRC_HOST", "cine.su", "www.cine.su")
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
            "vidsrc" -> vidSrcMovieUrl(id, imdbId, subLang)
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
            "vidsrc" -> vidSrcTvUrl(id, imdbId, season, episode, subLang)
            "s1" -> id?.let { tvUrl(it, season, episode, subLang) }
            "s2" -> id?.let { "https://$HOST2/tv/$it/$season/$episode?autoPlay=true" }
            "s3" -> (imdbId ?: id)?.let { "https://$HOST3/embed/tv/$it/$season/$episode${dsLang(subLang)}" }
            else -> null
        }
    }

    private fun vidSrcId(tmdbId: String?, imdbId: String?): String? =
        digits(tmdbId) ?: imdbId?.takeIf { it.matches(Regex("tt\\d{7,10}")) }

    private fun vidSrcQuery(subLang: String): String =
        subLang.takeIf { it.isNotBlank() }?.let { "?ds_lang=${enc(it)}" }.orEmpty()

    private fun vidSrcMovieUrl(tmdbId: String?, imdbId: String?, subLang: String): String? =
        vidSrcId(tmdbId, imdbId)?.let { "https://$VIDSRC_HOST/embed/movie/$it${vidSrcQuery(subLang)}" }

    private fun vidSrcTvUrl(tmdbId: String?, imdbId: String?, season: Int, episode: Int, subLang: String): String? {
        if (season < 0 || episode < 1) return null
        return vidSrcId(tmdbId, imdbId)?.let { "https://$VIDSRC_HOST/embed/tv/$it/$season/$episode${vidSrcQuery(subLang)}" }
    }

    /** VidLink anime URLs require a MyAnimeList ID (not a TMDB or IMDb ID). */
    fun animeUrl(malId: String?, episode: Int, subOrDub: String = "sub", fallback: Boolean = true): String? {
        val id = digits(malId) ?: return null
        if (episode < 1) return null
        val mode = subOrDub.lowercase().takeIf { it == "sub" || it == "dub" } ?: return null
        return "https://$VIDLINK_HOST/anime/$id/$episode/$mode" + if (fallback) "?fallback=true" else ""
    }

    private fun dsLang(lang: String): String = if (lang.isBlank()) "" else "?ds_lang=$lang"

    fun isAllowedUrl(url: String, context: Context? = null): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        val configuredHosts = context?.let { ctx ->
            listOf(AppPrefs.cineProBaseUrl(ctx), AppPrefs.vidSrcScraperBaseUrl(ctx))
                .mapNotNull { value -> runCatching { Uri.parse(value).host?.lowercase() }.getOrNull() }
        }.orEmpty()
        val trustedStreamHost = context?.let { AppPrefs.isBackendStreamHost(it, host) } == true
        return uri.scheme in setOf("https", "http") && (host in ALLOWED_HOSTS || host in configuredHosts || trustedStreamHost)
    }

    fun isConfiguredBackendUrl(url: String, context: Context): Boolean {
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        val configured = listOf(AppPrefs.cineProBaseUrl(context), AppPrefs.vidSrcScraperBaseUrl(context))
            .mapNotNull { value -> runCatching { Uri.parse(value).host?.lowercase() }.getOrNull() }
        return host in configured || AppPrefs.isBackendStreamHost(context, host)
    }

    /** VidLink and VidSrc are full-page embed players; render them in the in-app WebView. */
    fun isInteractive(url: String): Boolean =
        runCatching { Uri.parse(url).host?.lowercase() in setOf(VIDLINK_HOST, "www.$VIDLINK_HOST", VIDSRC_HOST, "www.$VIDSRC_HOST") }.getOrDefault(false)

    fun isVidSrc(url: String): Boolean =
        runCatching { Uri.parse(url).host?.lowercase() in setOf(VIDSRC_HOST, "www.$VIDSRC_HOST") }.getOrDefault(false)

    /** True only for CineSu's direct HLS manifest URLs, not arbitrary web pages. */
    fun isDirectCineSuStream(url: String): Boolean = runCatching {
        val uri = Uri.parse(url)
        uri.scheme == "https" && uri.host?.lowercase() in setOf("cine.su", "www.cine.su") &&
            uri.path.orEmpty().endsWith(".m3u8", ignoreCase = true)
    }.getOrDefault(false)

    fun refererFor(pageUrl: String): String {
        val host = Uri.parse(pageUrl).host.orEmpty()
        return when {
            host == VIDLINK_HOST || host == "www.$VIDLINK_HOST" -> "https://$VIDLINK_HOST/"
            host == VIDSRC_HOST || host == "www.$VIDSRC_HOST" -> "https://$VIDSRC_HOST/"
            host.startsWith("vidfast") -> "https://vidfast.vc/"
            host.endsWith(HOST3) -> "https://$HOST3/"
            host == "cine.su" || host == "www.cine.su" -> "https://cine.su/"
            else -> "https://$HOST/"
        }
    }
}
