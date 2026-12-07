package com.cinema.data.api

import android.net.Uri

data class EmbedServer(
    val id    : String,
    val label : String,
    val host  : String,
) {
    fun movieUrl(tmdbId: String, sub: SubtitleParams): String? {
        val id = tmdbId.filter { it.isDigit() }.ifBlank { return null }
        return when (this.id) {
            "s1" -> "https://player.cinezo.live/embed/movie/$id" + sub.toQuery("s1")
            "s2" -> "https://vidsrc.to/embed/movie/$id"
            "s3" -> "https://vidsrc.cc/embed/movie/$id"
            "s4" -> "https://vidsrc.me/embed/movie/$id"
            "s5" -> "https://embed.su/embed/movie/$id"
            "s6" -> "https://2embed.cc/embed/movie/$id"
            "s7" -> "https://vidsrc.win/movie/$id"
            "s8" -> "https://vidlink.pro/movie/$id"
            "s9" -> "https://multiembed.mov/movie/$id"
            else -> null
        }
    }

    fun tvUrl(tmdbId: String, season: Int, episode: Int, sub: SubtitleParams): String? {
        val id = tmdbId.filter { it.isDigit() }.ifBlank { return null }
        return when (this.id) {
            "s1" -> "https://player.cinezo.live/embed/tv/$id/$season/$episode" + sub.toQuery("s1")
            "s2" -> "https://vidsrc.to/embed/tv/$id/$season/$episode"
            "s3" -> "https://vidsrc.cc/embed/tv/$id/$season/$episode"
            "s4" -> "https://vidsrc.me/embed/tv/$id/$season/$episode"
            "s5" -> "https://embed.su/embed/tv/$id/$season/$episode"
            "s6" -> "https://2embed.cc/embed/tv/$id/$season/$episode"
            "s7" -> "https://vidsrc.win/tv/$id/$season/$episode"
            "s8" -> "https://vidlink.pro/tv/$id/$season/$episode"
            "s9" -> "https://multiembed.mov/tv/$id/$season/$episode"
            else -> null
        }
    }

    fun animeUrl(anilistId: String, episode: Int, dub: Boolean): String? {
        val id = anilistId.filter { it.isDigit() }.ifBlank { return null }
        return when (this.id) {
            "s1" -> "https://player.cinezo.live/embed/anime/$id/$episode" +
                (if (dub) "?dub=true" else "?dub=false")
            "s2" -> "https://vidsrc.to/embed/anime/$id/$episode"
            else -> null
        }
    }

    fun watchUrl(
        tmdbId  : String?,
        isTv    : Boolean,
        season  : Int = 1,
        episode : Int = 1,
        sub     : SubtitleParams = SubtitleParams(),
    ): String? {
        val id = tmdbId ?: return null
        return if (isTv) tvUrl(id, season, episode, sub) else movieUrl(id, sub)
    }
}

data class SubtitleParams(
    val lang     : String = "fa",
    val fontSize : Int    = 20,
    val color    : String = "ffffff",
    val opacity  : Float  = 0.85f,
    val font     : String = "Vazirmatn",
) {
    fun toQuery(serverId: String): String {
        if (serverId != "s1") return if (lang.isNotBlank()) "?lang=$lang" else ""
        val params = buildString {
            if (lang.isNotBlank()) append("&lang=$lang")
            append("&fontsize=$fontSize")
            append("&fontcolor=$color")
            append("&opacity=$opacity")
            append("&font=$font")
            append("&poster=true&pip=true&setting=true&servericon=true")
        }
        return "?" + params.trimStart('&')
    }
}

object EmbedServers {

    val ALL = listOf(
        EmbedServer("s1", "Server 1", "player.cinezo.live"),
        EmbedServer("s2", "Server 2", "vidsrc.to"),
        EmbedServer("s3", "Server 3", "vidsrc.cc"),
        EmbedServer("s4", "Server 4", "vidsrc.me"),
        EmbedServer("s5", "Server 5", "embed.su"),
        EmbedServer("s6", "Server 6", "2embed.cc"),
        EmbedServer("s7", "Server 7", "vidsrc.win"),
        EmbedServer("s8", "Server 8", "vidlink.pro"),
        EmbedServer("s9", "Server 9", "multiembed.mov"),
    )

    val DEFAULT get() = ALL[0]

    private val EMBED_HOSTS = ALL.map { it.host }.toSet() + setOf("proxy.yenime.net")

    fun isAllowedUrl(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host in EMBED_HOSTS || host.endsWith(".cloudflare.com")
    }

    fun isMainHost(host: String): Boolean = ALL.any { it.host == host }

    /** True if the URL loads an interactive embed page (not a raw stream). */
    fun isInteractive(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return host in EMBED_HOSTS
    }
}

object Server2 {
    val HOST  get() = EmbedServers.DEFAULT.host
    val HOST2 get() = EmbedServers.ALL.getOrNull(1)?.host ?: HOST

    fun isAllowedUrl(url: String)    = EmbedServers.isAllowedUrl(url)
    fun isInteractive(url: String)   = EmbedServers.isInteractive(url)
}
