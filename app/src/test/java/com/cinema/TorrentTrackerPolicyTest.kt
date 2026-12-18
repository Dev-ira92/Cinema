package com.cinema

import com.cinema.data.api.TorrentTrackerPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TorrentTrackerPolicyTest {
    @Test fun preservesInfoHashAndDisplayName() {
        val input = "magnet:?xt=urn:btih:0123456789012345678901234567890123456789&dn=Example"
        val output = TorrentTrackerPolicy.enrich(input)
        assertTrue(output.startsWith(input))
        assertTrue(output.contains("xt=urn:btih:0123456789012345678901234567890123456789"))
        assertTrue(output.contains("dn=Example"))
    }

    @Test fun preservesExistingTrackersAndDoesNotDuplicateThem() {
        val tracker = TorrentTrackerPolicy.fallbackTrackers.first()
        val encoded = java.net.URLEncoder.encode(tracker, "UTF-8")
        val input = "magnet:?xt=urn:btih:0123456789012345678901234567890123456789&tr=$encoded"
        val output = TorrentTrackerPolicy.enrich(input)
        assertTrue(output.contains("tr=$encoded"))
        assertEquals(1, Regex(Regex.escape("tr=$encoded")).findAll(output).count())
    }

    @Test fun leavesNonMagnetInputUnchanged() {
        val input = "https://example.invalid/video.mp4"
        assertEquals(input, TorrentTrackerPolicy.enrich(input))
    }

    @Test fun appendsFallbackTrackers() {
        val output = TorrentTrackerPolicy.enrich("magnet:?xt=urn:btih:0123456789012345678901234567890123456789")
        assertTrue(output.contains("&tr="))
        assertFalse(output.endsWith("&tr="))
    }
}
