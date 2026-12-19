package com.cinema.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinema.data.internal.InternalMedia
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassPosterCard
import com.cinema.ui.components.GlassSearchBar
import com.cinema.ui.components.GlassSegmentedControl
import com.cinema.ui.components.MediaGrid
import com.cinema.ui.components.ServerModeSwitch
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaText
import com.cinema.viewmodel.InternalServerViewModel
import kotlinx.coroutines.delay

@Composable
fun InternalServerScreen(
    onGlobalClick: () -> Unit,
    onLibraryClick: () -> Unit = {},
    onMediaClick: (InternalMedia) -> Unit,
    vm: InternalServerViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var searchInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { vm.start() }
    LaunchedEffect(state.isSeries) { searchInput = "" }
    LaunchedEffect(searchInput) {
        delay(450)
        vm.setQuery(searchInput)
        vm.searchNow(searchInput)
    }

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(com.cinema.R.drawable.app_logo),
                    contentDescription = "Cinema",
                    modifier = Modifier.size(38.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Cinema", color = CinemaText, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black))
                    Text("Internal Server", color = CinemaMuted, style = MaterialTheme.typography.labelMedium)
                }
                GlassIconButton(Icons.Rounded.FavoriteBorder, "کتابخانه داخلی", onLibraryClick)
            }
            ServerModeSwitch(
                isGlobal = false,
                onGlobalClick = onGlobalClick,
                onInternalClick = {},
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(10.dp))
            GlassSegmentedControl(
                options = listOf("فیلم‌ها", "سریال‌ها"),
                selectedIndex = if (state.isSeries) 1 else 0,
                onSelect = { vm.setTab(it == 1) },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(10.dp))
            GlassSearchBar(
                query = searchInput,
                onQueryChange = { searchInput = it },
                placeholder = "جستجو در سرور داخلی…",
                loading = state.loading && searchInput.trim().length >= 2,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
            MediaGrid(
                list = state.items,
                itemKey = { it.cacheKey },
                loading = state.loading || state.loadingMore,
                error = state.error,
                emptyText = if (searchInput.trim().length >= 2) "نتیجه‌ای پیدا نشد." else "محتوایی برای نمایش وجود ندارد.",
                endReached = state.endReached,
                onLoadMore = { if (searchInput.trim().length < 2) vm.load() },
                onRetry = vm::retry,
                modifier = Modifier.weight(1f),
                header = {
                    if (searchInput.trim().length < 2) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                if (state.isSeries) "مجموعه سریال‌های سرور داخلی" else "مجموعه فیلم‌های سرور داخلی",
                                color = CinemaMuted,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            ) { item ->
                val subtitle = listOf(item.year.takeIf { it > 0 }?.toString().orEmpty(), item.genreLine)
                    .filter { it.isNotBlank() }.joinToString(" · ")
                GlassPosterCard(
                    title = item.title,
                    posterUrl = item.image.takeIf { it.startsWith("http") },
                    subtitle = subtitle,
                    rating = if (item.rating > 0) String.format("%.1f", item.rating) else "",
                    typeLabel = if (item.isSeries) "سریال" else "فیلم",
                    onClick = { onMediaClick(item) }
                )
            }
        }
    }
}
