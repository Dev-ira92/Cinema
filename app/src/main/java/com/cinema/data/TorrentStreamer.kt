package com.cinema.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object TorrentStreamer {

    enum class Phase {
        Idle, Metadata, Buffering, Ready, Stopped, Error
    }

    data class State(
        val phase         : Phase   = Phase.Idle,
        val bufferPercent : Int     = 0,
        val speedKb       : Long    = 0L,
        val peers         : Int     = 0,
        val name          : String  = "",
        val url           : String? = null,
        val error         : String? = null,
    ) {
        val start: Boolean get() = phase == Phase.Ready
        fun clearError() = copy(phase = Phase.Idle, error = null)
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    fun init(context: Context) { /* stub — replace with real library */ }

    fun start(
        ctx     : Context,
        magnet  : String,
        title   : String,
        season  : Int? = null,
        episode : Int? = null,
    ) {
        _state.value = State(
            phase = Phase.Error,
            error = "Torrent streaming is not available in this build."
        )
    }

    fun stop() {
        _state.value = State(phase = Phase.Stopped)
    }

    fun reset() {
        _state.value = State()
    }

    fun clearError() {
        _state.value = State()
    }
}
