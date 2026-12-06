package com.cinema.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Stub — replace with a real torrent-stream library when needed.
 * Currently exposes the same API surface the rest of the app expects.
 */
object TorrentStreamer {

    sealed class State {
        object Idle                                  : State()
        data class Preparing(val progress: Int)      : State()
        data class Buffering(val progress: Int,
                             val speed   : Long,
                             val seeds   : Int)      : State()
        data class Ready(val streamUrl: String,
                         val file     : File?)       : State()
        data class Error(val message: String)        : State()
        object Stopped                               : State()
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    fun init(context: Context) {
        // no-op until a real library is wired in
    }

    fun stream(magnetOrUrl: String, cacheDir: File) {
        _state.value = State.Error("Torrent streaming not available in this build.")
    }

    fun stop() {
        _state.value = State.Stopped
    }

    fun reset() {
        _state.value = State.Idle
    }
}
