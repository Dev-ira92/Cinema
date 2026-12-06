package com.cinema.data.api

import android.net.Uri

data class EmbedServer(
    val id      : String,
    val label   : String,   // "Server 1" etc — نمایشی
    val host    : String,
) {
    fun movieUrl(tmdbId: String, sub: SubtitleParams): String? {
        val id = tmdbId.filter { it.isDigit() }.ifBlank { return null }
        val base = when (this.id) {
            "s1" -> "https://player.cinezo.live/embed/movie/$id"
            "s2" -> "https://vidsrc.to/embed/movie/$id"
            "s3" -> "https://2embed.cc/embed/movie/$id"
            "s4" -> "https://embed.su/embed/movie/$id"
            else -> return null
        }
        return base + sub.toQuery(this.id)
    }

    fun tvUrl(tmdbId: String, season: Int, episode: Int, sub: SubtitleParams): String? {
        val id = tmdbId.filter { it.isDigit() }.ifBlank { return null }
        val base = when (this.id) {
            "s1" -> "https://player.cinezo.live/embed/tv/$id/$season/$episode"
            "s2" -> "https://vidsrc.to/embed/tv/$id/$season/$episode"
            "s3" -> "https://2embed.cc/embed/tv/$id/$season/$episode"
            "s4" -> "https://embed.su/embed/tv/$id/$season/$episode"
            else -> return null
        }
        return base + sub.toQuery(this.id)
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

/** Subtitle appearance params — cinezo supports all, others ignore unknown params gracefully. */
data class SubtitleParams(
    val lang      : String = "fa",      // fa | en | ar | tr | "" (off)
    val fontSize  : Int    = 20,        // 14–32
    val color     : String = "ffffff",  // hex without #
    val opacity   : Float  = 0.85f,     // 0–1
    val font      : String = "Vazirmatn", // Vazirmatn | Roboto | Arial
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
        EmbedServer("s3", "Server 3", "2embed.cc"),
        EmbedServer("s4", "Server 4", "embed.su"),
    )

    val DEFAULT get() = ALL[0]

    fun isAllowedUrl(url: String): Boolean {
        val host = Uri.parse(url).host ?: return false
        return ALL.any { it.host == host } || host == "proxy.yenime.net"
    }

    fun isMainHost(host: String): Boolean = ALL.any { it.host == host }
}

object Server2 {
    val HOST get() = EmbedServers.DEFAULT.host
    fun isAllowedUrl(url: String) = EmbedServers.isAllowedUrl(url)
}
