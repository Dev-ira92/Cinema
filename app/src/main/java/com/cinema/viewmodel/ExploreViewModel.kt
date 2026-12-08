package com.cinema.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinema.data.api.AniListApi
import com.cinema.data.api.PersonItem
import com.cinema.data.api.TmdbApi
import com.cinema.data.api.TmdbHit
import com.cinema.data.api.tmdbImage
import com.cinema.data.api.toMediaItem
import com.cinema.data.api.toMediaItemAs
import com.cinema.data.api.toPersonItem
import com.cinema.data.model.AnimeItem
import com.cinema.data.model.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

// ── Filter model ─────────────────────────────────────────────────────────────

enum class TypeFilter(val label: String) { All("همه"), Movie("فیلم"), Tv("سریال") }

enum class SortMode(val label: String, val movie: String, val tv: String) {
    Popular("محبوب‌ترین", "popularity.desc", "popularity.desc"),
    Rating("بالاترین امتیاز", "vote_average.desc", "vote_average.desc"),
    Newest("جدیدترین", "primary_release_date.desc", "first_air_date.desc")
}

data class GenreDef(val fa: String, val en: String, val movieId: Int?, val tvId: Int?)

data class CountryDef(val code: String, val fa: String, val aliases: List<String>, val language: String)

data class SearchFilters(
    val type      : TypeFilter = TypeFilter.All,
    val genre     : GenreDef?  = null,
    val year      : Int?       = null,
    val country   : CountryDef? = null,
    val minRating : Int        = 0,
    val sort      : SortMode   = SortMode.Popular
) {
    /** True when nothing narrows the search (sort alone does not count). */
    val isEmpty: Boolean
        get() = type == TypeFilter.All && genre == null && year == null && country == null && minRating == 0

    val count: Int
        get() = listOf(type != TypeFilter.All, genre != null, year != null, country != null, minRating > 0).count { it }
}

object ExploreData {
    val genres = listOf(
        GenreDef("اکشن", "Action", 28, 10759),
        GenreDef("ماجراجویی", "Adventure", 12, 10759),
        GenreDef("انیمیشن", "Animation", 16, 16),
        GenreDef("کمدی", "Comedy", 35, 35),
        GenreDef("جنایی", "Crime", 80, 80),
        GenreDef("مستند", "Documentary", 99, 99),
        GenreDef("درام", "Drama", 18, 18),
        GenreDef("خانوادگی", "Family", 10751, 10751),
        GenreDef("فانتزی", "Fantasy", 14, 10765),
        GenreDef("تاریخی", "History", 36, null),
        GenreDef("ترسناک", "Horror", 27, null),
        GenreDef("موسیقی", "Music", 10402, null),
        GenreDef("معمایی", "Mystery", 9648, 9648),
        GenreDef("عاشقانه", "Romance", 10749, null),
        GenreDef("علمی تخیلی", "Sci-Fi", 878, 10765),
        GenreDef("هیجانی", "Thriller", 53, null),
        GenreDef("جنگی", "War", 10752, 10768),
        GenreDef("وسترن", "Western", 37, 37)
    )

    val countries = listOf(
        CountryDef("US", "آمریکا", listOf("آمریکا", "امریکا", "usa", "america"), "en"),
        CountryDef("GB", "انگلیس", listOf("انگلیس", "بریتانیا", "uk", "britain"), "en"),
        CountryDef("FR", "فرانسه", listOf("فرانسه", "france"), "fr"),
        CountryDef("DE", "آلمان", listOf("آلمان", "germany"), "de"),
        CountryDef("IT", "ایتالیا", listOf("ایتالیا", "italy"), "it"),
        CountryDef("ES", "اسپانیا", listOf("اسپانیا", "spain"), "es"),
        CountryDef("JP", "ژاپن", listOf("ژاپن", "japan"), "ja"),
        CountryDef("KR", "کره", listOf("کره", "کره جنوبی", "korea"), "ko"),
        CountryDef("CN", "چین", listOf("چین", "china"), "zh"),
        CountryDef("IN", "هند", listOf("هند", "هندی", "india"), "hi"),
        CountryDef("IR", "ایران", listOf("ایران", "ایرانی", "iran"), "fa"),
        CountryDef("TR", "ترکیه", listOf("ترکیه", "turkey"), "tr"),
        CountryDef("RU", "روسیه", listOf("روسیه", "russia"), "ru"),
        CountryDef("CA", "کانادا", listOf("کانادا", "canada"), "en"),
        CountryDef("AU", "استرالیا", listOf("استرالیا", "australia"), "en"),
        CountryDef("BR", "برزیل", listOf("برزیل", "brazil"), "pt"),
        CountryDef("MX", "مکزیک", listOf("مکزیک", "mexico"), "es"),
        CountryDef("TH", "تایلند", listOf("تایلند", "thailand"), "th"),
        CountryDef("SE", "سوئد", listOf("سوئد", "sweden"), "sv"),
        CountryDef("DK", "دانمارک", listOf("دانمارک", "denmark"), "da")
    )

    val currentYear: Int get() = Calendar.getInstance().get(Calendar.YEAR)

    /** TMDB collection ids shown on the Movies page (name and poster are fetched from TMDB). */
    val collectionIds = listOf(
        1241, 119, 10, 86311, 645, 9485, 87359, 404609,
        263, 328, 2344, 10194, 748, 295, 131635, 84
    )
}

// ── UI state ─────────────────────────────────────────────────────────────────

data class Rail<T>(
    val key    : String,
    val title  : String,
    val items  : List<T> = emptyList(),
    val loading: Boolean = true,
    val failed : Boolean = false
)

data class CollectionCard(val id: Int, val name: String, val posterUrl: String?)

data class ExploreUiState(
    val movieRails  : List<Rail<MediaItem>> = emptyList(),
    val tvRails     : List<Rail<MediaItem>> = emptyList(),
    val animeRails  : List<Rail<AnimeItem>> = emptyList(),
    val collections : List<CollectionCard>  = emptyList(),

    val query       : String                = "",
    val filters     : SearchFilters         = SearchFilters(),

    val searching   : Boolean               = false,
    val loadingMore : Boolean               = false,
    val results     : List<MediaItem>       = emptyList(),
    val animeResults: List<AnimeItem>       = emptyList(),
    val people      : List<PersonItem>      = emptyList(),
    /** Set when the query is clearly one person's name: results are that person's filmography. */
    val focusPerson : PersonItem?           = null,
    val error       : String?               = null,
    val searched    : Boolean               = false,
    val endReached  : Boolean               = false
)

private data class RailDef(
    val key: String, val title: String, val type: String,
    val list: String? = null, val trending: Boolean = false
)

private data class AnimeRailDef(val key: String, val title: String, val sort: String, val status: String? = null)

private val MOVIE_RAILS = listOf(
    RailDef("trend",   "پرطرفدار این هفته",       "movie", trending = true),
    RailDef("popular", "محبوب‌ترین فیلم‌ها",      "movie", "popular"),
    RailDef("top",     "برترین فیلم‌های تاریخ",   "movie", "top_rated"),
    RailDef("now",     "اکنون در سینماها",        "movie", "now_playing"),
    RailDef("soon",    "به‌زودی",                  "movie", "upcoming")
)

private val TV_RAILS = listOf(
    RailDef("trend",   "پرطرفدار این هفته",       "tv", trending = true),
    RailDef("popular", "محبوب‌ترین سریال‌ها",     "tv", "popular"),
    RailDef("top",     "برترین سریال‌های تاریخ",  "tv", "top_rated"),
    RailDef("air",     "در حال پخش",              "tv", "on_the_air")
)

private val ANIME_RAILS = listOf(
    AnimeRailDef("trend",   "پرطرفدار این روزها", "TRENDING_DESC"),
    AnimeRailDef("popular", "محبوب‌ترین انیمه‌ها", "POPULARITY_DESC"),
    AnimeRailDef("top",     "برترین امتیاز",       "SCORE_DESC"),
    AnimeRailDef("air",     "در حال پخش",          "POPULARITY_DESC", "RELEASING")
)

// ── ViewModel ────────────────────────────────────────────────────────────────

class ExploreViewModel : ViewModel() {

    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    private var lang = "en-US"
    private var tab = HomeTab.MOVIES
    private var started = false
    private val loadedTabs = mutableSetOf<HomeTab>()
    private var searchJob: Job? = null
    private var page = 1
    private var totalPages = 1

    /** Call once from the screen with the saved content language. Reloads if the language changed. */
    fun start(language: String) {
        if (started && language == lang) return
        val changed = started
        started = true
        lang = language
        if (changed) {
            loadedTabs.clear()
            _state.update { ExploreUiState(query = it.query, filters = it.filters) }
        }
        ensureTab(tab)
        if (changed && isActive()) scheduleSearch(delayMs = 0)
    }

    fun setTab(newTab: HomeTab) {
        if (tab == newTab) return
        tab = newTab
        ensureTab(newTab)
        if (isActive()) scheduleSearch(delayMs = 0)
    }

    private fun isActive(): Boolean {
        val s = _state.value
        val textActive = s.query.trim().length >= 2
        return if (tab == HomeTab.ANIME) textActive else textActive || !s.filters.isEmpty
    }

    // ── Rails ────────────────────────────────────────────────────────────────

    private fun ensureTab(t: HomeTab) {
        if (!loadedTabs.add(t)) return
        when (t) {
            HomeTab.MOVIES -> {
                _state.update { it.copy(movieRails = MOVIE_RAILS.map { d -> Rail(d.key, d.title) }) }
                MOVIE_RAILS.forEach { loadRail(t, it) }
                loadCollections()
            }
            HomeTab.TV -> {
                _state.update { it.copy(tvRails = TV_RAILS.map { d -> Rail(d.key, d.title) }) }
                TV_RAILS.forEach { loadRail(t, it) }
            }
            HomeTab.ANIME -> {
                _state.update { it.copy(animeRails = ANIME_RAILS.map { d -> Rail(d.key, d.title) }) }
                ANIME_RAILS.forEach { loadAnimeRail(it) }
            }
        }
    }

    fun retryRail(t: HomeTab, key: String) {
        when (t) {
            HomeTab.MOVIES -> MOVIE_RAILS.firstOrNull { it.key == key }?.let {
                markLoading(t, key); loadRail(t, it)
            }
            HomeTab.TV -> TV_RAILS.firstOrNull { it.key == key }?.let {
                markLoading(t, key); loadRail(t, it)
            }
            HomeTab.ANIME -> ANIME_RAILS.firstOrNull { it.key == key }?.let {
                markLoading(t, key); loadAnimeRail(it)
            }
        }
    }

    private fun markLoading(t: HomeTab, key: String) {
        _state.update { s ->
            when (t) {
                HomeTab.MOVIES -> s.copy(movieRails = s.movieRails.map { if (it.key == key) it.copy(loading = true, failed = false) else it })
                HomeTab.TV     -> s.copy(tvRails = s.tvRails.map { if (it.key == key) it.copy(loading = true, failed = false) else it })
                HomeTab.ANIME  -> s.copy(animeRails = s.animeRails.map { if (it.key == key) it.copy(loading = true, failed = false) else it })
            }
        }
    }

    private fun loadRail(t: HomeTab, def: RailDef) {
        viewModelScope.launch {
            val isTv = def.type == "tv"
            val result = runCatching {
                val api = TmdbApi.service
                val page = if (def.trending) api.trending(def.type, "week", lang, 1)
                           else api.list(def.type, def.list.orEmpty(), lang, 1)
                page.results.orEmpty()
                    .mapNotNull { it.toMediaItemAs(isTv) }
                    .filter { it.posterUrl != null }
                    .take(20)
            }
            if (result.exceptionOrNull() is CancellationException) return@launch
            _state.update { s ->
                fun upd(list: List<Rail<MediaItem>>) = list.map {
                    if (it.key == def.key) it.copy(
                        items = result.getOrDefault(emptyList()),
                        loading = false,
                        failed = result.isFailure
                    ) else it
                }
                if (t == HomeTab.MOVIES) s.copy(movieRails = upd(s.movieRails)) else s.copy(tvRails = upd(s.tvRails))
            }
        }
    }

    private fun loadAnimeRail(def: AnimeRailDef) {
        viewModelScope.launch {
            val result = runCatching { AniListApi.browse(def.sort, def.status) }
            if (result.exceptionOrNull() is CancellationException) return@launch
            _state.update { s ->
                s.copy(animeRails = s.animeRails.map {
                    if (it.key == def.key) it.copy(
                        items = result.getOrDefault(emptyList()),
                        loading = false,
                        failed = result.isFailure
                    ) else it
                })
            }
        }
    }

    private fun loadCollections() {
        viewModelScope.launch {
            val cards = ExploreData.collectionIds.map { id ->
                async {
                    runCatching {
                        val c = TmdbApi.service.collection(id, lang)
                        CollectionCard(id, c.name.orEmpty(), tmdbImage(c.posterPath, "w342"))
                    }.getOrNull()
                }
            }.awaitAll().filterNotNull().filter { it.name.isNotBlank() }
            _state.update { it.copy(collections = cards) }
        }
    }

    // ── Search & filters ─────────────────────────────────────────────────────

    fun onQueryChanged(q: String) {
        _state.update { it.copy(query = q) }
        scheduleSearch(delayMs = 400)
    }

    fun clearSearch() = onQueryChanged("")

    fun setFilters(filters: SearchFilters) {
        _state.update { it.copy(filters = filters) }
        scheduleSearch(delayMs = 0)
    }

    fun clearFilters() = setFilters(SearchFilters())

    fun retry() = scheduleSearch(delayMs = 0)

    private fun scheduleSearch(delayMs: Long) {
        searchJob?.cancel()
        if (!isActive()) {
            _state.update {
                it.copy(
                    searching = false, loadingMore = false, results = emptyList(), animeResults = emptyList(),
                    people = emptyList(), focusPerson = null, error = null, searched = false, endReached = false
                )
            }
            return
        }
        _state.update {
            it.copy(searching = true, loadingMore = false, results = emptyList(), animeResults = emptyList(),
                people = emptyList(), focusPerson = null, error = null, searched = false, endReached = false)
        }
        page = 1
        totalPages = 1
        searchJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            try {
                fetchPage(first = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(searching = false, error = "اتصال برقرار نشد. اینترنت را بررسی کنید.", searched = true) }
            }
        }
    }

    /** Called by the grid when the user nears the end of the results. */
    fun loadMore() {
        val s = _state.value
        if (!isActive() || s.searching || s.loadingMore || s.endReached || s.error != null || !s.searched) return
        page += 1
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            try {
                fetchPage(first = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                page -= 1
                _state.update { it.copy(loadingMore = false) }
            }
        }
    }

    private suspend fun fetchPage(first: Boolean) {
        val s = _state.value
        val raw = s.query.trim()

        // Anime tab: plain AniList title search.
        if (tab == HomeTab.ANIME) {
            val items = AniListApi.search(raw, page)
            _state.update {
                it.copy(
                    animeResults = if (first) items else it.animeResults + items.filter { n -> it.animeResults.none { o -> o.anilistId == n.anilistId } },
                    searching = false, loadingMore = false, searched = true, endReached = items.size < 24
                )
            }
            return
        }

        val parsed = parse(raw, s.filters)
        // The selected tab decides the type: Movies tab -> movies only, Series tab -> series only.
        val f = parsed.filters.copy(type = if (tab == HomeTab.TV) TypeFilter.Tv else TypeFilter.Movie)
        val hits: List<TmdbHit>
        var people: List<PersonItem> = emptyList()

        if (parsed.text.isBlank()) {
            hits = discover(f)
            totalPages = if (hits.isEmpty()) page else page + 1  // discover paging is open-ended
        } else {
            val res = TmdbApi.service.searchMulti(parsed.text, lang, page, false)
            totalPages = res.totalPages ?: 1
            val all = res.results.orEmpty()
            if (first) people = all.mapNotNull { it.toPersonItem() }.take(12)

            // The query is a person's name (TMDB ranks that person first): show only THEIR works,
            // not unrelated titles that happen to contain the same words.
            val top = all.firstOrNull()
            if (first && top?.mediaType == "person") {
                val focus = people.firstOrNull { it.id == top.id }
                if (focus != null && namesMatch(focus.name, parsed.text)) {
                    val credits = TmdbApi.service.personCredits(focus.id, lang)
                    val titles = (credits.cast.orEmpty() + credits.crew.orEmpty())
                        .filter { it.mediaType == "movie" || it.mediaType == "tv" }
                        .distinctBy { "${it.mediaType}:${it.id}" }
                        .filter { matches(it, f) }
                        .sortedByDescending { it.popularity ?: 0.0 }
                        .mapNotNull { it.toMediaItem() }
                    _state.update {
                        it.copy(
                            results = titles, people = emptyList(), focusPerson = focus,
                            searching = false, loadingMore = false, searched = true,
                            endReached = true, error = null
                        )
                    }
                    return
                }
            }
            hits = all.filter { it.mediaType == "movie" || it.mediaType == "tv" }.filter { matches(it, f) }
        }

        val media = hits.mapNotNull { h ->
            if (h.mediaType == "movie" || h.mediaType == "tv") h.toMediaItem() else null
        }
        _state.update { cur ->
            val merged = if (first) media else cur.results + media.filter { n -> cur.results.none { o -> o.key == n.key } }
            cur.copy(
                results = merged,
                people = if (first) people else cur.people,
                searching = false, loadingMore = false, searched = true,
                endReached = page >= totalPages,
                error = null
            )
        }
    }

    private suspend fun discover(f: SearchFilters): List<TmdbHit> {
        val types = when (f.type) {
            TypeFilter.Movie -> listOf("movie")
            TypeFilter.Tv    -> listOf("tv")
            TypeFilter.All   -> listOf("movie", "tv")
        }
        val lists = types.mapNotNull { type ->
            val isTv = type == "tv"
            val genreId = f.genre?.let { if (isTv) it.tvId else it.movieId }
            if (f.genre != null && genreId == null) return@mapNotNull null  // genre does not exist for this type

            val p = mutableMapOf(
                "language" to lang,
                "page" to page.toString(),
                "include_adult" to "false",
                "sort_by" to (if (isTv) f.sort.tv else f.sort.movie),
                "vote_count.gte" to (if (f.sort == SortMode.Rating || f.minRating > 0) "300" else "20")
            )
            if (genreId != null) p["with_genres"] = genreId.toString()
            if (f.year != null) p[if (isTv) "first_air_date_year" else "primary_release_year"] = f.year.toString()
            if (f.country != null) p["with_origin_country"] = f.country.code
            if (f.minRating > 0) p["vote_average.gte"] = f.minRating.toString()
            if (f.sort == SortMode.Newest) {
                // do not list unreleased titles first
                p[if (isTv) "first_air_date.lte" else "primary_release_date.lte"] = today()
            }
            TmdbApi.service.discover(type, p).results.orEmpty().map { it.copy(mediaType = type) }
        }
        // Interleave so "all" shows both movies and series.
        val out = mutableListOf<TmdbHit>()
        val max = lists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until max) lists.forEach { l -> l.getOrNull(i)?.let { out += it } }
        return out
    }

    /** True when the typed text is (part of) the person's full name, in either direction. */
    private fun namesMatch(personName: String, text: String): Boolean {
        val a = normalize(personName).trim()
        val b = normalize(text).trim()
        if (a.isEmpty() || b.length < 3) return false
        return a == b || a.contains(b) || b.contains(a)
    }

    private fun today(): String {
        val c = Calendar.getInstance()
        return "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    /** Client-side filtering for text searches (TMDB search/multi has no filter parameters). */
    private fun matches(h: TmdbHit, f: SearchFilters): Boolean {
        val isTv = h.mediaType == "tv"
        if (f.type == TypeFilter.Movie && isTv) return false
        if (f.type == TypeFilter.Tv && !isTv) return false
        if (f.year != null) {
            val y = (if (isTv) h.firstAirDate else h.releaseDate).orEmpty().take(4)
            if (y != f.year.toString()) return false
        }
        if (f.genre != null) {
            val id = if (isTv) f.genre.tvId else f.genre.movieId
            if (id == null || h.genreIds?.contains(id) != true) return false
        }
        if (f.minRating > 0 && (h.voteAverage ?: 0.0) < f.minRating) return false
        if (f.country != null) {
            val byCountry = h.originCountry?.contains(f.country.code) == true
            val byLang = h.originalLanguage == f.country.language
            if (!byCountry && !byLang) return false
        }
        return true
    }

    // ── Smart query parsing: "اکشن 2019 کره" → genre + year + country ────────

    private data class Parsed(val text: String, val filters: SearchFilters)

    private fun normalize(s: String): String =
        s.replace('ي', 'ی').replace('ك', 'ک')
            .map { c ->
                when (c) {
                    in '۰'..'۹' -> '0' + (c - '۰')
                    in '٠'..'٩' -> '0' + (c - '٠')
                    else -> c
                }
            }.joinToString("")
            .lowercase()

    private fun parse(raw: String, manual: SearchFilters): Parsed {
        var text = " " + normalize(raw).replace(Regex("\\s+"), " ").trim() + " "
        var f = manual

        if (f.year == null) {
            Regex("\\s((?:19|20)\\d{2})\\s").find(text)?.let { m ->
                val y = m.groupValues[1].toInt()
                if (y in 1900..(ExploreData.currentYear + 1)) {
                    f = f.copy(year = y)
                    text = text.replaceFirst(m.value, " ")
                }
            }
        }
        if (f.genre == null) {
            val candidates = ExploreData.genres.flatMap { g ->
                listOf(normalize(g.fa) to g, normalize(g.en) to g)
            }.sortedByDescending { it.first.length }
            for ((alias, g) in candidates) {
                if (text.contains(" $alias ")) {
                    f = f.copy(genre = g)
                    text = text.replaceFirst(" $alias ", " ")
                    break
                }
            }
        }
        if (f.country == null) {
            val candidates = ExploreData.countries.flatMap { c -> c.aliases.map { normalize(it) to c } }
                .sortedByDescending { it.first.length }
            for ((alias, c) in candidates) {
                if (text.contains(" $alias ")) {
                    f = f.copy(country = c)
                    text = text.replaceFirst(" $alias ", " ")
                    break
                }
            }
        }
        // Keep the user's original spelling for the title part.
        val cleaned = text.trim()
        return Parsed(if (cleaned.isEmpty()) "" else cleaned, f)
    }
}
