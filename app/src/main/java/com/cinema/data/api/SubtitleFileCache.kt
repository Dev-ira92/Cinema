package com.cinema.data.api

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.Charset
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import com.cinema.data.AppPrefs

/** Downloads remote subtitle text once, fixes its character encoding, converts it to WebVTT,
 * and keeps a local copy so playback does not depend on a subtitle host staying online. */
object SubtitleFileCache {
    data class Cached(val localUri: String, val label: String, val language: String?)

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(24, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun download(
        context: Context,
        url: String,
        label: String,
        language: String?,
        formatHint: String = ""
    ): Cached? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null
            val offsetMs = AppPrefs.subtitleDelayMs(context)
            val key = "$url|$formatHint|$offsetMs"
            val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
                .joinToString("") { "%02x".format(it) }
            val dir = File(context.cacheDir, "subtitle_files").apply { mkdirs() }
            val file = File(dir, "$digest.vtt")
            if (!file.exists() || file.length() == 0L) {
                val request = Request.Builder().url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) Cinema/1.0")
                    .header("Accept", "text/vtt, application/x-subrip, text/plain, */*")
                    .build()
                val vtt = client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body ?: return@withContext null
                    if (body.contentLength() > 12L * 1024L * 1024L) return@withContext null
                    val bytes = body.bytes()
                    if (bytes.isEmpty() || bytes.size > 12 * 1024 * 1024) return@withContext null
                    val charset = body.contentType()?.charset()?.name()
                    val raw = SubtitleConverter.decode(bytes, charset)
                    val fmt = formatHint.ifBlank {
                        url.substringBefore('?').substringBefore('#').substringAfterLast('.', "srt")
                    }
                    SubtitleConverter.toVtt(raw, fmt, offsetMs) ?: return@withContext null
                }
                val temp = File(dir, "$digest.tmp")
                temp.writeText(vtt, Charsets.UTF_8)
                if (!temp.renameTo(file)) {
                    temp.copyTo(file, overwrite = true)
                    temp.delete()
                }
            }
            Cached("file://${file.absolutePath}", label.ifBlank { "زیرنویس" }, language)
        }.getOrNull()
    }
}
