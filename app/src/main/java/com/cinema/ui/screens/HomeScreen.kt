package com.cinema.ui.screens

import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.height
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
import com.cinema.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.cinema.data.UserProfile
import com.cinema.data.WatchHistory
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.ServerModeSwitch
import com.cinema.ui.components.GlassPersonCard
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassLevel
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
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText
import com.cinema.viewmodel.ExploreData
import com.cinema.ui.components.CategoryTile
import com.cinema.viewmodel.BrowseKind
import com.cinema.viewmodel.ExploreUiState
import com.cinema.viewmodel.ExploreViewModel
import com.cinema.viewmodel.HomeTab
import com.cinema.viewmodel.PersonRole
import com.cinema.viewmodel.SearchScope
import com.cinema.viewmodel.SearchFilters
import com.cinema.viewmodel.TypeFilter

@Composable
fun HomeScreen(
    onMediaClick      : (MediaItem) -> Unit,
    onPersonClick     : (id: Int, name: String) -> Unit,
    onCollectionClick : (id: Int, name: String) -> Unit,
    onBrowse          : (BrowseKind, Boolean, Int, Int, String) -> Unit = { _, _, _, _, _ -> },
    onSettingsClick   : () -> Unit,
    onAccountClick    : () -> Unit = {},
    onInternalServerClick: () -> Unit = {},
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
    // Rebuild the "picked for you" rows whenever the account page saved something new.
    LaunchedEffect(UserProfile.version) { vm.refreshPersonal() }

    val textActive = state.query.trim().length >= 2
    val searchActive = textActive || !state.filters.isEmpty

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding()
        ) {
            // While searching, the title row goes away so the results get the whole screen.
            if (!searchActive) HomeHeader(onSettingsClick, onAccountClick, onInternalServerClick) else Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GlassSearchBar(
                    query         = state.query,
                    onQueryChange = vm::onQueryChanged,
                    placeholder   = "جستجوی فیلم، سریال، بازیگر یا کارگردان…",
                    loading       = textActive && state.searching,
                    onClear       = vm::clearSearch,
                    modifier      = Modifier.weight(1f)
                )
                run {
                    GlassIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "فیلتر جستجو",
                        selected = !state.filters.isEmpty,
                        visualSize = 48.dp,
                        onClick = { showFilters = true }
                    )
                }
            }

            // What to look for: titles, or people (actors and directors).
            if (textActive) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchScope.values().forEach { sc ->
                        GlassChip(sc.label, state.scope == sc, { vm.setScope(sc) })
                    }
                }
            }

            // The tab decides what is searched (movies / series), so it stays visible; slimmer while searching.
            if (!(textActive && state.scope == SearchScope.People)) GlassSegmentedControl(
                options       = listOf("فیلم", "سریال"),
                selectedIndex = tab.ordinal,
                onSelect      = { tab = HomeTab.values()[it] },
                height        = if (searchActive) 42.dp else 52.dp,
                modifier      = Modifier.padding(
                    start = 16.dp, end = 16.dp,
                    top = if (searchActive) 8.dp else 12.dp, bottom = 8.dp
                )
            )

            Crossfade(
                targetState   = searchActive,
                modifier      = Modifier.weight(1f),
                animationSpec = tween(200),
                label         = "homeContent"
            ) { active ->
                if (active) {
                    ResultsContent(state, vm, onMediaClick, onPersonClick)
                } else {
                    RailsContent(tab, state, vm, onMediaClick, onCollectionClick, onBrowse)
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
private fun HomeHeader(onSettingsClick: () -> Unit, onAccountClick: () -> Unit, onInternalServerClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(
                    Brush.linearGradient(
                        listOf(CinemaPrimary.copy(alpha = 0.30f), CinemaPrimary.copy(alpha = 0.08f))
                    ),
                    CinemaShapes.medium
                )
                .border(1.dp, CinemaPrimary.copy(alpha = 0.42f), CinemaShapes.medium),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.cinema.R.drawable.app_logo),
                contentDescription = "Cinema",
                modifier = Modifier
                    .size(34.dp)
                    .clip(CinemaShapes.small)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Cinema",
                color = CinemaText,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            )
            Text(
                text = if (UserProfile.name.isNotBlank()) "سلام، ${UserProfile.name}" else "امشب چه می‌بینیم؟",
                color = CinemaMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1
            )
        }
        ServerModeSwitch(
            isGlobal = true,
            onGlobalClick = {},
            onInternalClick = onInternalServerClick,
            modifier = Modifier.width(142.dp)
        )
        Spacer(Modifier.width(6.dp))
        GlassIconButton(
            icon = Icons.Rounded.Person,
            contentDescription = "حساب کاربری",
            onClick = onAccountClick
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
    onCollectionClick : (id: Int, name: String) -> Unit,
    onBrowse          : (BrowseKind, Boolean, Int, Int, String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        val isTv = tab == HomeTab.TV
        val rails = if (isTv) state.tvRails else state.movieRails
        val personal = rails.count { it.key.startsWith("fy_") }
        val firstBlock = rails.take(personal + if (isTv) 2 else 2)
        val restBlock = rails.drop(firstBlock.size)
        val top250Title = if (isTv) "۲۵۰ سریال برتر" else "۲۵۰ فیلم برتر"

        // One-tap shortcuts to every full list.
        item(key = "shortcuts") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { GlassChip(top250Title, false, { onBrowse(BrowseKind.TOP250, isTv, 0, 0, top250Title) }) }
                item { GlassChip("دسته‌بندی‌ها", false, { onBrowse(BrowseKind.GENRES, isTv, 0, 0, "دسته‌بندی‌ها") }) }
                if (!isTv) item { GlassChip("کالکشن‌ها", false, { onBrowse(BrowseKind.COLLECTIONS, false, 0, 0, "کالکشن‌ها و مجموعه‌ها") }) }
                item { GlassChip("امتیاز", false, { onBrowse(BrowseKind.RATINGS, isTv, 0, 0, "بر اساس امتیاز") }) }
            }
        }

        // What the user watched lately (from the History page), for a quick way back.
        if (WatchHistory.entries.isNotEmpty()) {
            item(key = "continue") {
                MediaRail(
                    title = "ادامه تماشا",
                    items = WatchHistory.entries.filter { it.item.isTv == isTv }.take(12).map { it.item },
                    loading = false, failed = false, onRetry = {}
                ) { item -> PosterCard(item, onMediaClick) }
            }
        }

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
                    loading = false, failed = false, onRetry = {},
                    onSeeAll = { onBrowse(BrowseKind.COLLECTIONS, false, 0, 0, "کالکشن‌ها و مجموعه‌ها") }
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

        item(key = "genres") {
            val genres = ExploreData.genres.filter { (if (isTv) it.tvId else it.movieId) != null }
            MediaRail(
                title = "دسته‌بندی",
                items = genres, loading = false, failed = false, onRetry = {},
                onSeeAll = { onBrowse(BrowseKind.GENRES, isTv, 0, 0, "دسته‌بندی‌ها") }
            ) { g ->
                CategoryTile(g.fa, "", { onBrowse(BrowseKind.GENRE, isTv, (if (isTv) g.tvId else g.movieId) ?: 0, 0, g.fa) })
            }
        }

        item(key = "ratings") {
            MediaRail(
                title = "بر اساس امتیاز",
                items = listOf(9, 8, 7, 6), loading = false, failed = false, onRetry = {},
                onSeeAll = { onBrowse(BrowseKind.RATINGS, isTv, 0, 0, "بر اساس امتیاز") }
            ) { n ->
                CategoryTile("امتیاز $n+", "از ۱۰", { onBrowse(BrowseKind.RATING, isTv, 0, n, "امتیاز $n+") })
            }
        }

        items(restBlock, key = { "m2-" + it.key }) { rail ->
            MediaRail(
                title = rail.title, items = rail.items,
                loading = rail.loading, failed = rail.failed,
                onRetry = { vm.retryRail(tab, rail.key) },
                onSeeAll = if (rail.key == "top") ({ onBrowse(BrowseKind.TOP250, isTv, 0, 0, top250Title) }) else null
            ) { item -> PosterCard(item, onMediaClick) }
        }
    }
}

// ── Search / filter results ───────────────────────────────────────────────────

@Composable
private fun ResultsContent(
    state         : ExploreUiState,
    vm            : ExploreViewModel,
    onMediaClick  : (MediaItem) -> Unit,
    onPersonClick : (id: Int, name: String) -> Unit
) {
    if (state.scope == SearchScope.People && state.query.trim().length >= 2) {
        Column(Modifier.fillMaxSize()) {
            SearchResultsSummary(
                title = "جستجوی افراد",
                count = state.people.size,
                loading = state.searching,
                detail = "بازیگران، کارگردانان و عوامل تولید"
            )
            MediaGrid(
            list       = state.people,
            itemKey    = { it.id },
            loading    = state.searching || state.loadingMore,
            error      = state.error,
            emptyText  = if (state.searched) "بازیگر یا کارگردانی با این نام پیدا نشد." else "",
            endReached = state.endReached,
            onLoadMore = vm::loadMore,
            onRetry    = vm::retry,
            modifier   = Modifier.weight(1f)
        ) { person ->
            GlassPersonCard(
                name      = person.name,
                subtitle  = localizedDepartment(person.department),
                photoUrl  = person.photoUrl,
                onClick   = { onPersonClick(person.id, person.name) },
                fillWidth = true
            )
        }
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        SearchResultsSummary(
            title = if (state.focusPerson != null) "آثار مرتبط" else "نتایج جستجو",
            count = state.results.size,
            loading = state.searching,
            detail = if (state.focusPerson != null) "فیلم‌ها و سریال‌های این شخص" else "عنوان‌های پیدا شده بر اساس جستجو و فیلترها"
        )
        ActiveFilters(state.filters, vm::setFilters)

        run {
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
                    val focus = state.focusPerson
                    if (focus != null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                GlassPersonCard(
                                    name     = focus.name,
                                    subtitle = localizedDepartment(focus.department),
                                    photoUrl = focus.photoUrl,
                                    onClick  = { onPersonClick(focus.id, focus.name) }
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("آثار ${focus.name}", color = CinemaText, style = MaterialTheme.typography.titleMedium)
                                    Text("${state.results.size} فیلم و سریال", color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PersonRole.values().forEach { r ->
                                            GlassChip(r.label, state.role == r, { vm.setRole(r) })
                                        }
                                    }
                                }
                            }
                        }
                    } else if (state.people.isNotEmpty()) {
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
                }
            ) { item -> PosterCard(item, onMediaClick, showType = true) }
        }
    }
}

@Composable
private fun SearchResultsSummary(
    title: String,
    count: Int,
    loading: Boolean,
    detail: String
) {
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        level = GlassLevel.Subtle,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = CinemaText, style = MaterialTheme.typography.titleSmall)
                Text(detail, color = CinemaHint, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            Text(
                text = if (loading && count == 0) "در حال جستجو…" else "$count مورد",
                color = CinemaPrimary,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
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
        filters.genre?.let { g -> item("genre") { GlassChip(g.fa, true, { onChange(filters.copy(genre = null)) }) } }
        filters.year?.let { y -> item("year") { GlassChip("$y", true, { onChange(filters.copy(year = null)) }) } }
        filters.country?.let { c -> item("country") { GlassChip(c.fa, true, { onChange(filters.copy(country = null)) }) } }
        if (filters.minRating > 0) item("rating") {
            GlassChip("امتیاز ${filters.minRating}+", true, { onChange(filters.copy(minRating = 0)) })
        }
    }
}
