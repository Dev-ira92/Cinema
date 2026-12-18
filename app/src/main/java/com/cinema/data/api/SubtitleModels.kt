package com.cinema.data.api

import com.google.gson.annotations.SerializedName

data class SubtitleLookupResult(
    val title: SubtitleTitle? = null,
    val subtitles: SubtitlePage? = null
) {
    val items: List<SubtitleItem> get() = subtitles?.items.orEmpty()
    companion object { fun empty() = SubtitleLookupResult() }
}

data class SubtitleTitle(
    val imdb: String? = null,
    @SerializedName("tmdb_id") val tmdbId: Int? = null,
    val name: String? = null,
    val year: Int? = null
)

data class SubtitlePage(
    val total: Int = 0,
    val limit: Int = 20,
    val offset: Int = 0,
    val items: List<SubtitleItem> = emptyList()
)

data class SubtitleItem(
    val id: Long,
    val language: String = "und",
    val format: String = "srt",
    @SerializedName("release_name") val releaseName: String = "",
    @SerializedName("hearing_impaired") val hearingImpaired: Boolean = false,
    @SerializedName("download_url") val downloadUrl: String = ""
)

data class SubtitleFile(
    val localUri: String,
    val localPath: String,
    val language: String,
    val format: String,
    val releaseName: String,
    val hearingImpaired: Boolean = false
)

sealed class VideoId {
    data class Imdb(val id: String, val season: Int? = null, val episode: Int? = null) : VideoId()
    data class Tmdb(val id: Int, val type: String, val season: Int? = null, val episode: Int? = null) : VideoId()
    data class ReleaseName(val name: String) : VideoId()
    data class Title(val query: String) : VideoId()
}
