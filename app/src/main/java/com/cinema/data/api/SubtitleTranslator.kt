package com.cinema.data.api

import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Translates a WebVTT file cue by cue, keeping every original timecode.
 * Cue texts are packed into batches (joined by a separator line) to keep the request count small.
 * Uses the same unofficial Google endpoint as [TranslateApi]; on any failure returns null.
 */
object SubtitleTranslator {
    private const val SEP = "\n§§\n"

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private class Cue(val time: String, val text: String)

    suspend fun translateVtt(vtt: String, targetLang: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val cues = vtt.removePrefix("WEBVTT").trim().split(Regex("\n{2,}")).mapNotNull { b ->
                val lines = b.lines()
                val ti = lines.indexOfFirst { it.contains("-->") }
                if (ti < 0) null else Cue(lines[ti], lines.drop(ti + 1).joinToString("\n"))
            }
            if (cues.isEmpty()) return@runCatching null

            // Batches of ≤ 1400 characters.
            val batches = mutableListOf<List<Int>>()
            var cur = mutableListOf<Int>(); var len = 0
            cues.forEachIndexed { i, c ->
                if (len + c.text.length > 1400 && cur.isNotEmpty()) { batches += cur; cur = mutableListOf(); len = 0 }
                cur += i; len += c.text.length + SEP.length
            }
            if (cur.isNotEmpty()) batches += cur

            val gate = Semaphore(4)
            val translated = arrayOfNulls<String>(cues.size)
            coroutineScope {
                batches.map { idxs ->
                    async {
                        gate.withPermit {
                            val joined = idxs.joinToString(SEP) { cues[it].text.replace("\n", " ⏎ ") }
                            val out = requestWithRetry(joined, targetLang) ?: return@withPermit
                            val parts = out.split(Regex("\\s*§§\\s*"))
                            if (parts.size == idxs.size)
                                idxs.forEachIndexed { k, i -> translated[i] = parts[k].replace("⏎", "\n").trim() }
                        }
                    }
                }.awaitAll()
            }
            // If too much failed, treat the whole translation as failed.
            if (translated.count { it != null } < cues.size * 0.8) return@runCatching null

            buildString {
                append("WEBVTT\n\n")
                cues.forEachIndexed { i, c -> append(c.time).append('\n').append(translated[i] ?: c.text).append("\n\n") }
            }
        }.getOrNull()
    }

    /** Blocking single request (for background threads): translated text, or null on failure. */
    fun translateBlocking(q: String, tl: String): String? = requestWithRetry(q, tl)

    private fun requestWithRetry(q: String, tl: String): String? {
        repeat(2) { request(q, tl)?.let { return it } }
        return null
    }

    private fun request(q: String, tl: String): String? = runCatching {
        val url = "https://translate.googleapis.com/translate_a/single".toHttpUrl().newBuilder()
            .addQueryParameter("client", "gtx").addQueryParameter("sl", "auto")
            .addQueryParameter("tl", tl).addQueryParameter("dt", "t").addQueryParameter("q", q).build()
        http.newCall(Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Linux; Android 14) Cinema/1.0").build())
            .execute().use { r ->
                if (!r.isSuccessful) return@use null
                val segs = JsonParser.parseString(r.body?.string().orEmpty()).asJsonArray[0].asJsonArray
                buildString { segs.forEach { s -> val p = s.asJsonArray[0]; if (!p.isJsonNull) append(p.asString) } }
            }
    }.getOrNull()
}
