package com.cinema.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object TorrentStreamer {

    enum class Phase { IDLE, PREPARING, BUFFERING, READY, STOPPED, ERROR }

    data class State(
        val phase         : Phase  = Phase.IDLE,
        val bufferPercent : Int    = 0,
        val speedKb       : Long   = 0L,
        val peers         : Int    = 0,
        val name          : String = "",
        val url           : String = "",
        val error         : String = "",
    ) {
        val start : Boolean get() = phase == Phase.READY
        fun clearError() = copy(error = "")
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    fun init(context: Context) { /* stub */ }

    fun stream(magnetOrUrl: String) {
        _state.value = State(
            phase = Phase.ERROR,
            error = "Torrent streaming not available in this build."
        )
    }

    fun stop() { _state.value = State(phase = Phase.STOPPED) }
    fun reset() { _state.value = State() }
}
