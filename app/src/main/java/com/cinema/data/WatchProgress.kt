package com.cinema.data

import android.content.Context
import org.json.JSONObject

/**
 * Where the user stopped in each film or episode, so playing it again continues from there.
 * Keyed by the address the player was opened with. At most 200 entries are kept.
 */
object WatchProgress {
    private const val FILE = "watch_progress"
    private const val KEY = "map"
    private const val MIN_RESUME_MS = 30_000L      // earlier than this: just start over
    private const val END_MARGIN_MS = 90_000L      // this close to the end: counts as finished

    private fun read(context: Context): JSONObject = runCatching {
        JSONObject(context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: "{}")
    }.getOrDefault(JSONObject())

    /** The position to continue from, or null when there is nothing worth resuming. */
    fun resumePosition(context: Context, url: String): Long? {
        val v = read(context).optString(url).ifBlank { return null }.split("|")
        val pos = v.getOrNull(0)?.toLongOrNull() ?: return null
        val dur = v.getOrNull(1)?.toLongOrNull() ?: 0L
        if (pos < MIN_RESUME_MS) return null
        if (dur > 0 && pos > dur - END_MARGIN_MS) return null
        return pos
    }

    fun save(context: Context, url: String, positionMs: Long, durationMs: Long) {
        if (url.isBlank() || positionMs <= 0) return
        runCatching {
            val map = read(context)
            val finished = durationMs > 0 && positionMs > durationMs - END_MARGIN_MS
            if (finished) map.remove(url) else map.put(url, "$positionMs|$durationMs|${System.currentTimeMillis()}")
            // Keep the newest 200.
            if (map.length() > 200) {
                val oldest = map.keys().asSequence()
                    .map { it to (map.optString(it).split("|").getOrNull(2)?.toLongOrNull() ?: 0L) }
                    .sortedBy { it.second }.take(map.length() - 200).map { it.first }.toList()
                oldest.forEach { map.remove(it) }
            }
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, map.toString()).apply()
        }
    }
}
