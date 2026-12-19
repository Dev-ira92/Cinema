package com.cinema.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cinema.data.AppPrefs
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.CategoryTile
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassPosterCard
import com.cinema.ui.components.MediaGrid
import com.cinema.ui.components.PosterCard
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaText
import com.cinema.ui.theme.CinemaHint
import com.cinema.viewmodel.BrowseKind
import com.cinema.viewmodel.BrowseViewModel
import com.cinema.viewmodel.ExploreData

/** The complete list behind a "see all" button: top 250, one genre, a rating band, all genres, all collections. */
@Composable
fun BrowseScreen(
    kind: BrowseKind,
    isTv: Boolean,
    id: Int,
    min: Int,
    title: String,
    onBack: () -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    onCollectionClick: (id: Int, name: String) -> Unit,
    onBrowse: (kind: BrowseKind, isTv: Boolean, id: Int, min: Int, title: String) -> Unit,
    vm: BrowseViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    LaunchedEffect(kind, isTv, id, min) { vm.start(kind, isTv, id, min, AppPrefs.contentLang(context)) }

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().displayCutoutPadding()) {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 10.dp),
                level = GlassLevel.Subtle,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "بازگشت", onBack)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            title,
                            color = CinemaText,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val helperText = when {
                            state.loading && state.items.isEmpty() -> "در حال دریافت فهرست…"
                            state.items.isNotEmpty() -> "${state.items.size} عنوان در این فهرست"
                            kind == BrowseKind.GENRES -> "ژانر موردنظرت را انتخاب کن"
                            kind == BrowseKind.RATINGS -> "بر اساس امتیاز کاربران"
                            kind == BrowseKind.COLLECTIONS -> "مجموعه‌های منتخب سینمایی"
                            else -> "فهرست فیلم‌ها و سریال‌ها"
                        }
                        Text(
                            helperText,
                            color = CinemaHint,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when (kind) {
                BrowseKind.GENRES -> {
                    val genres = ExploreData.genres.filter { (if (isTv) it.tvId else it.movieId) != null }
                    MediaGrid(
                        list = genres, itemKey = { it.en }, loading = false, error = null, emptyText = "",
                        modifier = Modifier.weight(1f)
                    ) { g ->
                        CategoryTile(g.fa, "", { onBrowse(BrowseKind.GENRE, isTv, (if (isTv) g.tvId else g.movieId) ?: 0, 0, g.fa) })
                    }
                }
                BrowseKind.RATINGS -> {
                    MediaGrid(
                        list = listOf(9, 8, 7, 6), itemKey = { it }, loading = false, error = null, emptyText = "",
                        modifier = Modifier.weight(1f)
                    ) { n ->
                        CategoryTile("امتیاز $n+", "از ۱۰", { onBrowse(BrowseKind.RATING, isTv, 0, n, "امتیاز $n+") })
                    }
                }
                BrowseKind.COLLECTIONS -> {
                    MediaGrid(
                        list = state.collections, itemKey = { it.id },
                        loading = state.loading, error = null, emptyText = "کالکشنی پیدا نشد.",
                        modifier = Modifier.weight(1f)
                    ) { c ->
                        GlassPosterCard(
                            title = c.name, posterUrl = c.posterUrl, subtitle = "مجموعه", rating = "",
                            onClick = { onCollectionClick(c.id, c.name) }
                        )
                    }
                }
                else -> MediaGrid(
                    list = state.items, itemKey = { it.key },
                    loading = state.loading || state.loadingMore, error = state.error,
                    emptyText = "موردی پیدا نشد.",
                    endReached = state.endReached,
                    onLoadMore = vm::loadMore, onRetry = vm::retry,
                    modifier = Modifier.weight(1f)
                ) { item -> PosterCard(item, onMediaClick) }
            }
        }
    }
}
