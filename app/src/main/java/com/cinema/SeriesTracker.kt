package com.cinema.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cinema.data.model.MediaItem
import org.json.JSONArray
import org.json.JSONObject

/** Locally persisted TV-show follow list and the latest aired episode snapshot. */
data class TrackedSeries(
    val item: MediaItem,
    val lastSeenSeason: Int = 0,
    val lastSeenEpisode: Int = 0,
    val latestSeason: Int = 0,
    val latestEpisode: Int = 0,
    val latestName: String = "",
    val latestAirDate: String = ""
) {
    val hasNewEpisode: Boolean
        get() = latestSeason > 0 && (latestSeason > lastSeenSeason ||
            (latestSeason == lastSeenSeason && latestEpisode > lastSeenEpisode))
}

object SeriesTracker {
    private const val FILE = "series_tracker"
    private const val KEY = "followed"

    var items by mutableStateOf<List<TrackedSeries>>(emptyList())
        private set

    fun load(context: Context) {
        items = runCatching {
            val raw = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
                ?: return@runCatching emptyList()
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val o = array.optJSONObject(index) ?: return@mapNotNull null
                val tmdb = o.optString("tmdb").ifBlank { null }
                val imdb = o.optString("imdb").ifBlank { null }
                val title = o.optString("title")
                if (tmdb.isNullOrBlank() && imdb.isNullOrBlank()) return@mapNotNull null
                TrackedSeries(
                    item = MediaItem(
                        imdbId = imdb, tmdbId = tmdb, title = title,
                        year = o.optString("year"), posterUrl = o.optString("poster").ifBlank { null },
                        rating = o.optString("rating"), genre = o.optString("genre"), isTv = true
                    ),
                    lastSeenSeason = o.optInt("seenSeason"),
                    lastSeenEpisode = o.optInt("seenEpisode"),
                    latestSeason = o.optInt("latestSeason"),
                    latestEpisode = o.optInt("latestEpisode"),
                    latestName = o.optString("latestName"),
                    latestAirDate = o.optString("latestAirDate")
                )
            }
        }.getOrDefault(emptyList())
    }

    fun find(item: MediaItem): TrackedSeries? = items.firstOrNull { it.item.key == item.key }
    fun isFollowing(item: MediaItem): Boolean = find(item) != null

    /** Start following and use the latest currently aired episode as the initial baseline. */
    fun follow(
        context: Context, item: MediaItem,
        latestSeason: Int = 0, latestEpisode: Int = 0,
        latestName: String = "", latestAirDate: String = ""
    ) {
        if (!item.isTv) return
        val record = TrackedSeries(
            item = item,
            lastSeenSeason = latestSeason,
            lastSeenEpisode = latestEpisode,
            latestSeason = latestSeason,
            latestEpisode = latestEpisode,
            latestName = latestName,
            latestAirDate = latestAirDate
        )
        items = listOf(record) + items.filterNot { it.item.key == item.key }
        persist(context)
    }

    fun unfollow(context: Context, item: MediaItem) {
        items = items.filterNot { it.item.key == item.key }
        persist(context)
    }

    /** Update the newest aired episode without moving the user's seen marker. */
    fun updateLatest(
        context: Context, item: MediaItem, season: Int, episode: Int,
        name: String, airDate: String
    ) {
        val current = find(item) ?: return
        if (season <= 0 || episode <= 0) return
        val newer = season > current.latestSeason ||
            (season == current.latestSeason && episode > current.latestEpisode)
        if (!newer && current.latestSeason > 0) return
        items = items.map {
            if (it.item.key == item.key) it.copy(
                latestSeason = season, latestEpisode = episode,
                latestName = name, latestAirDate = airDate
            ) else it
        }
        persist(context)
    }

    /** Mark the latest episode as seen after the user opens the followed show. */
    fun markCaughtUp(context: Context, item: MediaItem) {
        val current = find(item) ?: return
        items = items.map {
            if (it.item.key == item.key) it.copy(
                lastSeenSeason = it.latestSeason,
                lastSeenEpisode = it.latestEpisode
            ) else it
        }
        persist(context)
    }

    private fun persist(context: Context) {
        runCatching {
            val array = JSONArray()
            items.forEach { entry ->
                val item = entry.item
                array.put(JSONObject().apply {
                    put("imdb", item.imdbId.orEmpty()); put("tmdb", item.tmdbId.orEmpty())
                    put("title", item.title); put("year", item.year)
                    put("poster", item.posterUrl.orEmpty()); put("rating", item.rating)
                    put("genre", item.genre); put("seenSeason", entry.lastSeenSeason)
                    put("seenEpisode", entry.lastSeenEpisode); put("latestSeason", entry.latestSeason)
                    put("latestEpisode", entry.latestEpisode); put("latestName", entry.latestName)
                    put("latestAirDate", entry.latestAirDate)
                })
            }
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putString(KEY, array.toString()).apply()
        }
    }
}
