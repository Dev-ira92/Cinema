package com.cinema.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import java.io.File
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

    @Test fun rankingTreatsIsoLanguageAliasesAsTheSameLanguage() {
        val items = listOf(
            SubtitleItem(1, language = "en", format = "vtt"),
            SubtitleItem(2, language = "per", format = "vtt"),
            SubtitleItem(3, language = "fas", format = "srt")
        )
        val ranked = SubtitleRepository().rank(items, preferredLanguage = "fa", playerFormat = "vtt")
        assertEquals(listOf(2L, 3L, 1L), ranked.map { it.id })
    }

    @Test fun unknownPreferredLanguageDoesNotAccidentallyPromoteUnknownEntries() {
        val items = listOf(
            SubtitleItem(1, language = "und", format = "srt"),
            SubtitleItem(2, language = "en", format = "vtt")
        )
        val ranked = SubtitleRepository().rank(items, preferredLanguage = "", playerFormat = "vtt")
        assertEquals(listOf(2L, 1L), ranked.map { it.id })
    }

    @Test fun hiPreferenceMovesHiSubtitlesFirst() {
        val items = listOf(
            SubtitleItem(1, language = "fa", format = "srt", hearingImpaired = false),
            SubtitleItem(2, language = "fa", format = "srt", hearingImpaired = true)
        )
        val ranked = SubtitleRepository().rank(items, "fa", "srt", wantsHi = true)
        assertEquals(2L, ranked.first().id)
    }

    @Test fun savingNewSubtitlesKeepsOlderFilesAndPutsNewOnesFirst() {
        fun file(path: String) = SubtitleFile("file://$path", path, "fa", "vtt", path)
        val merged = SubtitleRepository.mergeSavedSubtitles(
            existing = listOf(file("/old.vtt"), file("/shared.vtt")),
            incoming = listOf(file("/new.vtt"), file("/shared.vtt"))
        )
        assertEquals(listOf("/new.vtt", "/shared.vtt", "/old.vtt"), merged.map { it.localPath })
    }

    @Test fun savedSubtitleListHasASafeMaximumSize() {
        val files = (1..45).map { n -> SubtitleFile("file:///$n", "/$n", "fa", "vtt", "$n") }
        assertEquals(40, SubtitleRepository.mergeSavedSubtitles(emptyList(), files).size)
    }

    @Test fun releaseNameSimilarityBreaksTiesAfterLanguageAndFormat() {
        val items = listOf(
            SubtitleItem(1, language = "fa", format = "vtt", releaseName = "Other.Movie.2024.1080p"),
            SubtitleItem(2, language = "fa", format = "vtt", releaseName = "Dune.Part.Two.2024.WEB-DL"),
            SubtitleItem(3, language = "fa", format = "vtt", releaseName = "Dune.2021.BluRay")
        )
        val ranked = SubtitleRepository().rank(
            items, preferredLanguage = "fa", playerFormat = "vtt",
            releaseHint = "Dune Part Two"
        )
        assertEquals(listOf(2L, 3L, 1L), ranked.map { it.id })
    }

    @Test fun releaseNameMatchingIgnoresGenericQualityAndCodecTokens() {
        val repository = SubtitleRepository()
        val matching = repository.releaseMatchScore("Dune.Part.Two.1080p.WEB-DL.x265", "Dune Part Two")
        val unrelated = repository.releaseMatchScore("Other.Movie.1080p.WEB-DL.x265", "Dune Part Two")
        assertEquals(100, matching)
        assertEquals(0, unrelated)
    }

    @Test fun duplicateProviderEntriesAreRemovedByUniqueProviderId() {
        val items = listOf(
            SubtitleItem(10, language = "fa", format = "srt"),
            SubtitleItem(10, language = "en", format = "SRT"),
            SubtitleItem(10, language = "fa", format = "ass"),
            SubtitleItem(11, language = "fa", format = "srt")
        )
        val unique = SubtitleRepository.distinctSubtitleItems(items)
        assertEquals(listOf(10L, 11L), unique.map { it.id })
        assertEquals(listOf("srt", "srt"), unique.map { it.format.lowercase() })
    }

    @Test fun cachedSubtitleMustContainAWebVttHeader() {
        val file = File.createTempFile("cinema-subtitle", ".vtt")
        try {
            file.writeText("WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHello")
            assertTrue(SubtitleRepository.isReusableCachedSubtitle(file))
            file.writeText("not a subtitle")
            assertFalse(SubtitleRepository.isReusableCachedSubtitle(file))
            file.writeText("")
            assertFalse(SubtitleRepository.isReusableCachedSubtitle(file))
        } finally {
            file.delete()
        }
    }

    @Test fun subtitleIsWrittenOnlyAfterCompleteWebVttContentIsReady() {
        val dir = createTempDir(prefix = "cinema-subtitle-atomic-")
        val target = File(dir, "sample.vtt")
        try {
            assertFalse(SubtitleRepository.writeSubtitleAtomically(target, "not-vtt"))
            assertFalse(target.exists())
            val content = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nHello"
            assertTrue(SubtitleRepository.writeSubtitleAtomically(target, content))
            assertTrue(SubtitleRepository.isReusableCachedSubtitle(target))
            assertEquals(content, target.readText())
            assertEquals(listOf("sample.vtt"), dir.listFiles()?.map { it.name })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun failedReplacementKeepsPreviouslyValidSubtitle() {
        val dir = createTempDir(prefix = "cinema-subtitle-replace-")
        val target = File(dir, "sample.vtt")
        val original = "WEBVTT\n\n00:00:01.000 --> 00:00:02.000\nOriginal"
        try {
            assertTrue(SubtitleRepository.writeSubtitleAtomically(target, original))
            assertFalse(SubtitleRepository.writeSubtitleAtomically(target, "WEBVTT-broken"))
            assertEquals(original, target.readText())
            assertTrue(SubtitleRepository.isReusableCachedSubtitle(target))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun temporarySubtitleFilesAreExcludedFromOrphanCleanup() {
        val temporary = File("active-download.vtt.123.tmp")
        val completed = File("completed.vtt")
        assertTrue(SubtitleRepository.isTemporarySubtitleFile(temporary))
        assertFalse(SubtitleRepository.isTemporarySubtitleFile(completed))
    }

    @Test fun webVttHeaderMustBeACompleteFirstLine() {
        val file = File.createTempFile("cinema-subtitle-header", ".vtt")
        try {
            file.writeText("WEBVTT-invalid\n\ncontent")
            assertFalse(SubtitleRepository.isReusableCachedSubtitle(file))
            file.writeText("\uFEFFWEBVTT\n\ncontent")
            assertTrue(SubtitleRepository.isReusableCachedSubtitle(file))
        } finally {
            file.delete()
        }
    }

}
