package com.cinema.data.ai

import com.cinema.data.api.TorrentOption
import java.util.Locale

/**
 * On-device decision engine for torrent metadata. It performs no network calls,
 * uses no API key, and does not claim to be a generative language model.
 */
data class CinemaTorrentAdvice(
    val ranked: List<TorrentOption>,
    val recommended: TorrentOption?,
    val explanation: String,
    val removedDuplicates: Int
)

object CinemaOfflineIntelligence {
    fun analyze(options: List<TorrentOption>): CinemaTorrentAdvice {
        if (options.isEmpty()) return CinemaTorrentAdvice(emptyList(), null, "هنوز نتیجه‌ای برای تحلیل وجود ندارد.", 0)

        val unique = LinkedHashMap<String, TorrentOption>()
        options.forEach { option ->
            val key = identityKey(option)
            val old = unique[key]
            if (old == null || score(option) > score(old)) unique[key] = option
        }

        val ranked = unique.values.sortedWith(
            compareByDescending<TorrentOption> { score(it) }
                .thenByDescending { it.seeds }
                .thenBy { it.sizeBytes.takeIf { size -> size > 0L } ?: Long.MAX_VALUE }
        )
        val best = ranked.firstOrNull()
        val reasons = buildList {
            best?.let { item ->
                add(qualityLabel(item))
                add(if (item.seeds > 0) "${item.seeds} سید برای دسترس‌پذیری بهتر" else "تعداد سید مشخص نیست")
                add(if (item.sizeBytes > 0L) "حجم ${item.size}" else "حجم فایل مشخص نیست")
                if (item.hdr.isNotBlank()) add(item.hdr)
                if (item.codec != "نامشخص") add(item.codec)
            }
        }
        val duplicates = (options.size - unique.size).coerceAtLeast(0)
        val explanation = buildString {
            append("پیشنهاد محلی بر اساس کیفیت، تعداد سید، حجم و مشخصات فایل")
            if (reasons.isNotEmpty()) append(": ").append(reasons.joinToString(" · "))
            if (duplicates > 0) append("؛ ").append(duplicates).append(" نتیجه تکراری کنار گذاشته شد")
        }
        return CinemaTorrentAdvice(ranked, best, explanation, duplicates)
    }

    fun matchesFacet(option: TorrentOption, facet: String): Boolean = when (facet) {
        "همه" -> true
        "4K" -> option.resolution == "2160p"
        "1080p" -> option.resolution == "1080p"
        "720p" -> option.resolution == "720p"
        "SD" -> option.resolution in setOf("480p", "360p", "پایین")
        "HDR" -> option.hdr.isNotBlank()
        "HEVC" -> option.codec.equals("HEVC", ignoreCase = true)
        else -> true
    }

    private fun score(option: TorrentOption): Int {
        var value = option.score.coerceIn(0, 100)
        value += when {
            option.seeds >= 100 -> 12
            option.seeds >= 30 -> 9
            option.seeds >= 10 -> 6
            option.seeds >= 3 -> 3
            option.seeds > 0 -> 1
            else -> -12
        }
        if (option.leechers > 0 && option.seeds > 0) {
            val ratio = option.leechers.toDouble() / option.seeds.coerceAtLeast(1)
            if (ratio > 5.0) value -= 7 else if (ratio > 2.0) value -= 3
        }
        if (option.sizeBytes <= 0L) value -= 3
        else if (option.sizeBytes > 45L * 1024L * 1024L * 1024L) value -= 4
        if (option.warnings.any { it.contains("پرده‌ای") }) value -= 25
        if (option.warnings.any { it.contains("غیرمعمول") }) value -= 5
        return value.coerceIn(0, 120)
    }

    private fun identityKey(option: TorrentOption): String {
        val sourceTitle = option.title.ifBlank { option.magnet }
        val normalized = sourceTitle.lowercase(Locale.ROOT)
            .replace(Regex("\\b(2160p|1080p|720p|480p|360p|4k|uhd|hdr10?\\+?|hevc|x26[45]|h\\.?26[45]|av1|web[- .]?dl|webrip|bluray|brrip|aac|dts|proper|repack)\\b"), " ")
            .replace(Regex("-[a-z0-9][a-z0-9._-]{1,24}$"), " ")
            .replace(Regex("[^\\p{L}\\p{N}]"), "")
        if (normalized.length < 4) {
            val hash = Regex("(?i)btih:([a-f0-9]{32,40})").find(option.magnet)?.groupValues?.getOrNull(1)
            return "hash:${hash?.lowercase(Locale.ROOT) ?: sourceTitle.hashCode()}"
        }
        val sizeBucket = if (option.sizeBytes > 0L) option.sizeBytes / (256L * 1024L * 1024L) else 0L
        return "release:$normalized|${option.resolution}|${option.codec}|${option.hdr}|$sizeBucket"
    }

    private fun qualityLabel(option: TorrentOption): String = when (option.resolution) {
        "2160p" -> "کیفیت 4K"
        "1440p" -> "کیفیت 1440p"
        "1080p" -> "کیفیت Full HD"
        "720p" -> "کیفیت HD"
        "480p", "360p", "پایین" -> "کیفیت SD/پایین"
        else -> "کیفیت نامشخص"
    }
}
