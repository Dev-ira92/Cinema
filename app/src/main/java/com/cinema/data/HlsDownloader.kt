package com.cinema.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class StreamVariant(
    val label    : String,
    val url      : String,
    val estBytes : Long = 0L,
)

data class SubInfo(
    val name : String,
    val url  : String,
)

data class StreamInfo(
    val durationSec : Long              = 0L,
    val directBytes : Long              = 0L,
    val isHls       : Boolean           = false,
    val variants    : List<StreamVariant> = emptyList(),
    val subtitles   : List<SubInfo>     = emptyList(),
)

object HlsDownloader {

    private val _state = MutableStateFlow<DownloadProgress?>(null)
    val state: StateFlow<DownloadProgress?> = _state

    suspend fun inspect(streamUrl: String, subtitleUrls: List<String> = emptyList()): StreamInfo? {
        val isHls = streamUrl.contains(".m3u8", ignoreCase = true)
        return StreamInfo(isHls = isHls)
    }

    fun start(ctx: Context, variant: StreamVariant, title: String) {
        _state.value = DownloadProgress(
            error = "HLS download is not available in this build.",
            title = title,
        )
    }

    fun cancel() { _state.value = null }
    fun clear()  { _state.value = null }
}
