package com.cinema.data

import android.content.Context
import com.github.se244.torrentstream.TorrentOptions
import com.github.se244.torrentstream.TorrentStream
import com.github.se244.torrentstream.listeners.TorrentListener
import com.github.se244.torrentstream.torrent.Torrent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * پخش torrent از طریق TorrentStream-Android (بر پایه libtorrent4j).
 * فایل در حال دانلود در حافظه داخلی (cacheDir/torrent_stream) ذخیره میشه
 * و از طریق local HTTP server روی ExoPlayer پخش میشه.
 */
object TorrentStreamer {

    enum class Phase { Idle, Metadata, Buffering, Ready, Error }

    data class State(
        val phase        : Phase  = Phase.Idle,
        val name         : String = "",
        val bufferPercent: Int    = 0,
        val peers        : Int    = 0,
        val speedKb      : Int    = 0,
        val url          : String? = null,
        val error        : String? = null
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    val isBusy: Boolean get() = _state.value.phase != Phase.Idle

    private var stream: TorrentStream? = null

    // ── Public API ────────────────────────────────────────────────────────────

    fun start(context: Context, magnet: String, title: String, season: Int? = null, episode: Int? = null) {
        stop()

        val saveDir = File(context.cacheDir, "torrent_stream").also { it.mkdirs() }

        val options = TorrentOptions.Builder()
            .saveLocation(saveDir)
            .removeFilesAfterStop(true)
            .build()

        val ts = TorrentStream.init(options)
        stream = ts

        _state.value = State(Phase.Metadata)

        ts.addListener(object : TorrentListener {

            override fun onStreamPrepared(torrent: Torrent) {
                // فایل آماده — شروع buffering
                val targetFile = when {
                    season != null && episode != null -> pickEpisodeFile(torrent, season, episode)
                    else -> torrent.videoFile
                }
                torrent.startStream(targetFile)
                _state.value = _state.value.copy(
                    phase = Phase.Buffering,
                    name  = targetFile?.name ?: torrent.name
                )
            }

            override fun onStreamStarted(torrent: Torrent) {
                _state.value = _state.value.copy(phase = Phase.Buffering)
            }

            override fun onStreamProgress(torrent: Torrent, status: com.github.se244.torrentstream.TorrentStatus) {
                val pct = status.bufferProgress.toInt().coerceIn(0, 100)
                _state.value = _state.value.copy(
                    phase         = if (pct >= 3) Phase.Buffering else Phase.Metadata,
                    bufferPercent = pct,
                    peers         = status.seeds,
                    speedKb       = (status.downloadSpeed / 1024).toInt()
                )
            }

            override fun onStreamReady(torrent: Torrent) {
                _state.value = _state.value.copy(
                    phase         = Phase.Ready,
                    url           = torrent.videoStream,  // local HTTP URL
                    bufferPercent = 100
                )
            }

            override fun onStreamStopped() {
                if (_state.value.phase != Phase.Error) {
                    _state.value = State()
                }
            }

            override fun onStreamError(torrent: Torrent?, e: Exception) {
                _state.value = State(
                    phase = Phase.Error,
                    error = e.message ?: "خطای ناشناخته در پخش تورنت"
                )
            }
        })

        ts.startStream(magnet)
    }

    fun stop() {
        stream?.stopStream()
        stream = null
        _state.value = State()
    }

    fun clearError() {
        if (_state.value.phase == Phase.Error) _state.value = State()
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * از بین فایل‌های torrent، اپیزود درست رو پیدا میکنه.
     * pattern: S01E04 یا 1x04 یا s01e04
     */
    private fun pickEpisodeFile(torrent: Torrent, season: Int, episode: Int): java.io.File? {
        val pattern = Regex(
            """[Ss]%02d[Ee]%02d|%dx%02d""".format(season, episode, season, episode),
            RegexOption.IGNORE_CASE
        )
        return torrent.fileNames
            ?.mapIndexed { i, name -> Pair(i, name) }
            ?.filter { (_, name) -> pattern.containsMatchIn(name) }
            ?.maxByOrNull { (i, _) -> torrent.getFileSizes()?.getOrNull(i) ?: 0L }
            ?.let { (_, name) -> torrent.saveLocation?.let { dir -> File(dir, name) } }
            ?: torrent.videoFile
    }
}
