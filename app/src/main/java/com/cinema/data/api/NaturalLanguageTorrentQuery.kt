package com.cinema.data.api

import com.cinema.data.AppPrefs

/** Converts a short natural-language torrent request into a title and search preferences. */
data class ParsedTorrentQuery(
    val title: String,
    val year: String,
    val rules: AppPrefs.PickRules,
    val detected: List<String>
)

object NaturalLanguageTorrentQuery {
    private val yearRegex = Regex("\\b(19\\d{2}|20\\d{2})\\b")

    fun parse(input: String, fallbackTitle: String, fallbackYear: String, base: AppPrefs.PickRules): ParsedTorrentQuery {
        var text = input.trim()
        if (text.isBlank()) return ParsedTorrentQuery(fallbackTitle, fallbackYear, base, emptyList())
        val detected = mutableListOf<String>()
        val year = yearRegex.find(text)?.value ?: fallbackYear
        if (yearRegex.containsMatchIn(text)) { text = text.replace(yearRegex, " "); detected += year }

        var rules = base
        val qualityPatterns = listOf(
            Regex("(?i)\\b(2160p|4k|uhd)\\b") to "2160p",
            Regex("(?i)\\b(1080p|full[ -]?hd)\\b") to "1080p",
            Regex("(?i)\\b(720p|hd)\\b") to "720p"
        )
        for ((regex, quality) in qualityPatterns) {
            if (regex.containsMatchIn(text)) {
                rules = rules.copy(preferredResolution = quality)
                text = text.replace(regex, " ")
                detected += quality
                break
            }
        }
        val dv = Regex("(?i)\\b(dolby[ -]?vision|\\bdv\\b)\\b")
        val hdr = Regex("(?i)\\bhdr10?\\b")
        when {
            dv.containsMatchIn(text) -> { rules = rules.copy(hdrMode = AppPrefs.HDR_MODE_REQUIRE_DV); text = text.replace(dv, " "); detected += "Dolby Vision" }
            hdr.containsMatchIn(text) -> { rules = rules.copy(hdrMode = AppPrefs.HDR_MODE_REQUIRE_HDR); text = text.replace(hdr, " "); detected += "HDR" }
        }
        text = text.replace(Regex("(?i)\\b(movie|film|series|show|فیلم|سریال|با کیفیت|کیفیت|نسخه)\\b"), " ")
            .replace(Regex("\\s+"), " ").trim()
        val title = text.ifBlank { fallbackTitle }
        return ParsedTorrentQuery(title, year, rules, detected)
    }
}
