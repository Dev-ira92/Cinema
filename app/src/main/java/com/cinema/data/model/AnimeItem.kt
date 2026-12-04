package com.cinema.data.model

data class AnimeItem(
    val anilistId : Int,
    val title     : String,
    val posterUrl : String? = null,
    val rating    : String  = "",
    val episodes  : Int     = 0,
    val year      : String  = ""
) {
    val key: String get() = "anime:$anilistId"

    val subtitleLine: String
        get() = listOf(
            year.ifBlank { null },
            if (episodes > 0) "$episodes eps" else null,
            if (rating.isNotBlank()) "★ $rating" else null
        ).filterNotNull().joinToString("  ·  ")
}

/** Extra AniList info shown on the anime page. [available] = episodes that can be watched right now. */
data class AnimeDetails(
    val description : String,
    val genres      : List<String>,
    val status      : String,        // FINISHED | RELEASING | NOT_YET_RELEASED | CANCELLED | HIATUS
    val format      : String,
    val studio      : String,
    val durationMin : Int,
    val totalEpisodes: Int,
    val available   : Int,
    val nextEpisode : Int,           // 0 when unknown
    val daysToNext  : Int,           // -1 when unknown
    val season      : String,
    val recommendations: List<AnimeItem>
)
