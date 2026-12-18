package com.cinema.data.api

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleRepositoryTest {
    @Test fun rankingPrefersLanguageThenPlayerFormatThenNonHi() {
        val items = listOf(
            SubtitleItem(1, language = "en", format = "vtt", hearingImpaired = false),
            SubtitleItem(2, language = "fa", format = "srt", hearingImpaired = true),
            SubtitleItem(3, language = "fa", format = "vtt", hearingImpaired = true),
            SubtitleItem(4, language = "fa", format = "vtt", hearingImpaired = false)
        )
        val ranked = SubtitleRepository().rank(items, preferredLanguage = "fa", playerFormat = "vtt")
        assertEquals(listOf(4L, 3L, 2L, 1L), ranked.map { it.id })
    }

    @Test fun hiPreferenceMovesHiSubtitlesFirst() {
        val items = listOf(
            SubtitleItem(1, language = "fa", format = "srt", hearingImpaired = false),
            SubtitleItem(2, language = "fa", format = "srt", hearingImpaired = true)
        )
        val ranked = SubtitleRepository().rank(items, "fa", "srt", wantsHi = true)
        assertEquals(2L, ranked.first().id)
    }
}
