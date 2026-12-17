package com.cinema.data

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import com.cinema.data.api.Server2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Progress of the active in-app HLS download and its pending queue. */
data class DownloadProgress(
    val title: String,
    val done: Int = 0,
    val total: Int = 0,
    val merging: Boolean = false,
    val finished: Boolean = false,
    val error: String? = null,
    val savedAs: String? = null,
    /** A URI the in-app player can open (content:// or file://). */
    val playUri: String? = null,
    val bytesDone: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val paused: Boolean = false,
    val queued: Int = 0
) {
    val percent: Int get() = if (total > 0) (done * 100 / total).coerceIn(0, 100) else 0
}

/** One selectable quality of an HLS stream. [audioUrl] is set when audio is a separate playlist. */
data class HlsVariant(
    val label: String,
    val bandwidth: Long,
    val videoUrl: String,
    val audioUrl: String?,
    val estBytes: Long
)

data class SubtitleTrack(val name: String, val url: String)

data class StreamInfo(
    val isHls: Boolean,
    val variants: List<HlsVariant>,
    val durationSec: Long,
    val directBytes: Long,
    val subtitles: List<SubtitleTrack>
)

/** Plain file download through Android's DownloadManager (direct MP4/MKV/WebM links). */
fun enqueueFileDownload(context: Context, url: String, title: String, referer: String? = null): Boolean =
    runCatching {
        val ext = url.substringBefore('?').substringAfterLast('.', "mp4").take(4)
        val name = title.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifBlank { "video" } + "." + ext
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle(title)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_MOVIES, name)
        if (referer != null) req.addRequestHeader("Referer", referer)
        (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
        true
    }.getOrDefault(false)

/**
 * Inspects and downloads HLS (.m3u8) streams.
 *  - [inspect] lists qualities with estimated size, the duration and subtitle tracks.
 *  - [start] queues a quality for download into a single file. When the audio is a separate playlist
 *    (the usual reason for "no sound"), video and audio are downloaded separately and merged into an MP4.
 * Result goes to Movies/Cinema (.mp4 or .ts). Not supported: SAMPLE-AES / DRM streams.
 */
object HlsDownloader {
    private val _state = MutableStateFlow<DownloadProgress?>(null)
    val state: StateFlow<DownloadProgress?> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    data class QueueItem(val id: String, val title: String, val quality: String)
    private data class QueuedDownload(
        val context: Context,
        val variant: HlsVariant,
        val title: String,
        val id: String = UUID.randomUUID().toString()
    )
    private val queue = ArrayDeque<QueuedDownload>()
    @Volatile private var activeRequest: QueuedDownload? = null
    @Volatile private var queueRestoreAttempted = false
    private const val QUEUE_PREFS = "cinema_hls_download_queue"
    private const val QUEUE_KEY = "pending_items"
    private val _queueItems = MutableStateFlow<List<QueueItem>>(emptyList())
    /** Waiting HLS items, in their current execution order. */
    val queueItems: StateFlow<List<QueueItem>> = _queueItems.asStateFlow()
    private val _queueTitles = MutableStateFlow<List<String>>(emptyList())
    /** Backward-compatible title-only view of the waiting queue. */
    val queueTitles: StateFlow<List<String>> = _queueTitles.asStateFlow()

    private fun publishQueue() {
        val items = queue.map { QueueItem(it.id, it.title, it.variant.label) }
        _queueItems.value = items
        _queueTitles.value = items.map { it.title }
        _state.value = _state.value?.copy(queued = items.size)
    }

    /** Persists the active item first, followed by waiting items, so a process restart can resume the queue. */
    private fun persistQueueLocked(context: Context? = activeRequest?.context ?: queue.firstOrNull()?.context) {
        val app = context?.applicationContext ?: return
        val items = JSONArray()
        val pending = buildList {
            if (!cancelRequested) activeRequest?.let { add(it) }
            addAll(queue)
        }
        pending.forEach { item ->
            items.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("label", item.variant.label)
                put("bandwidth", item.variant.bandwidth)
                put("videoUrl", item.variant.videoUrl)
                put("audioUrl", item.variant.audioUrl ?: JSONObject.NULL)
                put("estBytes", item.variant.estBytes)
            })
        }
        app.getSharedPreferences(QUEUE_PREFS, Context.MODE_PRIVATE)
            .edit().putString(QUEUE_KEY, items.toString()).apply()
    }

    /** Restores unfinished HLS items once per process. The active item restarts from the beginning. */
    fun restorePendingQueue(context: Context) {
        synchronized(queue) {
            if (queueRestoreAttempted) return
            queueRestoreAttempted = true
            val raw = context.applicationContext.getSharedPreferences(QUEUE_PREFS, Context.MODE_PRIVATE)
                .getString(QUEUE_KEY, null) ?: return
            val items = runCatching { JSONArray(raw) }.getOrNull() ?: return
            for (i in 0 until items.length()) {
                val item = runCatching { items.getJSONObject(i) }.getOrNull() ?: continue
                val videoUrl = item.optString("videoUrl").takeIf { it.isNotBlank() } ?: continue
                val audioUrl = item.optString("audioUrl").takeIf { it.isNotBlank() && it != "null" }
                val variant = HlsVariant(
                    item.optString("label", "اصلی"), item.optLong("bandwidth"),
                    videoUrl, audioUrl, item.optLong("estBytes")
                )
                queue.addLast(
                    QueuedDownload(
                        context.applicationContext,
                        variant,
                        item.optString("title", "video"),
                        item.optString("id").takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
                    )
                )
            }
            if (queue.isNotEmpty()) {
                val first = queue.removeFirst()
                publishQueue()
                launchRequest(first)
            } else {
                persistQueueLocked(context)
                publishQueue()
            }
        }
    }
    @Volatile private var paused = false
    @Volatile private var activeKey: String? = null
    @Volatile private var lastRequest: QueuedDownload? = null
    @Volatile private var cancelRequested = false

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Referer", referer)
                    .header("Origin", referer.trimEnd('/'))
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
                    .build()
            )
        }
        .build()

    /** Referer sent with every request: the address of the page that plays the video (set from the server's page URL). */
    @Volatile var referer: String = "https://${Server2.HOST}/"

    val isRunning: Boolean get() = job?.isActive == true
    val queuedCount: Int get() = synchronized(queue) { queue.size }

    private fun requestKey(r: QueuedDownload): String = "${r.title.trim().lowercase()}|${r.variant.videoUrl}|${r.variant.audioUrl.orEmpty()}"

    /** Adds a quality to the serial queue; duplicate active/queued items are ignored. */
    fun start(context: Context, variant: HlsVariant, title: String) {
        val request = QueuedDownload(context.applicationContext, variant, title)
        synchronized(queue) {
            val key = requestKey(request)
            if (key == activeKey || queue.any { requestKey(it) == key }) return
            if (isRunning) {
                queue.addLast(request)
                publishQueue()
                persistQueueLocked(request.context)
                return
            }
            launchRequest(request)
        }
    }

    /** Removes one waiting item without disturbing the active download. */
    fun removeQueued(index: Int) {
        synchronized(queue) {
            if (index in queue.indices) {
                queue.removeAt(index)
                publishQueue()
                persistQueueLocked()
            }
        }
    }

    /** Moves a waiting item one position up (-1) or down (+1) in execution order. */
    fun moveQueued(index: Int, direction: Int) {
        if (direction != -1 && direction != 1) return
        synchronized(queue) {
            val target = index + direction
            if (index !in queue.indices || target !in queue.indices) return
            val items = queue.toMutableList()
            val item = items.removeAt(index)
            items.add(target, item)
            queue.clear()
            queue.addAll(items)
            publishQueue()
            persistQueueLocked()
        }
    }

    /** Moves a waiting item to the front so it starts immediately after the active item. */
    fun prioritizeQueued(index: Int) {
        synchronized(queue) {
            if (index !in queue.indices || index == 0) return
            val items = queue.toMutableList()
            val item = items.removeAt(index)
            items.add(0, item)
            queue.clear()
            queue.addAll(items)
            publishQueue()
            persistQueueLocked()
        }
    }

    /** Removes a set of waiting items by stable ID, without changing the active download. */
    fun removeQueuedItems(ids: Set<String>) {
        if (ids.isEmpty()) return
        synchronized(queue) {
            queue.removeAll { it.id in ids }
            publishQueue()
            persistQueueLocked()
        }
    }

    /** Clears waiting items; the active download, if any, continues. */
    fun clearQueue() {
        synchronized(queue) {
            queue.clear()
            publishQueue()
            persistQueueLocked()
        }
    }

    fun pause() { if (isRunning && !paused) { paused = true; _state.value = _state.value?.copy(paused = true) } }
    fun resume() { if (isRunning && paused) { paused = false; _state.value = _state.value?.copy(paused = false) } }
    fun retry() {
        val r = lastRequest ?: return
        synchronized(queue) {
            if (isRunning) return
            launchRequest(r)
        }
    }

    // ── Inspect ──────────────────────────────────────────────────────────────

    /** Null when the link cannot be read at all. [extraSubs] are subtitle URLs seen while extracting. */
    suspend fun inspect(url: String, extraSubs: List<String> = emptyList()): StreamInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val extra = extraSubs.distinct().mapIndexed { i, u ->
                SubtitleTrack(u.substringBefore('?').substringAfterLast('/').ifBlank { "subtitle ${i + 1}" }, u)
            }
            if (!url.contains(".m3u8")) {
                val size = runCatching {
                    client.newCall(Request.Builder().url(url).head().build()).execute().use {
                        it.header("Content-Length")?.toLongOrNull() ?: 0L
                    }
                }.getOrDefault(0L)
                return@runCatching StreamInfo(false, emptyList(), 0, size, extra)
            }

            val text = String(fetch(url))
            if (!text.contains("#EXT-X-STREAM-INF")) {
                val dur = duration(text)
                return@runCatching StreamInfo(
                    true, listOf(HlsVariant("اصلی", 0, url, null, 0)), dur, 0, extra
                )
            }
            val lines = text.lines()

            // Alternate renditions (audio / subtitles)
            val audio = mutableMapOf<String, String>()   // group id -> playlist url
            val subs = mutableListOf<SubtitleTrack>()
            lines.filter { it.startsWith("#EXT-X-MEDIA") }.forEach { l ->
                val a = attrs(l)
                val uri = a["URI"]?.let { resolve(url, it) }
                when (a["TYPE"]) {
                    "AUDIO" -> if (uri != null) {
                        val g = a["GROUP-ID"].orEmpty()
                        if (!audio.containsKey(g) || a["DEFAULT"] == "YES") audio[g] = uri
                    }
                    "SUBTITLES" -> if (uri != null) subs += SubtitleTrack(a["NAME"] ?: a["LANGUAGE"] ?: "subtitle", uri)
                }
            }

            // Variants
            val raw = mutableListOf<Triple<Long, String, String?>>()  // bandwidth, label, audio group
            val uris = mutableListOf<String>()
            lines.forEachIndexed { i, l ->
                if (l.startsWith("#EXT-X-STREAM-INF")) {
                    val a = attrs(l)
                    val bw = a["BANDWIDTH"]?.toLongOrNull() ?: 0L
                    val h = a["RESOLUTION"]?.substringAfter('x')?.toIntOrNull()
                    val label = if (h != null) "${h}p" else "${bw / 1000} kbps"
                    val uri = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") }?.trim()
                    if (uri != null) { raw += Triple(bw, label, a["AUDIO"]); uris += resolve(url, uri) }
                }
            }
            val best = raw.indices.maxByOrNull { raw[it].first } ?: return@runCatching null
            val dur = duration(String(fetch(uris[best])))

            val variants = raw.indices
                .map { i ->
                    val (bw, label, group) = raw[i]
                    val audioBw = if (group != null && audio[group] != null) 128_000L else 0L
                    HlsVariant(label, bw, uris[i], group?.let { audio[it] }, (bw + audioBw) * dur / 8)
                }
                .sortedByDescending { it.bandwidth }
                .distinctBy { it.label }
            StreamInfo(true, variants, dur, 0, (subs + extra).distinctBy { it.url })
        }.getOrNull()
    }

    private fun duration(playlist: String): Long =
        Regex("#EXTINF:([0-9.]+)").findAll(playlist).sumOf { it.groupValues[1].toDoubleOrNull() ?: 0.0 }.toLong()

    // ── Download ─────────────────────────────────────────────────────────────

    private fun launchRequest(request: QueuedDownload) {
        val context = request.context
        val variant = request.variant
        val title = request.title
        activeKey = requestKey(request)
        activeRequest = request
        lastRequest = request
        persistQueueLocked(request.context)
        paused = false
        val app = context.applicationContext
        _state.value = DownloadProgress(title, queued = queuedCount)
        job = scope.launch {
            var sink: Sink? = null
            val temps = mutableListOf<File>()
            try {
                val videoPlan = loadPlan(variant.videoUrl)
                val audioPlan = variant.audioUrl?.let { loadPlan(it) }
                if (videoPlan.segments.isEmpty()) error("empty playlist")
                val total = videoPlan.segments.size + (audioPlan?.segments?.size ?: 0)
                var done = 0
                var bytesDone = 0L
                val startedAt = System.nanoTime()
                val totalBytes = (variant.estBytes.takeIf { it > 0 } ?: 0L)
                val tick: (Int) -> Unit = { size ->
                    done++
                    bytesDone += size
                    val elapsed = ((System.nanoTime() - startedAt) / 1_000_000_000.0).coerceAtLeast(0.25)
                    _state.value = DownloadProgress(title, done, total, bytesDone = bytesDone,
                        totalBytes = totalBytes, speedBytesPerSec = (bytesDone / elapsed).toLong(), paused = paused, queued = queuedCount)
                }
                _state.value = DownloadProgress(title, 0, total, totalBytes = totalBytes, queued = queuedCount)

                if (audioPlan == null) {
                    val target = openSink(app, title, if (videoPlan.initUrl != null) "mp4" else "ts")
                    sink = target
                    downloadInto(videoPlan, target.out, tick)
                    target.finish()
                    _state.value = DownloadProgress(title, total, total, finished = true, savedAs = target.label, playUri = target.playUri,
                        bytesDone = bytesDone, totalBytes = totalBytes, queued = queuedCount)
                } else {
                    // Separate audio: download both, then merge into one MP4.
                    val vTmp = File(app.cacheDir, "cinema_video.tmp").also { temps += it }
                    val aTmp = File(app.cacheDir, "cinema_audio.tmp").also { temps += it }
                    val mTmp = File(app.cacheDir, "cinema_merged.mp4").also { temps += it }
                    FileOutputStream(vTmp).use { downloadInto(videoPlan, it, tick) }
                    FileOutputStream(aTmp).use { downloadInto(audioPlan, it, tick) }

                    _state.value = DownloadProgress(title, total, total, merging = true, bytesDone = bytesDone,
                        totalBytes = totalBytes, queued = queuedCount)
                    currentCoroutineContext().ensureActive()
                    mux(vTmp.absolutePath, aTmp.absolutePath, mTmp.absolutePath)

                    val target = openSink(app, title, "mp4")
                    sink = target
                    mTmp.inputStream().use { it.copyTo(target.out) }
                    target.finish()
                    _state.value = DownloadProgress(title, total, total, finished = true, savedAs = target.label, playUri = target.playUri,
                        bytesDone = bytesDone, totalBytes = totalBytes, queued = queuedCount)
                }
            } catch (e: CancellationException) {
                sink?.discard()
                _state.value = null
                throw e
            } catch (e: Exception) {
                sink?.discard()
                val msg = if (e.message == "encrypted") "این استریم رمزگذاری‌شده است و دانلود نمی‌شود."
                          else "دانلود ناموفق بود. لینک ممکن است منقضی شده باشد."
                _state.value = DownloadProgress(title, error = msg, queued = queuedCount)
            } finally {
                temps.forEach { runCatching { it.delete() } }
                synchronized(queue) {
                    activeKey = null
                    activeRequest = null
                    if (cancelRequested) {
                        cancelRequested = false
                        if (queue.isNotEmpty()) launchRequest(queue.removeFirst())
                    } else if (queue.isNotEmpty()) {
                        launchRequest(queue.removeFirst())
                    } else if (_state.value?.finished == true || _state.value?.error != null) {
                        _state.value = _state.value?.copy(queued = 0)
                    }
                    publishQueue()
                    persistQueueLocked(context)
                }
            }
        }
    }

    fun cancel() {
        paused = false
        synchronized(queue) {
            if (isRunning) {
                cancelRequested = true
                persistQueueLocked()
                job?.cancel()
                _state.value = null
            } else if (queue.isNotEmpty()) {
                activeKey = null
                launchRequest(queue.removeFirst())
                publishQueue()
                persistQueueLocked()
            } else {
                activeKey = null
                activeRequest = null
                _state.value = null
                persistQueueLocked()
            }
        }
    }
    fun clear() { if (!isRunning) _state.value = null }

    private suspend fun downloadInto(plan: Plan, out: OutputStream, onSegment: (Int) -> Unit) {
        plan.initUrl?.let { out.write(retry { fetch(it) }) }
        var key: ByteArray? = null
        var keyUrl: String? = null
        for (seg in plan.segments) {
            currentCoroutineContext().ensureActive()
            while (paused) kotlinx.coroutines.delay(200)
            var data = retry { fetch(seg.url) }
            val kUrl = seg.keyUrl
            if (kUrl != null) {
                if (keyUrl != kUrl) { key = retry { fetch(kUrl) }; keyUrl = kUrl }
                data = decrypt(data, key!!, seg.iv)
            }
            out.write(data)
            onSegment(data.size)
        }
    }

    /** Merges the video track of [videoPath] and the audio track of [audioPath] into an MP4. */
    private fun mux(videoPath: String, audioPath: String, outPath: String) {
        val vEx = MediaExtractor().apply { setDataSource(videoPath) }
        val aEx = MediaExtractor().apply { setDataSource(audioPath) }
        val muxer = MediaMuxer(outPath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        try {
            fun track(ex: MediaExtractor, prefix: String): Int {
                for (i in 0 until ex.trackCount) {
                    if (ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith(prefix) == true) return i
                }
                error("no $prefix track")
            }
            val vi = track(vEx, "video/")
            val ai = track(aEx, "audio/")
            vEx.selectTrack(vi)
            aEx.selectTrack(ai)
            val vOut = muxer.addTrack(vEx.getTrackFormat(vi))
            val aOut = muxer.addTrack(aEx.getTrackFormat(ai))

            // Keep the two tracks in sync: subtract one common start time.
            val base = minOf(
                vEx.sampleTime.takeIf { it >= 0 } ?: 0L,
                aEx.sampleTime.takeIf { it >= 0 } ?: 0L
            )
            muxer.start()
            val buf = ByteBuffer.allocate(2 * 1024 * 1024)
            val info = MediaCodec.BufferInfo()
            fun copy(ex: MediaExtractor, outTrack: Int) {
                while (true) {
                    buf.clear()
                    val size = ex.readSampleData(buf, 0)
                    if (size < 0) break
                    info.offset = 0
                    info.size = size
                    info.presentationTimeUs = (ex.sampleTime - base).coerceAtLeast(0)
                    info.flags = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0)
                        MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    muxer.writeSampleData(outTrack, buf, info)
                    ex.advance()
                }
            }
            copy(vEx, vOut)
            copy(aEx, aOut)
            muxer.stop()
        } finally {
            runCatching { muxer.release() }
            vEx.release()
            aEx.release()
        }
    }

    // ── Playlist parsing ─────────────────────────────────────────────────────

    private class Segment(val url: String, val keyUrl: String?, val iv: ByteArray)
    private class Plan(val initUrl: String?, val segments: List<Segment>)

    private fun fetch(url: String): ByteArray =
        client.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) error("http ${r.code}")
            r.body?.bytes() ?: ByteArray(0)
        }

    private inline fun <T> retry(block: () -> T): T {
        var last: Exception? = null
        repeat(3) { try { return block() } catch (e: CancellationException) { throw e } catch (e: Exception) { last = e } }
        throw last ?: IllegalStateException()
    }

    private fun resolve(base: String, ref: String): String = URI(base).resolve(ref).toString()

    private fun attrs(line: String): Map<String, String> =
        Regex("([A-Z0-9-]+)=(\"[^\"]*\"|[^,]*)").findAll(line.substringAfter(':')).associate {
            it.groupValues[1] to it.groupValues[2].trim('"')
        }

    private fun loadPlan(url: String): Plan {
        var base = url
        var text = String(fetch(url))
        if (text.contains("#EXT-X-STREAM-INF")) {
            // Master playlist passed directly: take the highest bandwidth variant.
            val lines = text.lines()
            var best = -1L
            var bestUri: String? = null
            lines.forEachIndexed { i, l ->
                if (l.startsWith("#EXT-X-STREAM-INF")) {
                    val bw = attrs(l)["BANDWIDTH"]?.toLongOrNull() ?: 0L
                    val uri = lines.drop(i + 1).firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                    if (uri != null && bw > best) { best = bw; bestUri = uri.trim() }
                }
            }
            val chosen = bestUri ?: error("no variant")
            base = resolve(url, chosen)
            text = String(fetch(base))
        }

        var initUrl: String? = null
        var keyUrl: String? = null
        var ivAttr: ByteArray? = null
        var seq = Regex("#EXT-X-MEDIA-SEQUENCE:(\\d+)").find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val segs = mutableListOf<Segment>()
        for (raw in text.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MAP") -> attrs(line)["URI"]?.let { initUrl = resolve(base, it) }
                line.startsWith("#EXT-X-KEY") -> {
                    val a = attrs(line)
                    when (a["METHOD"]) {
                        "NONE", null -> { keyUrl = null; ivAttr = null }
                        "AES-128" -> {
                            keyUrl = a["URI"]?.let { resolve(base, it) }
                            ivAttr = a["IV"]?.removePrefix("0x")?.removePrefix("0X")?.let { hex ->
                                hex.padStart(32, '0').chunked(2).map { it.toInt(16).toByte() }.toByteArray()
                            }
                        }
                        else -> error("encrypted")
                    }
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val iv = ivAttr ?: ByteArray(16).also { b ->
                        var v = seq
                        for (i in 15 downTo 8) { b[i] = (v and 0xFF).toByte(); v = v shr 8 }
                    }
                    segs += Segment(resolve(base, line), keyUrl, iv)
                    seq++
                }
            }
        }
        return Plan(initUrl, segs)
    }

    private fun decrypt(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return c.doFinal(data)
    }

    // ── Output file ──────────────────────────────────────────────────────────

    private class Sink(
        val out: OutputStream,
        val label: String,
        val playUri: String,
        private val onFinish: () -> Unit,
        private val onDiscard: () -> Unit
    ) {
        fun finish() { out.flush(); out.close(); onFinish() }
        fun discard() { runCatching { out.close() }; runCatching { onDiscard() } }
    }

    private fun openSink(context: Context, title: String, ext: String): Sink {
        val safe = title.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifBlank { "video" }
        val fileName = "$safe.$ext"
        val mime = if (ext == "mp4") "video/mp4" else "video/mp2t"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, mime)
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Cinema")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: error("no uri")
            val out = resolver.openOutputStream(uri) ?: error("no stream")
            return Sink(
                out, "Movies/Cinema/$fileName", uri.toString(),
                onFinish = {
                    resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
                },
                onDiscard = { resolver.delete(uri, null, null) }
            )
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val file = File(dir, fileName)
        return Sink(FileOutputStream(file), file.absolutePath, Uri.fromFile(file).toString(), onFinish = {}, onDiscard = { file.delete() })
    }
}

/** Saves a text file (subtitle) to Download/Cinema. Returns true on success. */
suspend fun saveSubtitle(context: Context, name: String, url: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
        fun get(u: String): String = client.newCall(
            Request.Builder().url(u).header("Referer", HlsDownloader.referer).build()
        ).execute().use { r -> if (!r.isSuccessful) error("http ${r.code}"); r.body?.string().orEmpty() }

        var text = get(url)
        var ext = url.substringBefore('?').substringAfterLast('.', "vtt").takeIf { it in listOf("srt", "vtt", "ass", "ssa") } ?: "vtt"
        if (url.contains(".m3u8") || text.startsWith("#EXTM3U")) {
            // Subtitle playlist: join its WEBVTT parts into one file.
            val parts = text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            val joined = StringBuilder("WEBVTT\n\n")
            parts.forEach { p ->
                val body = get(URI(url).resolve(p).toString())
                joined.append(body.removePrefix("\uFEFF").lines().dropWhile { it.startsWith("WEBVTT") || it.startsWith("X-TIMESTAMP-MAP") }
                    .joinToString("\n")).append("\n")
            }
            text = joined.toString()
            ext = "vtt"
        }
        val fileName = name.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifBlank { "subtitle" }.let { if (it.contains('.')) it.substringBeforeLast('.') else it } + "." + ext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, "Download/Cinema")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("no uri")
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            File(dir, fileName).writeText(text)
        }
        true
    }.getOrDefault(false)
}
