package com.cinema.data.api

/** Converts SRT / ASS / SSA text into WebVTT, which every ExoPlayer build reads reliably. */
object SubtitleConverter {

    fun toVtt(raw: String, format: String): String? {
        val text = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n").trim()
        if (text.isEmpty()) return null
        return when {
            text.startsWith("WEBVTT") -> text
            format == "ass" || format == "ssa" || text.contains("[Events]") -> assToVtt(text)
            else -> srtToVtt(text)
        }
    }

    private fun srtToVtt(text: String): String? {
        val sb = StringBuilder("WEBVTT\n\n")
        var cues = 0
        text.split(Regex("\n{2,}")).forEach { block ->
            val lines = block.lines().filter { it.isNotBlank() }
            val ti = lines.indexOfFirst { it.contains("-->") }
            if (ti < 0) return@forEach
            val time = lines[ti].replace(',', '.').trim()
            val body = lines.drop(ti + 1).joinToString("\n") { stripTags(it) }.trim()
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

    /** "0:01:02.34" -> "00:01:02.340" */
    private fun assTime(t: String): String {
        val m = Regex("(\\d+):(\\d+):(\\d+)[.,](\\d+)").find(t) ?: return "00:00:00.000"
        val (h, mi, s, f) = m.destructured
        return "%02d:%02d:%02d.%s".format(h.toInt(), mi.toInt(), s.toInt(), f.padEnd(3, '0').take(3))
    }

    private fun stripTags(s: String) = s.replace(Regex("</?(?!i>|b>|u>)[a-zA-Z][^>]*>"), "").replace(Regex("\\{\\\\[^}]*}"), "")
}
