package com.cinema.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinema.data.model.AnimeItem
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.AnimeCard
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassPersonCard
import com.cinema.ui.components.GlassPrimaryGradient
import com.cinema.ui.components.GlassSearchBar
import com.cinema.ui.components.GlassSectionHeader
import com.cinema.ui.components.GlassSegmentedControl
import com.cinema.ui.components.GlassSelectedBorder
import com.cinema.ui.components.MediaGrid
import com.cinema.ui.components.PosterCard
import com.cinema.ui.components.localizedDepartment
import com.cinema.ui.components.localizedGenre
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText
import com.cinema.viewmodel.Genres
import com.cinema.viewmodel.HomeTab
import com.cinema.viewmodel.HomeUiState
import com.cinema.viewmodel.HomeViewModel

private const val MAX_FILTER_PAGES = 30

@Composable
fun HomeScreen(
    onMediaClick    : (MediaItem) -> Unit,
    onAnimeClick    : (AnimeItem) -> Unit,
    onPersonClick   : (id: Int, name: String) -> Unit,
    onSettingsClick : () -> Unit,
    vm              : HomeViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val searchActive = state.query.trim().length >= 2

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding()
        ) {
            HomeHeader(onSettingsClick)

            GlassSearchBar(
                query         = state.query,
                onQueryChange = vm::onQueryChanged,
                placeholder   = if (state.tab == HomeTab.ANIME) "جستجوی انیمه…"
                                else "جستجوی فیلم، سریال، بازیگر…",
                loading       = searchActive && state.searching,
                onClear       = vm::clearSearch,
                modifier      = Modifier.padding(horizontal = 16.dp)
            )

            AnimatedVisibility(
                visible = !searchActive,
                enter   = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit    = fadeOut(tween(120)) + shrinkVertically(tween(180))
            ) {
                GlassSegmentedControl(
                    options       = listOf("فیلم", "سریال", "انیمه"),
                    selectedIndex = state.tab.ordinal,
                    onSelect      = { vm.selectTab(HomeTab.values()[it]) },
                    modifier      = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                )
            }

            Crossfade(
                targetState   = searchActive,
                modifier      = Modifier.weight(1f),
                animationSpec = tween(200),
                label         = "homeContent"
            ) { active ->
                if (active) {
                    SearchContent(state, vm, onMediaClick, onAnimeClick, onPersonClick)
                } else {
                    FeedContent(state, vm, onMediaClick, onAnimeClick)
                }
            }
        }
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

// ── Feed (movies / series / anime) ────────────────────────────────────────────

@Composable
private fun FeedContent(
    state        : HomeUiState,
    vm           : HomeViewModel,
    onMediaClick : (MediaItem) -> Unit,
    onAnimeClick : (AnimeItem) -> Unit
) {
    if (state.tab == HomeTab.ANIME) {
        key(HomeTab.ANIME) {
            MediaGrid(
                list       = state.anime.items,
                itemKey    = { it.key },
                loading    = state.anime.loading || (state.anime.page == 0 && state.anime.error == null),
                error      = state.anime.error,
                emptyText  = "انیمه‌ای برای نمایش نیست.",
                endReached = state.anime.endReached,
                onLoadMore = { vm.loadMoreAnime() },
                onRetry    = { vm.loadMoreAnime() }
            ) { anime -> AnimeCard(anime, onAnimeClick) }
        }
    } else {
        val feed = if (state.tab == HomeTab.MOVIES) state.movies else state.tv
        val chip = Genres.all.firstOrNull { it.label == state.genre }
        val shown = remember(feed.items, chip) {
            if (chip == null) feed.items
            else feed.items.filter { media ->
                val g = media.genre.lowercase()
                chip.keys.any { g.contains(it) }
            }
        }

        Column(Modifier.fillMaxSize()) {
            GenreRow(selected = state.genre, onSelect = vm::selectGenre)

            key(state.tab, state.genre) {
                MediaGrid(
                    list       = shown,
                    itemKey    = { it.key },
                    loading    = feed.loading || (feed.page == 0 && feed.error == null),
                    error      = feed.error,
                    emptyText  = if (chip == null) "چیزی برای نمایش نیست."
                                 else "عنوانی در این ژانر یافت نشد.",
                    endReached = feed.endReached,
                    loadKey    = feed.items.size,
                    onLoadMore = {
                        if (chip == null || feed.page < MAX_FILTER_PAGES)
                            vm.loadNext(state.tab)
                    },
                    onRetry    = { vm.loadNext(state.tab) },
                    modifier   = Modifier.weight(1f)
                ) { item -> PosterCard(item, onMediaClick) }
            }
        }
    }
}

// ── Search results ────────────────────────────────────────────────────────────

@Composable
private fun SearchContent(
    state         : HomeUiState,
    vm            : HomeViewModel,
    onMediaClick  : (MediaItem) -> Unit,
    onAnimeClick  : (AnimeItem) -> Unit,
    onPersonClick : (id: Int, name: String) -> Unit
) {
    // The ViewModel reports "nothing found" through the same message field as real errors.
    // Show the first as an empty state and only the second as an error with Retry.
    val message  = state.searchError
    val notFound = message?.contains("یافت نشد") == true
    val error    = if (notFound) null else message
    val empty    = if (notFound) message.orEmpty() else ""
    val retry    = { vm.onQueryChanged(state.query) }

    if (state.tab == HomeTab.ANIME) {
        MediaGrid(
            list      = state.animeResults,
            itemKey   = { it.key },
            loading   = state.searching,
            error     = error,
            emptyText = empty,
            onRetry   = retry,
            header    = {
                if (state.animeResults.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { GlassSectionHeader("نتایج انیمه") }
                }
            }
        ) { anime -> AnimeCard(anime, onAnimeClick) }
    } else {
        MediaGrid(
            list      = state.results,
            itemKey   = { it.key },
            loading   = state.searching,
            error     = error,
            emptyText = empty,
            onRetry   = retry,
            header    = {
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

// ── Genre filter ──────────────────────────────────────────────────────────────

@Composable
private fun GenreRow(selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding        = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "all") {
            GlassChip(label = "همه", selected = selected == null, onClick = { onSelect(null) })
        }
        items(Genres.all, key = { it.label }) { genre ->
            GlassChip(
                label    = localizedGenre(genre.label),
                selected = selected == genre.label,
                onClick  = { onSelect(genre.label) }
            )
        }
    }
}
