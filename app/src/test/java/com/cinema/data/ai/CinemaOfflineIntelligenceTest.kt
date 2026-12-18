package com.cinema.data.ai

import com.cinema.data.api.TorrentOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CinemaOfflineIntelligenceTest {
    private fun option(title: String, hash: String, resolution: String, seeds: Int, score: Int) = TorrentOption(
        quality = resolution, type = "test", size = "2 GB", seeds = seeds,
        magnet = "magnet:?xt=urn:btih:$hash", source = "test", title = title,
        sizeBytes = 2L * 1024 * 1024 * 1024, resolution = resolution, score = score
    )

    @Test fun prefersHealthyHighQualityRelease() {
        val low = option("Movie 720p", "a".repeat(40), "720p", 2, 50)
        val high = option("Movie 1080p", "b".repeat(40), "1080p", 80, 70)
        val advice = CinemaOfflineIntelligence.analyze(listOf(low, high))
        assertEquals(high.magnet, advice.recommended?.magnet)
    }

    @Test fun removesSameInfoHashDuplicates() {
        val first = option("Movie 1080p", "c".repeat(40), "1080p", 5, 60)
        val duplicate = first.copy(
            source = "another source",
            magnet = "magnet:?xt=urn:btih:${"e".repeat(40)}",
            seeds = 30
        )
        val advice = CinemaOfflineIntelligence.analyze(listOf(first, duplicate))
        assertEquals(1, advice.ranked.size)
        assertEquals(1, advice.removedDuplicates)
    }

    @Test fun keepsDifferentQualityVariants() {
        val fourK = option("Movie 2160p", "f".repeat(40), "2160p", 8, 70)
        val fullHd = option("Movie 1080p", "1".repeat(40), "1080p", 12, 60)
        val advice = CinemaOfflineIntelligence.analyze(listOf(fourK, fullHd))
        assertEquals(2, advice.ranked.size)
    }

    @Test fun facetFiltersByMetadata() {
        val hdr = option("Movie 1080p HDR", "d".repeat(40), "1080p", 10, 60).copy(hdr = "HDR")
        assertTrue(CinemaOfflineIntelligence.matchesFacet(hdr, "HDR"))
        assertNotNull(CinemaOfflineIntelligence.analyze(listOf(hdr)).recommended)
    }
}
