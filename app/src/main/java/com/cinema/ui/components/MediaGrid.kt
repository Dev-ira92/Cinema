package com.cinema.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cinema.data.UiPrefs
import com.cinema.ui.theme.CinemaDimens
import com.cinema.ui.theme.CinemaHint

private const val SKELETON_COUNT = 9

/** Poster width follows the "poster size" setting (small / medium / large). */
fun posterMinWidth(): Dp = when (UiPrefs.posterSize) {
    0 -> 100.dp
    2 -> 150.dp
    else -> CinemaDimens.posterMinWidth
}

/**
 * One responsive grid for every poster list in the app (Home feeds, search, Person works).
 * Handles: skeleton loading, "loading more" footer, error + retry, empty state, end-of-list marker,
 * and infinite scroll (same "near the end" rule as before).
 *
 * [header] lets a screen add full-width items (people row, profile card…) above the posters
 * so the whole page scrolls as one list.
 */
@Composable
fun <T> MediaGrid(
    list: List<T>,
    itemKey: (T) -> Any,
    loading: Boolean,
    error: String?,
    emptyText: String,
    modifier: Modifier = Modifier,
    endReached: Boolean = false,
    loadKey: Int = list.size,
    onLoadMore: (() -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    header: (LazyGridScope.() -> Unit)? = null,
    itemContent: @Composable (T) -> Unit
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
        state = gridState,
        columns = GridCells.Adaptive(posterMinWidth()),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier.fillMaxSize()
    ) {
        header?.invoke(this)

        items(list, key = { itemKey(it) }) { itemContent(it) }

        if (loading && list.isEmpty()) {
            items(SKELETON_COUNT) { PosterSkeleton() }
        } else if (loading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), Alignment.Center) {
                    GlassLoading(label = "در حال بارگذاری…")
                }
            }
        }

        if (error != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                GlassErrorPanel(message = error, onRetry = onRetry)
            }
        }

        if (!loading && error == null && list.isEmpty() && emptyText.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                GlassEmptyState(message = emptyText)
            }
        }

        if (endReached && list.isNotEmpty() && !loading && error == null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "به پایان نتایج رسیدید",
                    color = CinemaHint,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
            }
        }
    }
}
