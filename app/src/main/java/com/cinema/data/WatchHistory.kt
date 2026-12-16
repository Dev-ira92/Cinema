package com.cinema.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cinema.data.model.MediaItem
import org.json.JSONArray
import org.json.JSONObject

/** One watched title: [label] is the movie title or "Series S1E3". */
data class HistoryEntry(val item: MediaItem, val label: String, val watchedAt: Long)

/** Everything the user pressed play on, newest first (kept on the device, max 100 entries). */
object WatchHistory {
    private const val FILE = "watch_history"
    private const val KEY = "entries"
    private const val MAX = 100

    var entries by mutableStateOf<List<HistoryEntry>>(emptyList())
        private set

    fun load(context: Context) {
        entries = runCatching {
            val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return@runCatching emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HistoryEntry(
                    item = MediaItem(
                        imdbId = o.optString("imdb").ifBlank { null },
                        tmdbId = o.optString("tmdb").ifBlank { null },
                        title = o.optString("title"),
                        year = o.optString("year"),
                        posterUrl = o.optString("poster").ifBlank { null },
                        rating = o.optString("rating"),
                        genre = o.optString("genre"),
                        isTv = o.optBoolean("tv")
                    ),
                    label = o.optString("label"),
                    watchedAt = o.optLong("at")
                )
            }
        }.getOrDefault(emptyList())
    }

    /** Called when playback starts. A title appears once; watching it again moves it to the top. */
    fun record(context: Context, item: MediaItem, label: String) {
        val e = HistoryEntry(item, label, System.currentTimeMillis())
        entries = (listOf(e) + entries.filterNot { it.item.key == item.key }).take(MAX)
        save(context)
    }

    fun clear(context: Context) {
        entries = emptyList()
        save(context)
    }

    private fun save(context: Context) {
        runCatching {
            val arr = JSONArray()
            entries.forEach { e ->
                arr.put(JSONObject().apply {
                    put("imdb", e.item.imdbId.orEmpty()); put("tmdb", e.item.tmdbId.orEmpty())
                    put("title", e.item.title); put("year", e.item.year)
                    put("poster", e.item.posterUrl.orEmpty()); put("rating", e.item.rating)
                    put("genre", e.item.genre); put("tv", e.item.isTv)
                    put("label", e.label); put("at", e.watchedAt)
                })
            }
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        }
    }
}
