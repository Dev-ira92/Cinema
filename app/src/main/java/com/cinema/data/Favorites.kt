package com.cinema.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cinema.data.model.MediaItem
import org.json.JSONArray
import org.json.JSONObject

/** The user's saved titles ("my list"), newest first. Toggled with the heart on a title's page. */
object Favorites {
    private const val FILE = "favorites"
    private const val KEY = "items"

    var items by mutableStateOf<List<MediaItem>>(emptyList())
        private set

    fun contains(item: MediaItem): Boolean = items.any { it.key == item.key }

    fun load(context: Context) {
        items = runCatching {
            val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return@runCatching emptyList()
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MediaItem(
                    imdbId = o.optString("imdb").ifBlank { null }, tmdbId = o.optString("tmdb").ifBlank { null },
                    title = o.optString("title"), year = o.optString("year"),
                    posterUrl = o.optString("poster").ifBlank { null }, rating = o.optString("rating"),
                    genre = o.optString("genre"), isTv = o.optBoolean("tv")
                )
            }
        }.getOrDefault(emptyList())
    }

    /** Adds the title, or removes it when it is already saved. Returns true when it is saved afterwards. */
    fun toggle(context: Context, item: MediaItem): Boolean {
        val saved = !contains(item)
        items = if (saved) listOf(item) + items else items.filterNot { it.key == item.key }
        persist(context)
        return saved
    }

    /** Removes every saved title from the local library. */
    fun clear(context: Context) {
        items = emptyList()
        persist(context)
    }

    private fun persist(context: Context) {
        runCatching {
            val arr = JSONArray()
            items.forEach { e ->
                arr.put(JSONObject().apply {
                    put("imdb", e.imdbId.orEmpty()); put("tmdb", e.tmdbId.orEmpty()); put("title", e.title)
                    put("year", e.year); put("poster", e.posterUrl.orEmpty()); put("rating", e.rating)
                    put("genre", e.genre); put("tv", e.isTv)
                })
            }
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        }
    }
}
