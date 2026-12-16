package com.cinema.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinema.data.api.TmdbApi
import com.cinema.data.api.TmdbHit
import com.cinema.data.api.tmdbImage
import com.cinema.data.api.toMediaItem
import com.cinema.data.model.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The full lists behind the "see all" buttons of the home screen. */
enum class BrowseKind { TOP250, GENRE, RATING, GENRES, RATINGS, COLLECTIONS }

data class BrowseUiState(
    val items: List<MediaItem> = emptyList(),
    val collections: List<CollectionCard> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val endReached: Boolean = false
)

class BrowseViewModel : ViewModel() {
    private val _state = MutableStateFlow(BrowseUiState())
    val state: StateFlow<BrowseUiState> = _state.asStateFlow()

    private var kind = BrowseKind.TOP250
    private var isTv = false
    private var id = 0
    private var min = 0
    private var lang = "en-US"
    private var page = 0
    private var started = false
    private var busy = false

    fun start(kind: BrowseKind, isTv: Boolean, id: Int, min: Int, lang: String) {
        if (started) return
        started = true
        this.kind = kind; this.isTv = isTv; this.id = id; this.min = min; this.lang = lang
        // Tile pages (genres / ratings) need no network.
        if (kind == BrowseKind.GENRES || kind == BrowseKind.RATINGS) {
            _state.update { it.copy(loading = false, endReached = true) }
            return
        }
        if (kind == BrowseKind.COLLECTIONS) { loadCollections(); return }
        loadMore()
    }

    fun retry() {
        page = 0
        _state.value = BrowseUiState()
        loadMore()
    }

    fun loadMore() {
        val s = _state.value
        if (busy || s.endReached || (s.error != null && s.items.isNotEmpty())) return
        busy = true
        page += 1
        _state.update { it.copy(loading = it.items.isEmpty(), loadingMore = it.items.isNotEmpty(), error = null) }
        viewModelScope.launch {
            try {
                val type = if (isTv) "tv" else "movie"
                val res = fetch(type, page)
                val media = res.results.orEmpty().map { it.copy(mediaType = type) }
                    .mapNotNull { it.toMediaItem() }
                    .filter { it.posterUrl != null }
                val total = res.totalPages ?: 1
                _state.update { cur ->
                    var merged = cur.items + media.filter { n -> cur.items.none { o -> o.key == n.key } }
                    if (kind == BrowseKind.TOP250) merged = merged.take(250)
                    val done = page >= total || media.isEmpty() ||
                        (kind == BrowseKind.TOP250 && (merged.size >= 250 || page >= 13))
                    cur.copy(items = merged, loading = false, loadingMore = false, endReached = done)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                page -= 1
                _state.update { it.copy(loading = false, loadingMore = false, error = "اتصال برقرار نشد. اینترنت را بررسی کنید.") }
            } finally {
                busy = false
            }
        }
    }

    private suspend fun fetch(type: String, p: Int) = when (kind) {
        BrowseKind.TOP250 -> TmdbApi.service.list(type, "top_rated", lang, p)
        BrowseKind.GENRE -> TmdbApi.service.discover(
            type, base(p) + mapOf("sort_by" to "popularity.desc", "vote_count.gte" to "50", "with_genres" to id.toString())
        )
        else -> TmdbApi.service.discover(
            type, base(p) + mapOf(
                "sort_by" to "popularity.desc", "vote_count.gte" to "300",
                "vote_average.gte" to min.toString(), "vote_average.lte" to "%.2f".format(min + 0.99)
            )
        )
    }

    private fun base(p: Int) = mapOf("language" to lang, "page" to p.toString(), "include_adult" to "false")

    private fun loadCollections() {
        viewModelScope.launch {
            val cards = ExploreData.collectionIds.map { cid ->
                async {
                    runCatching {
                        val c = TmdbApi.service.collection(cid, lang)
                        CollectionCard(cid, c.name.orEmpty(), tmdbImage(c.posterPath, "w342"))
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().filter { it.name.isNotBlank() }
            _state.update { it.copy(collections = cards, loading = false, endReached = true) }
        }
    }
}
