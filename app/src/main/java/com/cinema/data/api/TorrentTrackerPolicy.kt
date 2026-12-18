package com.cinema.data.api

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Adds fallback public trackers to a magnet without removing its original trackers. */
object TorrentTrackerPolicy {
    /**
     * Fallback announce endpoints. Availability is not guaranteed; DHT/PEX and the
     * trackers already embedded by the result provider remain available as well.
     */
    val fallbackTrackers: List<String> = listOf(
        "udp://open.demonii.com:1337/announce",
        "udp://tracker.opentrackr.org:1337/announce",
        "udp://tracker.openbittorrent.com:80/announce",
        "udp://p4p.arenabg.com:1337/announce",
        "udp://tracker.torrent.eu.org:451/announce",
        "udp://zer0day.ch:1337/announce",
        "udp://open.stealth.si:80/announce",
        "udp://exodus.desync.com:6969/announce",
        "udp://tracker.therarbg.to:6969/announce",
        "udp://tracker.qu.ax:6969/announce",
        "udp://tracker.skynetcloud.site:6969/announce",
        "udp://tracker.tryhackx.org:6969/announce",
        "udp://tracker.dler.org:6969/announce",
        "udp://tracker2.dler.org:80/announce",
        "udp://explodie.org:6969/announce",
        "udp://tracker.bittor.pw:1337/announce",
        "udp://tracker.ducks.party:1984/announce",
        "udp://tracker.nyaa.vc:6969/announce",
        "udp://tracker.corpscorp.online:80/announce",
        "https://ht.therarbg.to/announce",
        "https://open.tracker.cl:1337/announce",
        "udp://tracker-udp.gbitt.info:80/announce"
    ).distinct()

    /**
     * Preserves the info-hash, display name, parameters and all existing `tr` values.
     * Trackers are appended only when absent. Invalid/non-magnet input is returned unchanged.
     */
    fun enrich(magnet: String): String {
        val trimmed = magnet.trim()
        if (!trimmed.startsWith("magnet:?", ignoreCase = true)) return magnet

        val query = trimmed.substringAfter('?', "")
        if (query.isBlank()) return magnet
        val existing = query.split('&').mapNotNull { part ->
            if (!part.startsWith("tr=", ignoreCase = true)) return@mapNotNull null
            runCatching { URLDecoder.decode(part.substringAfter('='), StandardCharsets.UTF_8.name()) }.getOrNull()
        }.toMutableSet()

        val additions = fallbackTrackers.filter { tracker ->
            isValidTracker(tracker) && existing.add(tracker)
        }
        if (additions.isEmpty()) return magnet

        val suffix = additions.joinToString("") { tracker ->
            "&tr=" + URLEncoder.encode(tracker, StandardCharsets.UTF_8.name()).replace("+", "%20")
        }
        return trimmed + suffix
    }

    private fun isValidTracker(value: String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme in setOf("udp", "http", "https") && !uri.host.isNullOrBlank()
    }.getOrDefault(false)
}
