package com.cinema.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinema.data.AppPrefs
import com.cinema.data.model.AnimeItem
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.AnimeCard
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassPersonCard
import com.cinema.ui.components.GlassPosterCard
import com.cinema.ui.components.GlassPrimaryGradient
import com.cinema.ui.components.GlassSearchBar
import com.cinema.ui.components.GlassSectionHeader
import com.cinema.ui.components.GlassSegmentedControl
import com.cinema.ui.components.GlassSelectedBorder
import com.cinema.ui.components.MediaGrid
import com.cinema.ui.components.MediaRail
import com.cinema.ui.components.PosterCard
import com.cinema.ui.components.SearchFilterSheet
import com.cinema.ui.components.localizedDepartment
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText
import com.cinema.viewmodel.ExploreData
import com.cinema.viewmodel.ExploreUiState
import com.cinema.viewmodel.ExploreViewModel
import com.cinema.viewmodel.HomeTab
import com.cinema.viewmodel.SearchFilters
import com.cinema.viewmodel.TypeFilter

@Composable
fun HomeScreen(
    onMediaClick      : (MediaItem) -> Unit,
    onAnimeClick      : (AnimeItem) -> Unit,
    onPersonClick     : (id: Int, name: String) -> Unit,
    onCollectionClick : (id: Int, name: String) -> Unit,
    onSettingsClick   : () -> Unit,
    vm                : ExploreViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(HomeTab.MOVIES) }
    var showFilters by rememberSaveable { mutableStateOf(false) }

    // (Re)start on resume so a changed content language in Settings is applied when coming back.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.start(AppPrefs.contentLang(context))
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(tab) { vm.setTab(tab) }

    val isAnime = tab == HomeTab.ANIME
    val textActive = state.query.trim().length >= 2
    val searchActive = if (isAnime) textActive else textActive || !state.filters.isEmpty

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding()
        ) {
            HomeHeader(onSettingsClick)

            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GlassSearchBar(
                    query         = state.query,
                    onQueryChange = vm::onQueryChanged,
                    placeholder   = if (isAnime) "جستجوی انیمه…" else "فیلم، سریال، بازیگر، ژانر، سال، کشور…",
                    loading       = textActive && state.searching,
                    onClear       = vm::clearSearch,
                    modifier      = Modifier.weight(1f)
                )
                if (!isAnime) {
                    GlassIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "فیلتر جستجو",
                        selected = !state.filters.isEmpty,
                        visualSize = 48.dp,
                        onClick = { showFilters = true }
                    )
                }
            }

            GlassSegmentedControl(
                options       = listOf("فیلم", "سریال", "انیمه"),
                selectedIndex = tab.ordinal,
                onSelect      = { tab = HomeTab.values()[it] },
                modifier      = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
            )

            Crossfade(
                targetState   = searchActive,
                modifier      = Modifier.weight(1f),
                animationSpec = tween(200),
                label         = "homeContent"
            ) { active ->
                if (active) {
                    ResultsContent(state, vm, isAnime, onMediaClick, onAnimeClick, onPersonClick)
                } else {
                    RailsContent(tab, state, vm, onMediaClick, onAnimeClick, onCollectionClick)
                }
            }
        }
    }

    if (showFilters) {
        SearchFilterSheet(
            filters = state.filters,
            onChange = vm::setFilters,
            onDismiss = { showFilters = false }
        )
    }
}

// ── Header ────────────────────────────────────────────────────────────────────

@Composable
private fun HomeHeader(onSettingsClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(GlassPrimaryGradient, CinemaShapes.small)
                .border(0.8.dp, GlassSelectedBorder, CinemaShapes.small),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Movie, contentDescription = null, tint = CinemaOnPrimary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "Cinema",
            color = CinemaText,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp
            ),
            modifier = Modifier.weight(1f)
        )
        GlassIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "تنظیمات",
            onClick = onSettingsClick
        )
    }
}

// ── Curated rails (trending, popular, top rated, collections…) ───────────────

@Composable
private fun RailsContent(
    tab               : HomeTab,
    state             : ExploreUiState,
    vm                : ExploreViewModel,
    onMediaClick      : (MediaItem) -> Unit,
    onAnimeClick      : (AnimeItem) -> Unit,
    onCollectionClick : (id: Int, name: String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        when (tab) {
            HomeTab.ANIME -> {
                items(state.animeRails, key = { "a-" + it.key }) { rail ->
                    MediaRail(
                        title = rail.title, items = rail.items,
                        loading = rail.loading, failed = rail.failed,
                        onRetry = { vm.retryRail(HomeTab.ANIME, rail.key) }
                    ) { anime -> AnimeCard(anime, onAnimeClick) }
                }
            }
            else -> {
                val isTv = tab == HomeTab.TV
                val rails = if (isTv) state.tvRails else state.movieRails

                item(key = "genres") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ExploreData.genres) { g ->
                            GlassChip(
                                label = g.fa,
                                selected = false,
                                onClick = {
                                    vm.setFilters(
                                        SearchFilters(
                                            type = if (isTv) TypeFilter.Tv else TypeFilter.Movie,
                                            genre = g
                                        )
                                    )
                                }
                            )
                        }
                    }
                }

                val firstBlock = if (isTv) rails else rails.take(2)
                items(firstBlock, key = { "m-" + it.key }) { rail ->
                    MediaRail(
                        title = rail.title, items = rail.items,
                        loading = rail.loading, failed = rail.failed,
                        onRetry = { vm.retryRail(tab, rail.key) }
                    ) { item -> PosterCard(item, onMediaClick) }
                }

                if (!isTv && state.collections.isNotEmpty()) {
                    item(key = "collections") {
                        MediaRail(
                            title = "کالکشن‌ها و مجموعه‌های معروف",
                            items = state.collections,
                            loading = false, failed = false, onRetry = {}
                        ) { c ->
                            GlassPosterCard(
                                title = c.name,
                                posterUrl = c.posterUrl,
                                subtitle = "مجموعه",
                                rating = "",
                                onClick = { onCollectionClick(c.id, c.name) }
                            )
                        }
                    }
                }

                if (!isTv) {
                    items(rails.drop(2), key = { "m2-" + it.key }) { rail ->
                        MediaRail(
                            title = rail.title, items = rail.items,
                            loading = rail.loading, failed = rail.failed,
                            onRetry = { vm.retryRail(tab, rail.key) }
                        ) { item -> PosterCard(item, onMediaClick) }
                    }
                }
            }
        }
    }
}

// ── Search / filter results ───────────────────────────────────────────────────

@Composable
private fun ResultsContent(
    state         : ExploreUiState,
    vm            : ExploreViewModel,
    isAnime       : Boolean,
    onMediaClick  : (MediaItem) -> Unit,
    onAnimeClick  : (AnimeItem) -> Unit,
    onPersonClick : (id: Int, name: String) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        if (!isAnime) ActiveFilters(state.filters, vm::setFilters)

        if (isAnime) {
            MediaGrid(
                list       = state.animeResults,
                itemKey    = { it.key },
                loading    = state.searching || state.loadingMore,
                error      = state.error,
                emptyText  = if (state.searched) "انیمه‌ای پیدا نشد." else "",
                endReached = state.endReached,
                onLoadMore = vm::loadMore,
                onRetry    = vm::retry,
                modifier   = Modifier.weight(1f)
            ) { anime -> AnimeCard(anime, onAnimeClick) }
        } else {
            MediaGrid(
                list       = state.results,
                itemKey    = { it.key },
                loading    = state.searching || state.loadingMore,
                error      = state.error,
                emptyText  = if (state.searched) "نتیجه‌ای پیدا نشد. فیلترها را تغییر دهید." else "",
                endReached = state.endReached,
                onLoadMore = vm::loadMore,
                onRetry    = vm::retry,
                modifier   = Modifier.weight(1f),
                header     = {
                    if (state.people.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassSectionHeader("بازیگران و عوامل")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(state.people) { person ->
                                        GlassPersonCard(
                                            name     = person.name,
                                            subtitle = localizedDepartment(person.department),
                                            photoUrl = person.photoUrl,
                                            onClick  = { onPersonClick(person.id, person.name) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.results.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { GlassSectionHeader("فیلم و سریال") }
                    }
                }
            ) { item -> PosterCard(item, onMediaClick, showType = true) }
        }
    }
}

/** Removable chips showing the filters that are currently narrowing the results. */
@Composable
private fun ActiveFilters(filters: SearchFilters, onChange: (SearchFilters) -> Unit) {
    if (filters.isEmpty) return
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (filters.type != TypeFilter.All) item("type") {
            GlassChip(filters.type.label, true, { onChange(filters.copy(type = TypeFilter.All)) })
        }
        filters.genre?.let { g -> item("genre") { GlassChip(g.fa, true, { onChange(filters.copy(genre = null)) }) } }
        filters.year?.let { y -> item("year") { GlassChip("$y", true, { onChange(filters.copy(year = null)) }) } }
        filters.country?.let { c -> item("country") { GlassChip(c.fa, true, { onChange(filters.copy(country = null)) }) } }
        if (filters.minRating > 0) item("rating") {
            GlassChip("امتیاز ${filters.minRating}+", true, { onChange(filters.copy(minRating = 0)) })
        }
    }
}
