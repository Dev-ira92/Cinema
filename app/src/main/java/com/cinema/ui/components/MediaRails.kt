package com.cinema.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import com.cinema.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cinema.data.UiPrefs
import com.cinema.ui.theme.CinemaHint

/** Card width inside horizontal rails, follows the "poster size" setting. */
fun railItemWidth(): Dp = when (UiPrefs.posterSize) {
    0 -> 108.dp
    2 -> 148.dp
    else -> 128.dp
}

/**
 * Titled horizontal row of cards (Netflix-style "rail").
 * Shows skeletons while loading, a small retry row on failure and hides itself when empty.
 */
@Composable
fun <T> MediaRail(
    title: String,
    items: List<T>,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSeeAll: (() -> Unit)? = null,
    itemContent: @Composable (T) -> Unit
) {
    if (!loading && !failed && items.isEmpty()) return
    val width = railItemWidth()
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassSectionHeader(
            title, Modifier.padding(horizontal = 16.dp),
            trailing = if (onSeeAll == null) null else ({
                GlassChip(label = "دیدن همه", selected = false, onClick = onSeeAll)
            })
        )
        when {
            loading && items.isEmpty() -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                userScrollEnabled = false
            ) {
                items(5) { Box(Modifier.width(width)) { PosterSkeleton() } }
            }
            failed && items.isEmpty() -> Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("بارگذاری نشد", color = CinemaHint, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                GlassChip(label = "تلاش مجدد", selected = false, onClick = onRetry, leadingIcon = Icons.Rounded.Refresh)
            }
            else -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items) { item -> Box(Modifier.width(width)) { itemContent(item) } }
            }
        }
    }
}
