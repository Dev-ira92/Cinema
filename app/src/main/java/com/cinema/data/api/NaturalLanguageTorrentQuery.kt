package com.cinema.data.api

import com.cinema.data.AppPrefs

/** Converts Persian/English natural-language requests into local torrent search preferences. */
data class ParsedTorrentQuery(
    val title: String,
    val year: String,
    val rules: AppPrefs.PickRules,
    val detected: List<String>
)

object NaturalLanguageTorrentQuery {
    private val yearRegex = Regex("\\b(19\\d{2}|20\\d{2})\\b")

    fun parse(input: String, fallbackTitle: String, fallbackYear: String, base: AppPrefs.PickRules): ParsedTorrentQuery {
        var text = normalizeDigits(input.trim())
            .replace('ي', 'ی').replace('ك', 'ک')
        if (text.isBlank()) return ParsedTorrentQuery(fallbackTitle, fallbackYear, base, emptyList())

        val detected = mutableListOf<String>()
        val year = yearRegex.find(text)?.value ?: fallbackYear
        if (yearRegex.containsMatchIn(text)) {
            text = text.replace(yearRegex, " ")
            detected += year
        }

        var rules = base
        val qualityPatterns = listOf(
            Regex("(?i)\\b(2160p|4k|uhd|فورکی|4کی)\\b") to "2160p",
            Regex("(?i)\\b(1080p|full[ -]?hd|فول\\s*اچ\\s*دی)\\b") to "1080p",
            Regex("(?i)\\b(720p|hd|اچ\\s*دی)\\b") to "720p"
        )
        for ((regex, quality) in qualityPatterns) {
            if (regex.containsMatchIn(text)) {
                rules = rules.copy(preferredResolution = quality)
                text = text.replace(regex, " ")
                detected += quality
                break
            }
        }

        val dv = Regex("(?i)(dolby[ -]?vision|\\bdv\\b|دالبی\\s*ویژن)")
        val hdr = Regex("(?i)(\\bhdr(?:10?)?\\b|اچ\\s*دی\\s*آر)")
        when {
            dv.containsMatchIn(text) -> {
                rules = rules.copy(hdrMode = AppPrefs.HDR_MODE_REQUIRE_DV)
                text = text.replace(dv, " ")
                detected += "Dolby Vision"
            }
            hdr.containsMatchIn(text) -> {
                rules = rules.copy(hdrMode = AppPrefs.HDR_MODE_REQUIRE_HDR)
                text = text.replace(hdr, " ")
                detected += "HDR"
            }
        }

        val hevc = Regex("(?i)\\b(hevc|h\\.?265|x265)\\b")
        if (hevc.containsMatchIn(text)) {
            text = text.replace(hevc, " ")
            detected += "HEVC"
        }
        val av1 = Regex("(?i)\\bav1\\b")
        if (av1.containsMatchIn(text)) {
            text = text.replace(av1, " ")
            detected += "AV1"
        }

        val persianSubtitle = Regex("(زیرنویس\\s*فارسی|با\\s*زیرنویس\\s*فارسی|subtitle\\s*persian|persian\\s*sub)", RegexOption.IGNORE_CASE)
        if (persianSubtitle.containsMatchIn(text)) {
            rules = rules.copy(preferredSubtitleLanguage = "fa")
            text = text.replace(persianSubtitle, " ")
            detected += "زیرنویس فارسی"
        }
        val persianDub = Regex("(دوبله\\s*فارسی|صوت\\s*فارسی|persian\\s*dub|farsi\\s*dub)", RegexOption.IGNORE_CASE)
        if (persianDub.containsMatchIn(text)) {
            rules = rules.copy(preferredAudioLanguage = "fa")
            text = text.replace(persianDub, " ")
            detected += "دوبله فارسی"
        }

        text = text.replace(Regex("(?i)\\b(movie|film|series|show|فیلم|سریال|با کیفیت|کیفیت|نسخه)\\b"), " ")
            .replace(Regex("\\s+"), " ").trim()
        val title = text.ifBlank { fallbackTitle }
        return ParsedTorrentQuery(title, year, rules, detected.distinct())
    }

    private fun normalizeDigits(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            append(when (ch) {
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                else -> ch
            })
        }
    }
}
