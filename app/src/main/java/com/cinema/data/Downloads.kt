package com.cinema.data

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.cinema.data.api.Server2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Progress of the (single) in-app download. */
data class DownloadProgress(
    val title: String,
    val done: Int = 0,
    val total: Int = 0,
    val finished: Boolean = false,
    val error: String? = null,
    val savedAs: String? = null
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
 * Downloads an HLS (.m3u8) stream into ONE video file (the picked quality is the best one).
 * Segments are fetched one by one, decrypted when the playlist uses AES-128, and appended.
 * Result: .ts (MPEG-TS) or .mp4 (fragmented MP4) in Movies/Cinema. Not supported: SAMPLE-AES/DRM streams.
 */
object HlsDownloader {
    private val _state = MutableStateFlow<DownloadProgress?>(null)
    val state: StateFlow<DownloadProgress?> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Referer", "https://${Server2.HOST}")
                    .header("Origin", "https://${Server2.HOST}")
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
                    .build()
            )
        }
        .build()

    val isRunning: Boolean get() = job?.isActive == true

    fun start(context: Context, playlistUrl: String, title: String) {
        if (isRunning) return
        val app = context.applicationContext
        _state.value = DownloadProgress(title)
        job = scope.launch {
            var sink: Sink? = null
            try {
                val plan = loadPlan(playlistUrl)
                if (plan.segments.isEmpty()) error("empty playlist")
                val target = openSink(app, title, if (plan.initUrl != null) "mp4" else "ts")
                sink = target
                _state.value = DownloadProgress(title, 0, plan.segments.size)

                plan.initUrl?.let { target.out.write(fetch(it)) }
                var key: ByteArray? = null
                var keyUrl: String? = null
                plan.segments.forEachIndexed { index, seg ->
                    if (!isActive) throw CancellationException()
                    var data = retry { fetch(seg.url) }
                    if (seg.keyUrl != null) {
                        if (keyUrl != seg.keyUrl) { key = retry { fetch(seg.keyUrl) }; keyUrl = seg.keyUrl }
                        data = decrypt(data, key!!, seg.iv)
                    }
                    target.out.write(data)
                    _state.value = DownloadProgress(title, index + 1, plan.segments.size)
                }
                target.finish()
                _state.value = DownloadProgress(title, plan.segments.size, plan.segments.size, finished = true, savedAs = target.label)
            } catch (e: CancellationException) {
                sink?.discard()
                _state.value = null
                throw e
            } catch (e: Exception) {
                sink?.discard()
                val msg = if (e.message == "encrypted") "این استریم رمزگذاری‌شده است و دانلود نمی‌شود."
                          else "دانلود ناموفق بود. لینک ممکن است منقضی شده باشد."
                _state.value = DownloadProgress(title, error = msg)
            }
        }
    }

    fun cancel() { job?.cancel(); job = null; _state.value = null }
    fun clear() { if (!isRunning) _state.value = null }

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
            // Master playlist: pick the highest bandwidth variant.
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
                out, "Movies/Cinema/$fileName",
                onFinish = {
                    resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
                },
                onDiscard = { resolver.delete(uri, null, null) }
            )
        }
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val file = File(dir, fileName)
        return Sink(FileOutputStream(file), file.absolutePath, onFinish = {}, onDiscard = { file.delete() })
    }
}
