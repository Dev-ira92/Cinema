package com.cinema.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinema.data.UserProfile
import com.cinema.data.api.PersonItem
import com.cinema.data.api.TmdbApi
import com.cinema.data.api.ImdbSuggestApi
import com.cinema.data.api.TmdbHit
import com.cinema.data.api.TmdbPersonCredits
import com.cinema.data.api.tmdbImage
import com.cinema.data.api.toMediaItem
import com.cinema.data.api.toMediaItemAs
import com.cinema.data.api.toPersonItem
import com.cinema.data.model.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

// ── Filter model ─────────────────────────────────────────────────────────────

enum class TypeFilter(val label: String) { All("همه"), Movie("فیلم"), Tv("سریال") }

/** Home tabs. */
enum class HomeTab { MOVIES, TV }

/** What a text search looks for: titles (movies or series, by the selected tab) or people. */
enum class SearchScope(val label: String) { Titles("عنوان‌ها"), People("بازیگران و کارگردانان") }

/** Which part of a person's career is listed when the search finds one clear person. */
enum class PersonRole(val label: String) { Acting("بازیگری"), Directing("کارگردانی") }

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
    val collections : List<CollectionCard>  = emptyList(),

    val query       : String                = "",
    val scope       : SearchScope           = SearchScope.Titles,
    val role        : PersonRole            = PersonRole.Acting,
    val filters     : SearchFilters         = SearchFilters(),

    val searching   : Boolean               = false,
    val loadingMore : Boolean               = false,
    val results     : List<MediaItem>       = emptyList(),
    val people      : List<PersonItem>      = emptyList(),
    /** Set when the query is clearly one person's name: results are that person's filmography. */
    val focusPerson : PersonItem?           = null,
    val error       : String?               = null,
    val searched    : Boolean               = false,
    val endReached  : Boolean               = false
)

private data class RailDef(
    val key: String, val title: String, val type: String,
    val list: String? = null, val trending: Boolean = false,
    /** Extra /discover parameters: used by the "picked for you" rows (favourite genres, favourite actor). */
    val discover: Map<String, String>? = null
)

private val MOVIE_RAILS = listOf(
    RailDef("trend",   "پرطرفدار این هفته",       "movie", trending = true),
    RailDef("popular", "محبوب‌ترین فیلم‌ها",      "movie", "popular"),
    RailDef("top",     "۲۵۰ فیلم برتر",           "movie", "top_rated"),
    RailDef("now",     "اکنون در سینماها",        "movie", "now_playing"),
    RailDef("soon",    "به‌زودی",                  "movie", "upcoming")
)

private val TV_RAILS = listOf(
    RailDef("trend",   "پرطرفدار این هفته",       "tv", trending = true),
    RailDef("popular", "محبوب‌ترین سریال‌ها",     "tv", "popular"),
    RailDef("top",     "۲۵۰ سریال برتر",          "tv", "top_rated"),
    RailDef("air",     "در حال پخش",              "tv", "on_the_air")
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
    private var roleOverride: PersonRole? = null
    private var personalMovie: List<RailDef> = emptyList()
    private var personalTv: List<RailDef> = emptyList()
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

    /**
     * Builds the "picked for you" rows from the account page (favourite genres / actor) and shows
     * them above the normal rows. Called whenever the saved profile changes.
     */
    fun refreshPersonal() {
        val favs = UserProfile.favGenres.mapNotNull { n -> ExploreData.genres.firstOrNull { it.en == n } }
        val names = favs.joinToString("، ") { it.fa }
        val movieIds = favs.mapNotNull { it.movieId }.distinct()
        val tvIds = favs.mapNotNull { it.tvId }.distinct()
        val actorId = UserProfile.actorId

        val m = mutableListOf<RailDef>()
        val t = mutableListOf<RailDef>()
        if (movieIds.isNotEmpty())
            m += RailDef("fy_genre", "پیشنهاد برای شما · $names", "movie", discover = mapOf("with_genres" to movieIds.joinToString("|")))
        if (actorId > 0)
            m += RailDef("fy_actor", "فیلم‌های ${UserProfile.actorName}", "movie", discover = mapOf("with_cast" to actorId.toString()))
        if (tvIds.isNotEmpty())
            t += RailDef("fy_genre", "پیشنهاد برای شما · $names", "tv", discover = mapOf("with_genres" to tvIds.joinToString("|")))
        personalMovie = m
        personalTv = t

        // Tabs that are not loaded yet pick the rows up in ensureTab().
        if (HomeTab.MOVIES in loadedTabs) {
            _state.update { s -> s.copy(movieRails = m.map { Rail<MediaItem>(it.key, it.title) } + s.movieRails.filterNot { it.key.startsWith("fy_") }) }
            m.forEach { loadRail(HomeTab.MOVIES, it) }
        }
        if (HomeTab.TV in loadedTabs) {
            _state.update { s -> s.copy(tvRails = t.map { Rail<MediaItem>(it.key, it.title) } + s.tvRails.filterNot { it.key.startsWith("fy_") }) }
            t.forEach { loadRail(HomeTab.TV, it) }
        }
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
        return textActive || !s.filters.isEmpty
    }

    // ── Rails ────────────────────────────────────────────────────────────────

    private fun ensureTab(t: HomeTab) {
        if (!loadedTabs.add(t)) return
        when (t) {
            HomeTab.MOVIES -> {
                val defs = personalMovie + MOVIE_RAILS
                _state.update { it.copy(movieRails = defs.map { d -> Rail(d.key, d.title) }) }
                defs.forEach { loadRail(t, it) }
                loadCollections()
            }
            HomeTab.TV -> {
                val defs = personalTv + TV_RAILS
                _state.update { it.copy(tvRails = defs.map { d -> Rail(d.key, d.title) }) }
                defs.forEach { loadRail(t, it) }
            }
        }
    }

    fun retryRail(t: HomeTab, key: String) {
        when (t) {
            HomeTab.MOVIES -> (personalMovie + MOVIE_RAILS).firstOrNull { it.key == key }?.let {
                markLoading(t, key); loadRail(t, it)
            }
            HomeTab.TV -> (personalTv + TV_RAILS).firstOrNull { it.key == key }?.let {
                markLoading(t, key); loadRail(t, it)
            }
        }
    }

    private fun markLoading(t: HomeTab, key: String) {
        _state.update { s ->
            when (t) {
                HomeTab.MOVIES -> s.copy(movieRails = s.movieRails.map { if (it.key == key) it.copy(loading = true, failed = false) else it })
                HomeTab.TV     -> s.copy(tvRails = s.tvRails.map { if (it.key == key) it.copy(loading = true, failed = false) else it })
            }
        }
    }

    private fun loadRail(t: HomeTab, def: RailDef) {
        viewModelScope.launch {
            val isTv = def.type == "tv"
            val result = runCatching {
                val api = TmdbApi.service
                val page = when {
                    def.discover != null -> api.discover(
                        def.type,
                        mapOf(
                            "language" to lang, "page" to "1", "include_adult" to "false",
                            "sort_by" to "popularity.desc", "vote_count.gte" to "50"
                        ) + def.discover
                    )
                    def.trending -> api.trending(def.type, "week", lang, 1)
                    else -> api.list(def.type, def.list.orEmpty(), lang, 1)
                }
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
        roleOverride = null   // a new query decides the role again from the person's main job
        _state.update { it.copy(query = q) }
        scheduleSearch(delayMs = 400)
    }

    fun clearSearch() = onQueryChanged("")

    fun setScope(scope: SearchScope) {
        if (_state.value.scope == scope) return
        _state.update { it.copy(scope = scope) }
        scheduleSearch(delayMs = 0)
    }

    fun setRole(role: PersonRole) {
        roleOverride = role
        _state.update { it.copy(role = role) }
        scheduleSearch(delayMs = 0)
    }

    /** A person's works for one role: acting = real roles only (no "Self" appearances), directing = Director credits. */
    private fun personWorks(credits: TmdbPersonCredits, role: PersonRole, f: SearchFilters): List<MediaItem> {
        val source = when (role) {
            PersonRole.Acting -> credits.cast.orEmpty().filter { h ->
                val c = h.character.orEmpty().lowercase()
                val talkOrNews = h.genreIds?.any { it == 10767 || it == 10763 } == true
                !talkOrNews && !c.contains("self") && !c.contains("himself") && !c.contains("herself") && !c.contains("host")
            }
            PersonRole.Directing -> credits.crew.orEmpty().filter { it.job.equals("Director", ignoreCase = true) }
        }
        return source
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
            .distinctBy { "${it.mediaType}:${it.id}" }
            .filter { matches(it, f) }
            .sortedByDescending { it.popularity ?: 0.0 }
            .mapNotNull { it.toMediaItem() }
    }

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
                    searching = false, loadingMore = false, results = emptyList(), 
                    people = emptyList(), focusPerson = null, error = null, searched = false, endReached = false
                )
            }
            return
        }
        _state.update {
            it.copy(searching = true, loadingMore = false, results = emptyList(), 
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

        val parsed = parse(raw, s.filters)
        // The selected tab decides the type: Movies tab -> movies only, Series tab -> series only.
        val f = parsed.filters.copy(type = if (tab == HomeTab.TV) TypeFilter.Tv else TypeFilter.Movie)
        val hits: List<TmdbHit>
        var people: List<PersonItem> = emptyList()
        var imdbTitles: List<MediaItem> = emptyList()

        if (parsed.text.isBlank()) {
            hits = discover(f)
            totalPages = if (hits.isEmpty()) page else page + 1  // discover paging is open-ended
        } else if (s.scope == SearchScope.People) {
            // People tab: real person search (name based, paged).
            val res = TmdbApi.service.searchPerson(parsed.text, lang, page)
            totalPages = res.totalPages ?: 1
            val list = res.results.orEmpty().mapNotNull { it.copy(mediaType = "person").toPersonItem() }
            _state.update { cur ->
                cur.copy(
                    people = if (first) list else cur.people + list.filter { n -> cur.people.none { o -> o.id == n.id } },
                    results = emptyList(), focusPerson = null,
                    searching = false, loadingMore = false, searched = true,
                    endReached = page >= totalPages, error = null
                )
            }
            return
        } else {
            // Titles tab: search the selected type in TMDB and, on the first page, IMDb.
            // IMDb autocomplete is supplemental: its failure must never break TMDB search.
            val isTvTab = tab == HomeTab.TV
            val (titleRes, personRes, imdbRes) = coroutineScope {
                val t = async {
                    if (isTvTab) TmdbApi.service.searchTv(parsed.text, lang, page)
                    else TmdbApi.service.searchMovie(parsed.text, lang, page)
                }
                val p = if (first) async { runCatching { TmdbApi.service.searchPerson(parsed.text, lang, 1) }.getOrNull() } else null
                val i = if (first) async {
                    runCatching { ImdbSuggestApi.search(parsed.text) }.getOrDefault(emptyList())
                } else null
                Triple(t.await(), p?.await(), i?.await().orEmpty())
            }
            imdbTitles = imdbRes.filter { it.isTv == isTvTab }
                .filter { f.year == null || it.year.toIntOrNull() == f.year }
            totalPages = titleRes.totalPages ?: 1
            val type = if (isTvTab) "tv" else "movie"
            if (first) {
                people = personRes?.results.orEmpty().mapNotNull { it.copy(mediaType = "person").toPersonItem() }.take(12)
                // One clear person (the typed text is their name): list THEIR works instead of title matches.
                val focus = people.firstOrNull { namesMatch(it.name, parsed.text) }
                if (focus != null) {
                    val role = roleOverride
                        ?: if (focus.department.equals("Directing", ignoreCase = true)) PersonRole.Directing else PersonRole.Acting
                    val credits = TmdbApi.service.personCredits(focus.id, lang)
                    val titles = personWorks(credits, role, f)
                    _state.update {
                        it.copy(
                            results = titles, people = emptyList(), focusPerson = focus, role = role,
                            searching = false, loadingMore = false, searched = true,
                            endReached = true, error = null
                        )
                    }
                    return
                }
            }
            hits = titleRes.results.orEmpty().map { it.copy(mediaType = type) }.filter { matches(it, f) }
        }

        val media = hits.mapNotNull { h ->
            if (h.mediaType == "movie" || h.mediaType == "tv") h.toMediaItem() else null
        }
        // IMDb suggestions do not include all metadata used by advanced filters. Add them only
        // when those filters are not active, and avoid duplicating a TMDB title/year result.
        val imdbExtras = if (first && f.genre == null && f.country == null && f.minRating == 0) {
            imdbTitles.filter { candidate ->
                val candidateTitle = candidate.title.lowercase().filter { it.isLetterOrDigit() }
                media.none { existing ->
                    val existingTitle = existing.title.lowercase().filter { it.isLetterOrDigit() }
                    existingTitle == candidateTitle &&
                        (existing.year.isBlank() || candidate.year.isBlank() || existing.year == candidate.year)
                }
            }.distinctBy { candidate ->
                candidate.title.lowercase().filter { it.isLetterOrDigit() } + "|" + candidate.year
            }
        } else emptyList()
        val firstPageMedia = media + imdbExtras
        _state.update { cur ->
            val merged = if (first) firstPageMedia else cur.results + media.filter { n -> cur.results.none { o -> o.key == n.key } }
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
