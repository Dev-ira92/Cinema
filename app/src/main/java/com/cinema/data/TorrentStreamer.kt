package com.cinema.data

import android.content.Context
import com.frostwire.jlibtorrent.Priority
import com.cinema.data.api.TorrentTrackerPolicy
import com.frostwire.jlibtorrent.SessionManager
import com.frostwire.jlibtorrent.TorrentFlags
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
import java.io.BufferedOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Plays a torrent while it downloads (like Stremio / Popcorn Time):
 *  1. fetch the torrent info from the magnet link,
 *  2. pick the video file (largest, or the requested episode of a pack),
 *  3. download it sequentially,
 *  4. serve it through a tiny local HTTP server (with Range support) that waits for the needed pieces,
 *     so ExoPlayer can play and seek it.
 * Only one torrent at a time. Nothing is kept: the cache is deleted by [stop].
 *
 * Note: the player can only decode audio/video formats the phone supports (DTS audio, for example, is not).
 */
object TorrentStreamer {

    enum class Phase { Idle, Metadata, Buffering, Ready, Error }

    data class TorrentSubtitle(
        val localUri: String,
        val label: String,
        val language: String?
    )

    data class State(
        val phase: Phase = Phase.Idle,
        val name: String = "",
        val bufferPercent: Int = 0,
        val peers: Int = 0,
        val speedKb: Int = 0,
        val url: String? = null,
        val error: String? = null,
        val subtitles: List<TorrentSubtitle> = emptyList()
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var session: SessionManager? = null
    private var server: StreamServer? = null
    private var saveDir: File? = null
    @Volatile private var cachedSubtitleTitle: String = ""
    @Volatile private var cachedSubtitleSeason: Int? = null
    @Volatile private var cachedSubtitleEpisode: Int? = null
    @Volatile private var cachedSubtitles: List<TorrentSubtitle> = emptyList()

    private fun titleKey(value: String): String = value.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    /** Torrent subtitles remain available to the other video servers after leaving torrent playback. */
    fun subtitlesFor(title: String, season: Int? = null, episode: Int? = null): List<TorrentSubtitle> {
        if (cachedSubtitleTitle != titleKey(title)) return emptyList()
        // A direct torrent playback URL has no season/episode path; in that case
        // title matching is the strongest identity available. Server URLs with an
        // explicit episode must match the cached episode exactly.
        if (season != null && episode != null &&
            (cachedSubtitleSeason != season || cachedSubtitleEpisode != episode)) return emptyList()
        return cachedSubtitles
    }

    val isBusy: Boolean get() = _state.value.phase != Phase.Idle

    private val VIDEO_EXT = listOf(".mp4", ".mkv", ".webm", ".m4v", ".mov", ".avi", ".ts")

    fun start(context: Context, magnet: String, title: String, season: Int? = null, episode: Int? = null) {
        stop()
        val app = context.applicationContext
        _state.value = State(Phase.Metadata, title)

        job = scope.launch {
            try {
                val dir = File(app.cacheDir, "torrent_stream").also { it.deleteRecursively(); it.mkdirs() }
                saveDir = dir
                val meta = File(app.cacheDir, "torrent_meta").also { it.mkdirs() }

                val sm = SessionManager().also { it.start() }
                session = sm

                val enrichedMagnet = TorrentTrackerPolicy.enrich(magnet)
                val data = sm.fetchMagnet(enrichedMagnet, 60, meta)
                    ?: throw IllegalStateException("no-metadata")
                val ti = TorrentInfo.bdecode(data)
                val fs = ti.files()

                // ── pick the file ────────────────────────────────────────────
                var best = -1
                var bestSize = -1L
                var episodeHit = -1
                val epRegex = if (season != null && episode != null)
                    Regex("(?i)(s0*$season[ ._-]?e0*$episode(?!\\d))|(\\b0*${season}x0*$episode(?!\\d))") else null
                for (i in 0 until fs.numFiles()) {
                    val path = fs.filePath(i).lowercase()
                    if (VIDEO_EXT.none { path.endsWith(it) }) continue
                    val size = fs.fileSize(i)
                    if (epRegex != null && epRegex.containsMatchIn(path)) episodeHit = i
                    if (size > bestSize) { best = i; bestSize = size }
                }
                val idx = if (episodeHit >= 0) episodeHit else best
                if (idx < 0) throw IllegalStateException("no-video")

                // Pick subtitle files belonging to the selected movie/episode. Keep the
                // list bounded: torrent packs can contain subtitles for every episode.
                val videoPath = fs.filePath(idx).substringAfterLast('/').substringBeforeLast('.')
                val subtitleExt = listOf(".srt", ".ass", ".ssa", ".vtt")
                val subtitleIndices = mutableListOf<Int>()
                for (i in 0 until fs.numFiles()) {
                    if (i == idx) continue
                    val path = fs.filePath(i)
                    val lower = path.lowercase()
                    if (subtitleExt.none { lower.endsWith(it) }) continue
                    if (fs.fileSize(i) !in 1..(8L * 1024 * 1024)) continue
                    val base = path.substringAfterLast('/').substringBeforeLast('.')
                    val sameEpisode = base.equals(videoPath, ignoreCase = true) ||
                        base.startsWith(videoPath + ".", ignoreCase = true) ||
                        base.startsWith(videoPath + "_", ignoreCase = true) ||
                        base.startsWith(videoPath + "-", ignoreCase = true)
                    val episodeMatches = epRegex?.containsMatchIn(path) ?: false
                    if (epRegex == null || sameEpisode || episodeMatches) subtitleIndices += i
                }

                // ── start downloading the video and matching subtitle files ────
                sm.download(ti, dir)
                var handle: TorrentHandle? = null
                repeat(50) { if (handle == null) { handle = sm.find(ti); if (handle == null) delay(100) } }
                val h = handle ?: throw IllegalStateException("no-handle")
                for (i in 0 until fs.numFiles()) {
                    h.filePriority(i, if (i == idx || i in subtitleIndices) Priority.NORMAL else Priority.IGNORE)
                }
                h.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)

                val pieceLen = ti.pieceLength()
                // Ask libtorrent for subtitle pieces immediately; their files are tiny,
                // and waiting for them here guarantees they are ready when playback opens.
                for (subIndex in subtitleIndices) {
                    val subStart = (fs.fileOffset(subIndex) / pieceLen).toInt()
                    val subEnd = ((fs.fileOffset(subIndex) + fs.fileSize(subIndex) - 1) / pieceLen).toInt()
                    for (piece in subStart..subEnd) h.setPieceDeadline(piece, 100)
                }
                val fileOffset = fs.fileOffset(idx)
                val fileSize = fs.fileSize(idx)
                val file = File(dir, fs.filePath(idx))
                val firstPiece = (fileOffset / pieceLen).toInt()
                val lastPiece = ((fileOffset + fileSize - 1) / pieceLen).toInt()
                val needed = (((10L * 1024 * 1024) / pieceLen) + 1).toInt().coerceAtMost(lastPiece - firstPiece + 1)

                // Start of the file first, then the end (MP4 index) a little later.
                for (i in 0 until needed) h.setPieceDeadline(firstPiece + i, (i + 1) * 400)
                h.setPieceDeadline(lastPiece, 8_000)

                val srv = StreamServer(file, fileSize, fileOffset, pieceLen, lastPiece, h, mimeOf(file.name))
                srv.start()
                server = srv

                // ── wait for the first ~10 MB ────────────────────────────────
                val name = fs.filePath(idx).substringAfterLast('/')
                var waited = 0
                while (isActive) {
                    val have = (0 until needed).count { h.havePiece(firstPiece + it) }
                    val st = h.status()
                    _state.value = State(
                        Phase.Buffering, name,
                        bufferPercent = (have * 100 / needed),
                        peers = st.numPeers(),
                        speedKb = st.downloadRate() / 1024
                    )
                    if (have >= needed) break
                    delay(500)
                    waited += 500
                    if (waited > 240_000) throw IllegalStateException("slow")
                }
                // Wait briefly for the selected subtitle payloads. If a subtitle has no
                // seed availability, video playback must still proceed without it.
                val subtitleFiles = mutableListOf<TorrentSubtitle>()
                val persistentSubtitleDir = File(app.filesDir, "torrent_subtitles").also { it.mkdirs() }
                val subtitleRanges = subtitleIndices.associateWith { subIndex ->
                    val start = (fs.fileOffset(subIndex) / pieceLen).toInt()
                    val end = ((fs.fileOffset(subIndex) + fs.fileSize(subIndex) - 1) / pieceLen).toInt()
                    start..end
                }
                var subtitleWait = 0
                while (isActive && subtitleWait < 45_000 && subtitleRanges.any { (_, range) -> !range.all { h.havePiece(it) } }) {
                    delay(500)
                    subtitleWait += 500
                }
                for (subIndex in subtitleIndices) {
                    val subRange = subtitleRanges[subIndex] ?: continue
                    if (!subRange.all { h.havePiece(it) }) continue
                    val source = File(dir, fs.filePath(subIndex))
                    if (!source.isFile || source.length() < 1L) continue
                    val ext = source.extension.lowercase()
                    val raw = runCatching { source.readText(Charsets.UTF_8) }.getOrNull() ?: continue
                    val vtt = com.cinema.data.api.SubtitleConverter.toVtt(raw, ext, AppPrefs.subtitleDelayMs(app)) ?: continue
                    val converted = File(persistentSubtitleDir, "${titleKey(title)}_${season ?: 0}_${episode ?: 0}_$subIndex.vtt")
                    val written = runCatching { converted.writeText(vtt, Charsets.UTF_8); true }.getOrDefault(false)
                    if (!written) continue
                    val label = source.nameWithoutExtension
                    val lang = Regex("(?i)(?:^|[._ -])(fa|per|eng|en|ara|ar|fre|fr|spa|es|deu|de|ita|it|rus|ru|tur|tr)(?:$|[._ -])")
                        .find(label)?.groupValues?.get(1)?.lowercase()?.let {
                            when (it) { "per" -> "fa"; "eng" -> "en"; "ara" -> "ar"; "fre" -> "fr"; "spa" -> "es"; "deu" -> "de"; else -> it }
                        }
                    subtitleFiles += TorrentSubtitle("file://${converted.absolutePath}", label, lang)
                }
                cachedSubtitleTitle = titleKey(title)
                cachedSubtitleSeason = season
                cachedSubtitleEpisode = episode
                cachedSubtitles = subtitleFiles.toList()
                _state.value = State(
                    phase = Phase.Ready, name = name, bufferPercent = 100,
                    url = "http://127.0.0.1:${srv.port}/stream", subtitles = subtitleFiles
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("TorrentStreamer", "failed", e)
                val msg = when (e.message) {
                    "no-metadata" -> "اطلاعات تورنت دریافت نشد. شاید هیچ سید فعالی نیست."
                    "no-video" -> "فایل ویدیویی در این تورنت پیدا نشد."
                    "slow" -> "سرعت دانلود برای پخش کافی نیست."
                    else -> "پخش تورنت شروع نشد."
                }
                cleanup()
                _state.value = State(Phase.Error, error = msg)
            }
        }
    }

    /** Stops the download, closes the local server and deletes the cached data. */
    fun stop() {
        job?.cancel()
        job = null
        cleanup()
        _state.value = State()
    }

    /** Resets an error/ready state without touching a running stream. */
    fun clearError() { if (_state.value.phase == Phase.Error) _state.value = State() }

    private fun cleanup() {
        runCatching { server?.close() }
        server = null
        runCatching { session?.stop() }
        session = null
        runCatching { saveDir?.deleteRecursively() }
    }

    private fun mimeOf(name: String): String = when (name.substringAfterLast('.').lowercase()) {
        "mkv" -> "video/x-matroska"
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "ts" -> "video/mp2t"
        else -> "video/mp4"
    }

    // ── Local HTTP server with Range support ─────────────────────────────────

    private class StreamServer(
        private val file: File,
        private val size: Long,
        private val offset: Long,
        private val pieceLen: Int,
        private val lastPiece: Int,
        private val h: TorrentHandle,
        private val mime: String
    ) {
        private val socket = ServerSocket(0, 20, InetAddress.getByName("127.0.0.1"))
        val port: Int get() = socket.localPort
        @Volatile private var closed = false

        fun start() {
            thread(isDaemon = true, name = "torrent-http") {
                while (!closed) {
                    val client = try { socket.accept() } catch (e: Exception) { break }
                    thread(isDaemon = true, name = "torrent-conn") { serve(client) }
                }
            }
        }

        fun close() {
            closed = true
            runCatching { socket.close() }
        }

        private fun serve(client: Socket) {
            client.use { sock ->
                try {
                    val reader = sock.getInputStream().bufferedReader()
                    val request = reader.readLine() ?: return
                    var range: String? = null
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        if (line.startsWith("Range:", ignoreCase = true)) range = line.substringAfter(':').trim()
                    }

                    var start = 0L
                    var end = size - 1
                    range?.let { r ->
                        Regex("bytes=(\\d*)-(\\d*)").find(r)?.let { m ->
                            val a = m.groupValues[1]
                            val b = m.groupValues[2]
                            if (a.isNotEmpty()) {
                                start = a.toLong()
                                if (b.isNotEmpty()) end = b.toLong()
                            } else if (b.isNotEmpty()) {
                                start = (size - b.toLong()).coerceAtLeast(0)
                            }
                        }
                    }
                    end = minOf(end, size - 1)
                    val out = BufferedOutputStream(sock.getOutputStream())
                    if (start > end || start >= size) {
                        out.write("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */$size\r\nConnection: close\r\n\r\n".toByteArray())
                        out.flush()
                        return
                    }
                    val length = end - start + 1
                    val partial = range != null
                    val head = buildString {
                        append(if (partial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                        append("Content-Type: $mime\r\n")
                        append("Accept-Ranges: bytes\r\n")
                        if (partial) append("Content-Range: bytes $start-$end/$size\r\n")
                        append("Content-Length: $length\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    out.write(head.toByteArray())
                    out.flush()
                    if (request.startsWith("HEAD")) return

                    prioritize(start)
                    var pos = start
                    val buf = ByteArray(64 * 1024)
                    var raf: RandomAccessFile? = null
                    try {
                        while (pos <= end && !closed) {
                            val want = minOf(buf.size.toLong(), end - pos + 1).toInt()
                            if (!waitFor(pos, want)) break
                            if (raf == null) {
                                var tries = 0
                                while (!file.exists() && tries++ < 100 && !closed) Thread.sleep(100)
                                raf = RandomAccessFile(file, "r")
                            }
                            raf.seek(pos)
                            val n = raf.read(buf, 0, want)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            pos += n
                        }
                        out.flush()
                    } finally {
                        runCatching { raf?.close() }
                    }
                } catch (e: Exception) {
                    // player closed the connection (seek / stop): nothing to do
                }
            }
        }

        /** Ask libtorrent for the pieces right after [pos] first (used on start and on every seek). */
        private fun prioritize(pos: Long) {
            val p0 = ((offset + pos) / pieceLen).toInt()
            for (i in 0 until 16) {
                val p = p0 + i
                if (p > lastPiece) break
                runCatching { h.setPieceDeadline(p, (i + 1) * 300) }
            }
        }

        private fun waitFor(pos: Long, len: Int): Boolean {
            val p0 = ((offset + pos) / pieceLen).toInt()
            val p1 = ((offset + pos + len - 1) / pieceLen).toInt().coerceAtMost(lastPiece)
            for (p in p0..p1) {
                var waited = 0
                while (!h.havePiece(p)) {
                    if (closed) return false
                    runCatching { h.setPieceDeadline(p, 0) }
                    Thread.sleep(200)
                    waited += 200
                    if (waited > 180_000) return false
                }
            }
            return true
        }
    }
}
