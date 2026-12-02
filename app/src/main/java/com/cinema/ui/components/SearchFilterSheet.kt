package com.cinema.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cinema.ui.theme.CinemaMuted
import com.cinema.viewmodel.ExploreData
import com.cinema.viewmodel.SearchFilters
import com.cinema.viewmodel.SortMode
import com.cinema.viewmodel.TypeFilter

/** Bottom sheet with every search filter. Changes are applied immediately. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchFilterSheet(
    filters: SearchFilters,
    onChange: (SearchFilters) -> Unit,
    onDismiss: () -> Unit
) {
    GlassBottomSheet(onDismiss = onDismiss, title = "فیلتر جستجو") {
        FilterLabel("نوع")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TypeFilter.values().forEach { t ->
                GlassChip(t.label, filters.type == t, { onChange(filters.copy(type = t)) })
            }
        }

        FilterLabel("ژانر")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExploreData.genres.forEach { g ->
                val selected = filters.genre == g
                GlassChip(g.fa, selected, { onChange(filters.copy(genre = if (selected) null else g)) })
            }
        }

        FilterLabel("سال تولید")
        val years = (ExploreData.currentYear downTo 1950).toList()
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(years) { y ->
                val selected = filters.year == y
                GlassChip("$y", selected, { onChange(filters.copy(year = if (selected) null else y)) })
            }
        }

        FilterLabel("کشور سازنده")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExploreData.countries.forEach { c ->
                val selected = filters.country == c
                GlassChip(c.fa, selected, { onChange(filters.copy(country = if (selected) null else c)) })
            }
        }

        FilterLabel("حداقل امتیاز")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "همه", 6 to "۶+", 7 to "۷+", 8 to "۸+").forEach { (v, label) ->
                GlassChip(label, filters.minRating == v, { onChange(filters.copy(minRating = v)) })
            }
        }

        FilterLabel("مرتب‌سازی")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SortMode.values().forEach { m ->
                GlassChip(m.label, filters.sort == m, { onChange(filters.copy(sort = m)) })
            }
        }

        GlassButton(
            text = "پاک کردن فیلترها",
            onClick = { onChange(SearchFilters()) },
            icon = Icons.Rounded.Refresh,
            style = GlassButtonStyle.Glass,
            height = 48.dp,
            enabled = !filters.isEmpty || filters.sort != SortMode.Popular,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )
    }
}

@Composable
private fun FilterLabel(text: String) {
    Text(
        text = text,
        color = CinemaMuted,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp)
    )
}
