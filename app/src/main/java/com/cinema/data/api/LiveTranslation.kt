package com.cinema.data.api

import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicReferenceArray
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Subtitle translation that starts showing text immediately.
 *
 * It holds the cues of an original (English) WebVTT and translates them cue by cue, always the
 * untranslated cues nearest AFTER the current playback position first (so playback and seeking
 * never wait), and carries on with the rest of the film in the background. [textAt] returns the
 * translation when it is ready and the original text until then. When everything is translated the
 * whole file is written to [start]'s cache file, so the next playback has it instantly.
 *
 * Engine: Google ML Kit on-device translation (offline, no rate limit, ~30 MB model downloaded once);
 * when the model is not available (yet), the same web endpoint the app already uses.
 */
class LiveTranslation(originalVtt: String, private val targetLang: String, private val sourceLang: String = "en") {

    private class Cue(val start: Long, val end: Long, val text: String)

    private val cues: List<Cue> = parse(originalVtt)
    private val done = AtomicReferenceArray<String?>(cues.size)
    @Volatile private var positionMs = 0L
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _progress = MutableStateFlow(0)
    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()
    /** 0..100: how much of the whole file is translated. */
    val progress: StateFlow<Int> = _progress.asStateFlow()

    val isEmpty: Boolean get() = cues.isEmpty()

    /** Called by the player a few times per second. */
    fun setPosition(ms: Long) { positionMs = ms }

    fun stop() { job?.cancel(); job = null; _paused.value = true }

    /** Pause after the current translation batch; completed cues are checkpointed. */
    fun pause() {
        _paused.value = true
        job?.cancel()
        job = null
    }

    /** Resume from the last saved cue without retranslating completed lines. */
    fun resume(cacheFile: File) {
        if (_paused.value || job?.isActive != true) start(cacheFile)
    }

    /** The text to show at [ms]: translated if ready, otherwise the original line; null when no cue is active. */
    fun textAt(ms: Long): String? {
        var lo = 0; var hi = cues.size - 1; var idx = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (cues[mid].start <= ms) { idx = mid; lo = mid + 1 } else hi = mid - 1
        }
        for (i in idx downTo maxOf(0, idx - 2)) {
            val c = cues[i]
            if (ms in c.start..c.end) return clean(done.get(i) ?: c.text)
        }
        return null
    }

    fun start(cacheFile: File) {
        if (job?.isActive == true || cues.isEmpty()) return
        _paused.value = false
        job = scope.launch {
            var ml: Translator? = null
            try {
                restorePartial(cacheFile)
                _progress.value = translatedCount() * 100 / cues.size
                ml = prepareMlKit()
                var failures = 0
                while (isActive) {
                    val batch = nextBatch(12)
                    if (batch.isEmpty()) break
                    val out = translate(batch.map { cues[it].text }, ml)
                    var ok = 0
                    batch.forEachIndexed { k, idx ->
                        out[k]?.takeIf { it.isNotBlank() }?.let { done.set(idx, it); ok++ }
                    }
                    _progress.value = translatedCount() * 100 / cues.size
                    writePartial(cacheFile)
                    if (ok == 0) {
                        failures++
                        if (failures >= 4) break
                        delay(1500L * failures)
                    } else failures = 0
                    delay(20)
                }
                if (translatedCount() == cues.size) {
                    writeCache(cacheFile)
                    File(cacheFile.absolutePath + ".partial").delete()
                }
            } finally {
                runCatching { ml?.close() }
                if (!isActive && !_paused.value) _paused.value = true
            }
        }
    }

    private fun restorePartial(cacheFile: File) {
        val file = File(cacheFile.absolutePath + ".partial")
        if (!file.exists() || file.length() > 8L * 1024L * 1024L) return
        runCatching {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val index = item.optInt("i", -1)
                val value = item.optString("t")
                if (index in cues.indices && value.isNotBlank()) done.set(index, value)
            }
        }
    }

    private fun writePartial(cacheFile: File) {
        runCatching {
            val arr = JSONArray()
            for (i in cues.indices) {
                val value = done.get(i) ?: continue
                arr.put(JSONObject().put("i", i).put("t", value))
            }
            val file = File(cacheFile.absolutePath + ".partial")
            val temp = File(file.absolutePath + ".tmp")
            temp.writeText(arr.toString())
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
        }
    }

    // ── Internals ──────────────────────────────────────────────────────────

    private fun translatedCount(): Int = (0 until cues.size).count { done.get(it) != null }

    /** Up to [n] untranslated cues, starting at the one playing now and wrapping around to the beginning. */
    private fun nextBatch(n: Int): List<Int> {
        val pos = positionMs
        val first = cues.indexOfFirst { it.end >= pos }.let { if (it < 0) 0 else it }
        val out = ArrayList<Int>(n)
        var i = first
        var steps = 0
        while (steps < cues.size && out.size < n) {
            if (done.get(i) == null) out += i
            i = (i + 1) % cues.size
            steps++
        }
        return out
    }

    private suspend fun prepareMlKit(): Translator? {
        val src = TranslateLanguage.fromLanguageTag(sourceLang) ?: return null
        val tgt = TranslateLanguage.fromLanguageTag(targetLang) ?: return null
        val t = runCatching {
            Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(src).setTargetLanguage(tgt).build())
        }.getOrNull() ?: return null
        val ready = runCatching {
            // The first time this downloads the language model (~30 MB). Until it is ready the web
            // endpoint is used; the download itself carries on in the background.
            withTimeoutOrNull(15_000) { t.downloadModelIfNeeded(DownloadConditions.Builder().build()).await(); true }
        }.getOrNull()
        if (ready != true) { runCatching { t.close() }; return null }
        return t
    }

    private suspend fun translate(texts: List<String>, ml: Translator?): List<String?> {
        if (ml != null) {
            val r = texts.map { t -> runCatching { ml.translate(strip(t)).await() }.getOrNull() }
            if (r.any { it != null }) return r
        }
        val joined = texts.joinToString("\n§§\n") { strip(it).replace("\n", " ⏎ ") }
        val parts = SubtitleTranslator.translateBlocking(joined, targetLang)?.split(Regex("\\s*§§\\s*"))
        if (parts != null && parts.size == texts.size) return parts.map { it.replace("⏎", "\n").trim().ifEmpty { null } }
        return texts.map { t -> SubtitleTranslator.translateBlocking(strip(t), targetLang)?.trim() }
    }

    private fun writeCache(file: File) {
        runCatching {
            val sb = StringBuilder("WEBVTT\n\n")
            cues.forEachIndexed { i, c ->
                sb.append(fmt(c.start)).append(" --> ").append(fmt(c.end)).append('\n')
                    .append(done.get(i) ?: c.text).append("\n\n")
            }
            file.writeText(sb.toString())
        }
    }

    private fun fmt(ms: Long) = "%02d:%02d:%02d.%03d".format(ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60, ms % 1000)

    private fun strip(s: String) = s.replace(Regex("<[^>]+>"), "").trim()
    private fun clean(s: String) = strip(s)

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
    }

    companion object {
        private val TIME = Regex("(?:(\\d+):)?(\\d+):(\\d+)[.,](\\d+)")

        private fun ms(m: MatchResult): Long {
            val (h, mi, s, f) = m.destructured
            return (h.ifEmpty { "0" }.toLong() * 3600 + mi.toLong() * 60 + s.toLong()) * 1000 + f.padEnd(3, '0').take(3).toLong()
        }

        private fun parse(vtt: String): List<Cue> =
            vtt.removePrefix("WEBVTT").replace("\r\n", "\n").trim().split(Regex("\n{2,}")).mapNotNull { block ->
                val lines = block.lines()
                val ti = lines.indexOfFirst { it.contains("-->") }
                if (ti < 0) return@mapNotNull null
                val times = TIME.findAll(lines[ti]).toList()
                if (times.size < 2) return@mapNotNull null
                val text = lines.drop(ti + 1).joinToString("\n").trim()
                if (text.isEmpty()) null else Cue(ms(times[0]), ms(times[1]), text)
            }.sortedBy { it.start }
    }
}
