package com.cinema.data.api

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.Charset

/** Converts SRT / ASS / SSA text into WebVTT, which every ExoPlayer build reads reliably. */
object SubtitleConverter {

    /** Decode common subtitle encodings, including Persian/Arabic Windows-1256 exports. */
    fun decode(bytes: ByteArray, declaredCharset: String? = null): String {
        if (bytes.isEmpty()) return ""
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte())
            return bytes.copyOfRange(3, bytes.size).toString(Charsets.UTF_8)
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte())
            return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16LE)
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte())
            return bytes.copyOfRange(2, bytes.size).toString(Charsets.UTF_16BE)

        if (!declaredCharset.isNullOrBlank()) {
            runCatching { return Charset.forName(declaredCharset).newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString() }
        }
        runCatching { return Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString() }
        // Persian and Arabic subtitle packs are frequently distributed in Windows-1256.
        return Charset.forName("windows-1256").decode(ByteBuffer.wrap(bytes)).toString()
    }

    fun toVtt(raw: String, format: String, offsetMs: Int = 0): String? {
        val text = raw.removePrefix("\uFEFF").replace("\u0000", "")
            .replace("\r\n", "\n").replace("\r", "\n").trim()
        if (text.isEmpty()) return null
        val ext = format.substringBefore(';').substringAfterLast('.').lowercase()
        val converted = when {
            text.startsWith("WEBVTT") -> text
            ext == "ass" || ext == "ssa" || text.contains("[Events]", ignoreCase = true) -> assToVtt(text)
            else -> srtToVtt(text)
        } ?: return null
        return if (offsetMs == 0) converted else shiftVttTimes(converted, offsetMs)
    }

    /** Positive offset delays cues; negative offset advances them. */
    private fun shiftVttTimes(vtt: String, offsetMs: Int): String {
        val timeLine = Regex("(?m)^(\\d{2,}:\\d{2}:\\d{2}\\.\\d{3})\\s+-->\\s+(\\d{2,}:\\d{2}:\\d{2}\\.\\d{3})(.*)$")
        fun shift(stamp: String): String {
            val parts = stamp.split(Regex("[:.]"))
            if (parts.size != 4) return stamp
            val total = (((parts[0].toLong() * 60 + parts[1].toLong()) * 60 + parts[2].toLong()) * 1000 + parts[3].toLong() + offsetMs)
                .coerceAtLeast(0L)
            val h = total / 3_600_000
            val m = (total % 3_600_000) / 60_000
            val sec = (total % 60_000) / 1000
            val ms = total % 1000
            return "%02d:%02d:%02d.%03d".format(h, m, sec, ms)
        }
        return timeLine.replace(vtt) { m ->
            "${shift(m.groupValues[1])} --> ${shift(m.groupValues[2])}${m.groupValues[3]}"
        }
    }

    private fun srtToVtt(text: String): String? {
        val sb = StringBuilder("WEBVTT\n\n")
        var cues = 0
        text.split(Regex("\n{2,}")).forEach { block ->
            val lines = block.lines().filter { it.isNotBlank() }
            val ti = lines.indexOfFirst { it.contains("-->") }
            if (ti < 0) return@forEach
            val time = normalizeSrtTime(lines[ti]) ?: return@forEach
            val body = lines.drop(ti + 1).joinToString("\n") { decodeEntities(stripTags(it)) }.trim()
            if (body.isEmpty()) return@forEach
            sb.append(time).append('\n').append(body).append("\n\n")
            cues++
        }
        return if (cues > 0) sb.toString() else null
    }

    private fun assToVtt(text: String): String? {
        var fmt: List<String> = emptyList()
        val sb = StringBuilder("WEBVTT\n\n")
        var cues = 0
        for (line in text.lines()) {
            if (line.startsWith("Format:") && fmt.isEmpty() && line.contains("Start")) {
                fmt = line.removePrefix("Format:").split(",").map { it.trim() }
            } else if (line.startsWith("Dialogue:") && fmt.isNotEmpty()) {
                val parts = line.removePrefix("Dialogue:").split(",", limit = fmt.size).map { it.trim() }
                val s = parts.getOrNull(fmt.indexOf("Start")) ?: continue
                val e = parts.getOrNull(fmt.indexOf("End")) ?: continue
                val body = (parts.getOrNull(fmt.indexOf("Text")) ?: continue)
                    .replace("\\N", "\n").replace("\\n", "\n")
                    .replace(Regex("\\{[^}]*}"), "").trim()
                if (body.isEmpty()) continue
                sb.append(assTime(s)).append(" --> ").append(assTime(e)).append('\n').append(body).append("\n\n")
                cues++
            }
        }
        return if (cues > 0) sb.toString() else null
    }

    private fun normalizeSrtTime(line: String): String? {
        val m = Regex("(\\d{1,2}:\\d{2}:\\d{2})[,.](\\d{1,3})\\s*-->\\s*(\\d{1,2}:\\d{2}:\\d{2})[,.](\\d{1,3})").find(line) ?: return null
        fun stamp(t: String, ms: String) = t.split(":").joinToString(":") { it.padStart(2, '0') } + "." + ms.padEnd(3, '0').take(3)
        return "${stamp(m.groupValues[1], m.groupValues[2])} --> ${stamp(m.groupValues[3], m.groupValues[4])}"
    }

    private fun decodeEntities(s: String): String = s
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<")
        .replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")

    /** "0:01:02.34" -> "00:01:02.340" */
    private fun assTime(t: String): String {
        val m = Regex("(\\d+):(\\d+):(\\d+)[.,](\\d+)").find(t) ?: return "00:00:00.000"
        val (h, mi, s, f) = m.destructured
        return "%02d:%02d:%02d.%s".format(h.toInt(), mi.toInt(), s.toInt(), f.padEnd(3, '0').take(3))
    }

    private fun stripTags(s: String) = s.replace(Regex("</?(?!i>|b>|u>)[a-zA-Z][^>]*>"), "").replace(Regex("\\{\\\\[^}]*}"), "")
}
