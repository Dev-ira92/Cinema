package com.cinema.data.api

/** Scores a subtitle filename against the title and, when available, the exact TV episode. */
object SubtitleMatcher {
    private val technicalTags = setOf(
        "480p", "720p", "1080p", "2160p", "4k", "uhd", "hdr", "hdr10", "dv",
        "bluray", "brrip", "bdrip", "web", "webrip", "webdl", "hdtv", "dvdrip",
        "x264", "x265", "h264", "h265", "hevc", "av1", "aac", "dts", "dtsma",
        "proper", "repack", "limited", "extended", "remux", "aac2", "yify", "yts"
    )

    private val seasonEpisodePatterns = listOf(
        Regex("(?i)\\bS(\\d{1,2})[ ._-]*E(\\d{1,3})\\b"),
        Regex("(?i)\\b(\\d{1,2})x(\\d{1,3})\\b")
    )

    private fun tokens(value: String): Set<String> = value.lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length > 1 && it !in technicalTags }
        .toSet()

    private fun episodeOf(value: String): Pair<Int, Int>? {
        for (pattern in seasonEpisodePatterns) {
            val match = pattern.find(value) ?: continue
            val season = match.groupValues[1].toIntOrNull() ?: continue
            val episode = match.groupValues[2].toIntOrNull() ?: continue
            return season to episode
        }
        return null
    }

    /** Higher scores are better. An explicitly different season/episode is rejected. */
    fun score(
        candidate: String,
        releaseTitle: String,
        season: Int? = null,
        episode: Int? = null,
        format: String = ""
    ): Int {
        var score = 0
        if (season != null && episode != null) {
            val foundEpisode = episodeOf(candidate)
            if (foundEpisode != null) {
                if (foundEpisode.first != season || foundEpisode.second != episode) return Int.MIN_VALUE
                score += 100
            }
        }

        val wanted = tokens(releaseTitle)
        val available = tokens(candidate)
        if (wanted.isNotEmpty()) {
            val matched = wanted.count { it in available }
            val coverage = matched * 100 / wanted.size
            score += matched * 10 + coverage / 2
            val normalizedTitle = wanted.joinToString(" ")
            val normalizedCandidate = available.joinToString(" ")
            if (normalizedTitle.isNotBlank() && normalizedCandidate.contains(normalizedTitle)) score += 20
        }

        score += when (format.lowercase().removePrefix(".")) {
            "srt" -> 4
            "ass", "ssa" -> 2
            "vtt" -> 1
            else -> 0
        }
        return score
    }
}
