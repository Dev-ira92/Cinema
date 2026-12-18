package com.cinema.data

import android.content.Context
import com.cinema.data.api.TorrentTrackerPolicy
import com.frostwire.jlibtorrent.SessionManager
import com.frostwire.jlibtorrent.TorrentHandle
import com.frostwire.jlibtorrent.TorrentInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Persistent, single-torrent full downloader. Data and magnet metadata survive process restarts. */
object TorrentDownloadManager {
    enum class Phase { Idle, Metadata, Downloading, Paused, Complete, Error }

    data class State(
        val id: String = "",
        val title: String = "",
        val phase: Phase = Phase.Idle,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
        val speedBytesPerSec: Long = 0L,
        val etaSeconds: Long? = null,
        val peers: Int = 0,
        val outputPath: String? = null,
        val error: String? = null
    ) {
        val percent: Int get() = if (totalBytes > 0L) ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
    }

    private const val PREFS = "cinema_torrent_download"
    private const val KEY_TASK = "task"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()
    private var job: Job? = null
    private var session: SessionManager? = null
    private var handle: TorrentHandle? = null
    @Volatile private var pauseRequested = false
    @Volatile private var cancelRequested = false

    @Synchronized
    fun start(context: Context, magnet: String, title: String) {
        val cleanMagnet = magnet.trim()
        require(cleanMagnet.startsWith("magnet:?", ignoreCase = true)) { "لینک Magnet معتبر نیست." }
        if (job?.isActive == true) return
        val app = context.applicationContext
        appContext = app
        val id = UUID.randomUUID().toString()
        val safeTitle = title.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifBlank { "Torrent" }
        val root = File(app.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES), "TorrentDownloads")
        val destination = File(root, id)
        destination.mkdirs()
        val enriched = TorrentTrackerPolicy.enrich(cleanMagnet)
        persist(app, JSONObject().apply {
            put("id", id); put("title", safeTitle); put("magnet", enriched)
            put("directory", destination.absolutePath); put("paused", false); put("complete", false)
        })
        _state.value = State(id = id, title = safeTitle, phase = Phase.Metadata, outputPath = destination.absolutePath)
        pauseRequested = false
        cancelRequested = false
        launchTask(app, enriched, safeTitle, destination, id, false)
    }

    /** Restore the last unfinished torrent on app launch; libtorrent rechecks existing pieces. */
    @Synchronized
    fun restore(context: Context) {
        if (job?.isActive == true || _state.value.phase != Phase.Idle) return
        val app = context.applicationContext
        appContext = app
        val saved = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TASK, null) ?: return
        val data = runCatching { JSONObject(saved) }.getOrNull() ?: return
        if (data.optBoolean("complete", false)) {
            _state.value = State(
                id = data.optString("id"), title = data.optString("title"), phase = Phase.Complete,
                totalBytes = data.optLong("totalBytes"), downloadedBytes = data.optLong("totalBytes"),
                outputPath = data.optString("directory")
            )
            return
        }
        val magnet = data.optString("magnet")
        val title = data.optString("title", "Torrent")
        val id = data.optString("id", UUID.randomUUID().toString())
        val directory = data.optString("directory").takeIf { it.isNotBlank() }?.let(::File)
            ?: File(app.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES), "TorrentDownloads/$id")
        if (magnet.startsWith("magnet:?", true)) {
            directory.mkdirs()
            _state.value = State(id = id, title = title, phase = Phase.Metadata, outputPath = directory.absolutePath)
            launchTask(app, magnet, title, directory, id, data.optBoolean("paused", false))
        }
    }

    @Synchronized
    fun pause() {
        if (_state.value.phase != Phase.Downloading) return
        pauseRequested = true
        runCatching { handle?.pause() }
        _state.value = _state.value.copy(phase = Phase.Paused, speedBytesPerSec = 0L)
        updatePersistedPaused(true)
    }

    @Synchronized
    fun resume() {
        if (_state.value.phase != Phase.Paused) return
        pauseRequested = false
        runCatching { handle?.resume() }
        _state.value = _state.value.copy(phase = Phase.Downloading)
        updatePersistedPaused(false)
    }

    @Synchronized
    fun cancel(deleteFiles: Boolean = true) {
        cancelRequested = true
        job?.cancel(); job = null
        runCatching { session?.stop() }
        session = null; handle = null
        val current = _state.value
        if (deleteFiles) current.outputPath?.let { runCatching { File(it).deleteRecursively() } }
        clearPersisted()
        _state.value = State()
    }

    private fun launchTask(
        app: Context, magnet: String, title: String, destination: File, id: String, restorePaused: Boolean
    ) {
        job?.cancel()
        job = scope.launch {
            try {
                val metadataDir = File(app.filesDir, "torrent_download_meta").also { it.mkdirs() }
                val sm = SessionManager().also { it.start() }
                session = sm
                val metadata = sm.fetchMagnet(magnet, 120, metadataDir)
                    ?: throw IllegalStateException("اطلاعات تورنت دریافت نشد؛ سید فعال پیدا نشد.")
                val info = TorrentInfo.bdecode(metadata)
                val files = info.files()
                var total = 0L
                for (i in 0 until files.numFiles()) total += files.fileSize(i).coerceAtLeast(0L)
                if (total <= 0L) throw IllegalStateException("محتوای تورنت خالی است.")
                sm.download(info, destination)
                var found: TorrentHandle? = null
                repeat(100) {
                    if (found == null) { found = sm.find(info); if (found == null) delay(100) }
                }
                val torrent = found ?: throw IllegalStateException("موتور تورنت نتوانست دانلود را آغاز کند.")
                handle = torrent
                if (restorePaused) {
                    torrent.pause()
                    pauseRequested = true
                    _state.value = _state.value.copy(phase = Phase.Paused, totalBytes = total)
                } else {
                    _state.value = _state.value.copy(phase = Phase.Downloading, totalBytes = total)
                }
                persist(app, JSONObject().apply {
                    put("id", id); put("title", title); put("magnet", magnet)
                    put("directory", destination.absolutePath); put("paused", restorePaused)
                    put("complete", false); put("totalBytes", total)
                })
                while (isActive && !cancelRequested) {
                    val status = torrent.status()
                    val fraction = status.progress().toDouble().coerceIn(0.0, 1.0)
                    val done = (total * fraction).toLong().coerceIn(0L, total)
                    val speed = status.downloadRate().toLong().coerceAtLeast(0L)
                    val remaining = (total - done).coerceAtLeast(0L)
                    val eta = if (speed > 0L) remaining / speed else null
                    val phase = if (pauseRequested) Phase.Paused else Phase.Downloading
                    _state.value = State(
                        id = id, title = title, phase = phase, downloadedBytes = done,
                        totalBytes = total, speedBytesPerSec = if (pauseRequested) 0L else speed,
                        etaSeconds = eta, peers = status.numPeers(), outputPath = destination.absolutePath
                    )
                    if (fraction >= 0.9999) break
                    delay(1000)
                }
                if (cancelRequested) throw CancellationException("cancelled")
                val completed = _state.value.copy(
                    phase = Phase.Complete, downloadedBytes = total, totalBytes = total,
                    speedBytesPerSec = 0L, etaSeconds = 0L, peers = 0
                )
                _state.value = completed
                persist(app, JSONObject().apply {
                    put("id", id); put("title", title); put("magnet", magnet)
                    put("directory", destination.absolutePath); put("paused", false)
                    put("complete", true); put("totalBytes", total)
                })
                runCatching { sm.stop() }; session = null; handle = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { session?.stop() }; session = null; handle = null
                _state.value = _state.value.copy(phase = Phase.Error, speedBytesPerSec = 0L,
                    error = e.message ?: "خطا در دانلود تورنت")
            }
        }
    }

    private fun persist(context: Context, data: JSONObject) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TASK, data.toString()).apply()
    }

    private fun updatePersistedPaused(paused: Boolean) {
        val context = appContext ?: return
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TASK, null) ?: return
        val data = runCatching { JSONObject(raw) }.getOrNull() ?: return
        data.put("paused", paused)
        persist(context, data)
    }

    @Volatile private var appContext: Context? = null

    private fun clearPersisted() {
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.remove(KEY_TASK)?.apply()
    }
}
