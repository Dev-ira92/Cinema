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
