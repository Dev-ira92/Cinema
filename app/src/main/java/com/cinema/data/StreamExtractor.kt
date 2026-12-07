package com.cinema.data

import android.content.Context

data class ExtractResult(
    val streamUrl    : String,
    val subtitleUrls : List<String> = emptyList(),
)

object StreamExtractor {
    suspend fun extract(ctx: Context, embedUrl: String): ExtractResult? = null
}
