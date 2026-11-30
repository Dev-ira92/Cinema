package com.cinema.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cinema.data.AppPrefs
import com.cinema.data.api.Server2
import com.cinema.data.model.AnimeItem
import com.cinema.data.model.MediaItem
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaSurface
import com.cinema.ui.theme.CinemaText
import com.cinema.viewmodel.Genres
import com.cinema.viewmodel.HomeTab
import com.cinema.viewmodel.HomeViewModel

private const val MAX_FILTER_PAGES = 30

@Composable
fun HomeScreen(
    onMediaClick : (MediaItem) -> Unit,
    onAnimeClick : (AnimeItem) -> Unit,
    onPersonClick: (id: Int, name: String) -> Unit,
    vm           : HomeViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val searchActive = state.query.trim().length >= 2

    var showKeyDialog by remember { mutableStateOf(false) }

    if (showKeyDialog) {
        TmdbKeyDialog(
            current   = AppPrefs.tmdbKey(context),
            onDismiss = { showKeyDialog = false },
            onSave    = { key ->
                AppPrefs.setTmdbKey(context, key)
                showKeyDialog = false
                vm.onQueryChanged(state.query)
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBackground)
            .systemBarsPadding()
    ) {
        // ── Header ───────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text     = "Cinema",
                color    = CinemaText,
                style    = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showKeyDialog = true }) {
                Icon(Icons.Default.Settings, contentDescription = "TMDB key", tint = CinemaMuted)
            }
        }

        // ── Search box ───────────────────────────────────────────────────
        OutlinedTextField(
            value         = state.query,
            onValueChange = vm::onQueryChanged,
            singleLine    = true,
            placeholder   = {
                Text(
                    if (state.tab == HomeTab.ANIME) "جستجوی انیمه…"
                    else "جستجوی فیلم، سریال…",
                    color = CinemaHint
                )
            },
            leadingIcon  = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (state.query.isNotEmpty()) {
                { IconButton(onClick = vm::clearSearch) {
                    Icon(Icons.Default.Close, contentDescription = "پاک کردن")
                }}
            } else null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor          = CinemaText,
                unfocusedTextColor        = CinemaText,
                focusedBorderColor        = CinemaPrimary,
                unfocusedBorderColor      = CinemaHint,
                cursorColor               = CinemaPrimary,
                focusedLeadingIconColor   = CinemaMuted,
                unfocusedLeadingIconColor = CinemaMuted,
                focusedTrailingIconColor  = CinemaMuted,
                unfocusedTrailingIconColor = CinemaMuted
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        if (searchActive) {
            // ── Search results ───────────────────────────────────────────
            if (state.tab == HomeTab.ANIME) {
                // Anime search results
                val animeRes = state.animeResults
                AnimeGrid(
                    list       = animeRes,
                    loading    = state.searching,
                    error      = state.searchError,
                    emptyText  = "",
                    onLoadMore = null,
                    onRetry    = null,
                    onClick    = onAnimeClick
                )
            } else {
                // Movies / TV search results
                if (state.people.isNotEmpty()) {
                    Text(
                        text     = "افراد",
                        color    = CinemaText,
                        style    = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp)
                    )
                    androidx.compose.foundation.lazy.LazyRow(
                        contentPadding       = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        lazyItems(state.people) { person ->
                            PersonAvatar(
                                photoUrl = person.photoUrl,
                                name     = person.name,
                                subtitle = person.department,
                                onClick  = { onPersonClick(person.id, person.name) }
                            )
                        }
                    }
                }
                PosterGrid(
                    list       = state.results,
                    loadKey    = state.results.size,
                    loading    = state.searching,
                    error      = state.searchError,
                    emptyText  = "",
                    onLoadMore = null,
                    onRetry    = null,
                    onClick    = onMediaClick
                )
            }
        } else {
            // ── Tabs ─────────────────────────────────────────────────────
            TabRow(
                selectedTabIndex = state.tab.ordinal,
                containerColor   = Color.Transparent,
                contentColor     = CinemaPrimaryLight
            ) {
                Tab(
                    selected = state.tab == HomeTab.MOVIES,
                    onClick  = { vm.selectTab(HomeTab.MOVIES) },
                    text     = { Text("فیلم") }
                )
                Tab(
                    selected = state.tab == HomeTab.TV,
                    onClick  = { vm.selectTab(HomeTab.TV) },
                    text     = { Text("سریال") }
                )
                Tab(
                    selected = state.tab == HomeTab.ANIME,
                    onClick  = { vm.selectTab(HomeTab.ANIME) },
                    text     = { Text("انیمه") }
                )
            }

            if (state.tab == HomeTab.ANIME) {
                // ── Anime feed ───────────────────────────────────────────
                key(HomeTab.ANIME) {
                    AnimeGrid(
                        list       = state.anime.items,
                        loading    = state.anime.loading,
                        error      = state.anime.error,
                        emptyText  = "در حال بارگذاری…",
                        onLoadMore = { vm.loadMoreAnime() },
                        onRetry    = { vm.loadMoreAnime() },
                        onClick    = onAnimeClick
                    )
                }
            } else {
                // ── Movies / TV feed ─────────────────────────────────────
                val feed = if (state.tab == HomeTab.MOVIES) state.movies else state.tv

                GenreRow(selected = state.genre, onSelect = vm::selectGenre)

                val chip = Genres.all.firstOrNull { it.label == state.genre }
                val shown = remember(feed.items, chip) {
                    if (chip == null) feed.items
                    else feed.items.filter { media ->
                        val g = media.genre.lowercase()
                        chip.keys.any { g.contains(it) }
                    }
                }

                key(state.tab, state.genre) {
                    PosterGrid(
                        list       = shown,
                        loadKey    = feed.items.size,
                        loading    = feed.loading,
                        error      = feed.error,
                        emptyText  = if (chip == null) "چیزی برای نمایش نیست."
                                     else "عنوانی در این ژانر یافت نشد.",
                        onLoadMore = {
                            if (chip == null || feed.page < MAX_FILTER_PAGES) vm.loadNext(state.tab)
                        },
                        onRetry    = { vm.loadNext(state.tab) },
                        onClick    = onMediaClick
                    )
                }
            }
        }
    }
}

// ── Anime grid ────────────────────────────────────────────────────────────────

@Composable
internal fun AnimeGrid(
    list      : List<AnimeItem>,
    loading   : Boolean,
    error     : String?,
    emptyText : String,
    onLoadMore: (() -> Unit)?,
    onRetry   : (() -> Unit)?,
    onClick   : (AnimeItem) -> Unit
) {
    val gridState = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 6
        }
    }
    if (onLoadMore != null) {
        LaunchedEffect(nearEnd, list.size) { if (nearEnd) onLoadMore() }
    }

    LazyVerticalGrid(
        state                = gridState,
        columns              = GridCells.Adaptive(110.dp),
        contentPadding       = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement  = Arrangement.spacedBy(14.dp),
        modifier             = Modifier.fillMaxSize()
    ) {
        items(list, key = { it.key }) { anime ->
            AnimeCard(anime = anime, onClick = onClick)
        }
        if (loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) {
                    CircularProgressIndicator(color = CinemaPrimary)
                }
            }
        }
        if (error != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth().padding(16.dp), Alignment.CenterHorizontally) {
                    Text(error, color = CinemaRed, textAlign = TextAlign.Center)
                    if (onRetry != null) TextButton(onClick = onRetry) { Text("تلاش مجدد") }
                }
            }
        }
        if (!loading && error == null && list.isEmpty() && emptyText.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(emptyText, color = CinemaMuted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp))
            }
        }
    }
}

@Composable
private fun AnimeCard(anime: AnimeItem, onClick: (AnimeItem) -> Unit) {
    Column(modifier = Modifier.clickable { onClick(anime) }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(CinemaCard)
        ) {
            if (anime.posterUrl != null) {
                AsyncImage(
                    model              = anime.posterUrl,
                    contentDescription = anime.title,
                    contentScale       = ContentScale.Crop,
                    modifier           = Modifier.fillMaxSize()
                )
            } else {
                Text(anime.title.take(1), color = CinemaMuted,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.align(Alignment.Center))
            }
        }
        Text(anime.title, color = CinemaText,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp))
        if (anime.subtitleLine.isNotEmpty()) {
            Text(anime.subtitleLine, color = CinemaMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ── Movies / TV grid ──────────────────────────────────────────────────────────

@Composable
internal fun PosterGrid(
    list      : List<MediaItem>,
    loadKey   : Int,
    loading   : Boolean,
    error     : String?,
    emptyText : String,
    onLoadMore: (() -> Unit)?,
    onRetry   : (() -> Unit)?,
    onClick   : (MediaItem) -> Unit
) {
    val gridState = rememberLazyGridState()
    val nearEnd by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 6
        }
    }
    if (onLoadMore != null) {
        LaunchedEffect(nearEnd, list.size, loadKey) { if (nearEnd) onLoadMore() }
    }

    LazyVerticalGrid(
        state                = gridState,
        columns              = GridCells.Adaptive(110.dp),
        contentPadding       = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement  = Arrangement.spacedBy(14.dp),
        modifier             = Modifier.fillMaxSize()
    ) {
        items(list, key = { it.key }) { item ->
            PosterCard(item = item, onClick = onClick)
        }
        if (loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) {
                    CircularProgressIndicator(color = CinemaPrimary)
                }
            }
        }
        if (error != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.fillMaxWidth().padding(16.dp), Alignment.CenterHorizontally) {
                    Text(error, color = CinemaRed, textAlign = TextAlign.Center)
                    if (onRetry != null) TextButton(onClick = onRetry) { Text("تلاش مجدد") }
                }
            }
        }
        if (!loading && error == null && list.isEmpty() && emptyText.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(emptyText, color = CinemaMuted, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp))
            }
        }
    }
}

@Composable
internal fun PosterCard(item: MediaItem, onClick: (MediaItem) -> Unit) {
    Column(modifier = Modifier.clickable { onClick(item) }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(CinemaCard)
        ) {
            if (item.posterUrl != null) {
                AsyncImage(
                    model              = item.posterUrl,
                    contentDescription = item.title,
                    contentScale       = ContentScale.Crop,
                    modifier           = Modifier.fillMaxSize()
                )
            } else {
                Text(item.title.take(1), color = CinemaMuted,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.align(Alignment.Center))
            }
        }
        Text(item.title, color = CinemaText,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp))
        if (item.subtitleLine.isNotEmpty()) {
            Text(item.subtitleLine, color = CinemaMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun PersonAvatar(
    photoUrl: String?,
    name    : String,
    subtitle: String,
    onClick : () -> Unit
) {
    Column(
        modifier            = Modifier.width(84.dp).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(CinemaCard)
        ) {
            if (photoUrl != null) {
                AsyncImage(model = photoUrl, contentDescription = name,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Text(name.take(1), color = CinemaMuted, modifier = Modifier.align(Alignment.Center))
            }
        }
        Text(name, color = CinemaText, style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp))
        if (subtitle.isNotBlank()) {
            Text(subtitle, color = CinemaHint, style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GenreRow(selected: String?, onSelect: (String?) -> Unit) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GenreChipItem("همه", selected == null) { onSelect(null) }
        Genres.all.forEach { genre ->
            GenreChipItem(genre.label, selected == genre.label) { onSelect(genre.label) }
        }
    }
}

@Composable
private fun GenreChipItem(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick  = onClick,
        label    = { Text(label) },
        colors   = FilterChipDefaults.filterChipColors(
            labelColor              = CinemaMuted,
            selectedContainerColor  = CinemaPrimary,
            selectedLabelColor      = CinemaText
        )
    )
}

@Composable
private fun TmdbKeyDialog(
    current  : String,
    onDismiss: () -> Unit,
    onSave   : (String) -> Unit
) {
    var text by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest  = onDismiss,
        containerColor    = CinemaSurface,
        titleContentColor = CinemaText,
        textContentColor  = CinemaMuted,
        title  = { Text("کلید TMDB") },
        text   = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "کلید رایگان TMDB را وارد کنید (themoviedb.org → Settings → API). " +
                    "ممکن است در بعضی کشورها به VPN نیاز داشته باشد.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value         = text,
                    onValueChange = { text = it.trim() },
                    singleLine    = true,
                    placeholder   = { Text("API key", color = CinemaHint) },
                    colors        = OutlinedTextFieldDefaults.colors(
                        focusedTextColor      = CinemaText,
                        unfocusedTextColor    = CinemaText,
                        focusedBorderColor    = CinemaPrimary,
                        unfocusedBorderColor  = CinemaHint,
                        cursorColor           = CinemaPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("ذخیره") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}
