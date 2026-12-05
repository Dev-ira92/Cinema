package com.cinema.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * TEMPORARY stub: same API as the real torrent engine, but without the jlibtorrent dependency.
 * Used to get a clean build; the real engine is swapped back in once the dependency resolves.
 */
object TorrentStreamer {

    enum class Phase { Idle, Metadata, Buffering, Ready, Error }

    data class State(
        val phase: Phase = Phase.Idle,
        val name: String = "",
        val bufferPercent: Int = 0,
        val peers: Int = 0,
        val speedKb: Int = 0,
        val url: String? = null,
        val error: String? = null
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    val isBusy: Boolean get() = _state.value.phase != Phase.Idle

    @Suppress("UNUSED_PARAMETER")
    fun start(context: Context, magnet: String, title: String, season: Int? = null, episode: Int? = null) {
        _state.value = State(Phase.Error, error = "پخش تورنت داخل برنامه هنوز فعال نشده است. از دکمه‌ی دانلود با برنامه‌ی تورنت استفاده کنید.")
    }

    fun stop() { _state.value = State() }

    fun clearError() { if (_state.value.phase == Phase.Error) _state.value = State() }
}
