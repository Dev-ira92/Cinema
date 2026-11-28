package com.cinema.data.api

/**
 * Kotlin port of the `tmdb-embed-providers` list: a catalogue of third-party
 * embed players that accept a numeric TMDB id (movie) or TMDB id + season +
 * episode (TV) and return an iframe-able watch page. Pure URL builders — no
 * network calls, no scraping.
 */
enum class ProviderTier { CORE, EXTRAS }

enum class ContentBias { GLOBAL, ASIAN_FRIENDLY, ANIME }

data class EmbedProvider(
    val id: String,
    val label: String,
    val tier: ProviderTier,
    val bias: ContentBias,
    val notes: String? = null,
    val buildMovieUrl: (String) -> String?,
    val buildTvUrl: (String, Int, Int) -> String?
) {
    /** Host(s) this provider ever redirects to / serves from — used for the WebView allow-list. */
    val hosts: List<String> by lazy {
        listOfNotNull(
            buildMovieUrl("0")?.let { runCatching { android.net.Uri.parse(it).host }.getOrNull() }
        )
    }
}

object EmbedProviders {

    /** Verified-live, listed in recommended fallback order. */
    val CORE: List<EmbedProvider> = listOf(
        EmbedProvider(
            id = "vidfast", label = "VidFast",
            tier = ProviderTier.CORE, bias = ContentBias.GLOBAL,
            notes = "Refuses to play inside a sandboxed iframe — load direct.",
            buildMovieUrl = { id -> "https://vidfast.pro/movie/$id?autoPlay=true" },
            buildTvUrl = { id, s, e -> "https://vidfast.pro/tv/$id/$s/$e?autoPlay=true" }
        ),
        EmbedProvider(
            id = "vidlink", label = "VidLink",
            tier = ProviderTier.CORE, bias = ContentBias.GLOBAL,
            notes = "Same sandbox-detection behaviour as VidFast.",
            buildMovieUrl = { id -> "https://vidlink.pro/movie/$id" },
            buildTvUrl = { id, s, e -> "https://vidlink.pro/tv/$id/$s/$e" }
        ),
        EmbedProvider(
            id = "vidsrc-pm", label = "vidsrc.pm",
            tier = ProviderTier.CORE, bias = ContentBias.GLOBAL,
            notes = "vidsrc family mirror with multi-language subtitle tracks.",
            buildMovieUrl = { id -> "https://vidsrc.pm/embed/movie/$id" },
            buildTvUrl = { id, s, e -> "https://vidsrc.pm/embed/tv/$id/$s/$e" }
        ),
        EmbedProvider(
            id = "2embed-skin", label = "2embed.skin",
            tier = ProviderTier.CORE, bias = ContentBias.GLOBAL,
            buildMovieUrl = { id -> "https://www.2embed.skin/embed/$id" },
            buildTvUrl = { id, s, e -> "https://www.2embed.skin/embedtv/$id&s=$s&e=$e" }
        ),
        EmbedProvider(
            id = "vidsrc-to", label = "vidsrc.to",
            tier = ProviderTier.CORE, bias = ContentBias.GLOBAL,
            notes = "Cloudflare-gated server-side — must be loaded as a direct iframe.",
            buildMovieUrl = { id -> "https://vidsrc.to/embed/movie/$id" },
            buildTvUrl = { id, s, e -> "https://vidsrc.to/embed/tv/$id/$s/$e" }
        ),
        EmbedProvider(
            id = "vidsrc-cc", label = "vidsrc.cc",
            tier = ProviderTier.CORE, bias = ContentBias.GLOBAL,
            notes = "Cloudflare-gated server-side — must be loaded as a direct iframe.",
            buildMovieUrl = { id -> "https://vidsrc.cc/v2/embed/movie/$id" },
            buildTvUrl = { id, s, e -> "https://vidsrc.cc/v2/embed/tv/$id/$s/$e" }
        ),
        EmbedProvider(
            id = "2embed-cc", label = "2embed.cc",
            tier = ProviderTier.CORE, bias = ContentBias.GLOBAL,
            notes = "Cloudflare-gated server-side — must be loaded as a direct iframe.",
            buildMovieUrl = { id -> "https://www.2embed.cc/embed/$id" },
            buildTvUrl = { id, s, e -> "https://www.2embed.cc/embedtv/$id&s=$s&e=$e" }
        )
    )

    /** Rotate domains more often — asian-drama / multilingual leaning catalogues. */
    val EXTRAS: List<EmbedProvider> = listOf(
        EmbedProvider(
            id = "nontongo", label = "nontongo.win",
            tier = ProviderTier.EXTRAS, bias = ContentBias.ASIAN_FRIENDLY,
            notes = "Strongest K-drama / C-drama / J-drama coverage of the extras tier.",
            buildMovieUrl = { id -> "https://www.nontongo.win/embed/movie/$id" },
            buildTvUrl = { id, s, e -> "https://www.nontongo.win/embed/tv/$id/$s/$e" }
        ),
        EmbedProvider(
            id = "autoembed-co", label = "autoembed.co",
            tier = ProviderTier.EXTRAS, bias = ContentBias.ASIAN_FRIENDLY,
            notes = "Multi-language subs across drama + anime catalogues.",
            buildMovieUrl = { id -> "https://autoembed.co/movie/tmdb/$id" },
            buildTvUrl = { id, s, e -> "https://autoembed.co/tv/tmdb/$id-$s-$e" }
        ),
        EmbedProvider(
            id = "moviesapi-to", label = "moviesapi.to",
            tier = ProviderTier.EXTRAS, bias = ContentBias.ASIAN_FRIENDLY,
            notes = "Multi-language subs common on dramas + anime.",
            buildMovieUrl = { id -> "https://moviesapi.to/movie/$id" },
            buildTvUrl = { id, s, e -> "https://moviesapi.to/tv/$id-$s-$e" }
        ),
        EmbedProvider(
            id = "smashystream", label = "SmashyStream",
            tier = ProviderTier.EXTRAS, bias = ContentBias.ASIAN_FRIENDLY,
            notes = "Aggregator across multiple servers; frequently surfaces Asian-drama uploads.",
            buildMovieUrl = { id -> "https://player.smashystream.com/playere.php?tmdb=$id" },
            buildTvUrl = { id, s, e -> "https://player.smashystream.com/playere.php?tmdb=$id&season=$s&episode=$e" }
        ),
        EmbedProvider(
            id = "frembed", label = "frembed",
            tier = ProviderTier.EXTRAS, bias = ContentBias.GLOBAL,
            notes = "French-origin aggregator. Multilingual subtitle coverage including French, Arabic, Spanish.",
            buildMovieUrl = { id -> "https://frembed.icu/api/film.php?id=$id" },
            buildTvUrl = { id, s, e -> "https://frembed.icu/api/serie.php?id=$id&sa=$s&epi=$e" }
        )
    )

    val ALL: List<EmbedProvider> = CORE + EXTRAS

    fun byId(id: String): EmbedProvider? = ALL.find { it.id == id }

    /** Every host any provider in this list ever points to — for an allow-list, not a whitelist of trust. */
    val allHosts: Set<String> by lazy { ALL.flatMap { it.hosts }.toSet() }
}
