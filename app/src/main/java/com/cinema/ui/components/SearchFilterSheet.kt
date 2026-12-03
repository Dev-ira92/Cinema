package com.cinema.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaText
import com.cinema.viewmodel.ExploreData
import com.cinema.viewmodel.SearchFilters
import com.cinema.viewmodel.SortMode
import com.cinema.viewmodel.TypeFilter

private enum class Section { Genre, Year, Country, Rating, Sort }

/**
 * Search filters as a tidy accordion: only one section is open at a time and every closed section
 * shows its current choice, so the sheet stays short. Changes apply immediately.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchFilterSheet(
    filters: SearchFilters,
    onChange: (SearchFilters) -> Unit,
    onDismiss: () -> Unit
) {
    var open by remember { mutableStateOf<Section?>(null) }
    fun toggle(s: Section) { open = if (open == s) null else s }

    GlassBottomSheet(onDismiss = onDismiss, title = "فیلتر جستجو") {
        GlassSegmentedControl(
            options = TypeFilter.values().map { it.label },
            selectedIndex = filters.type.ordinal,
            onSelect = { onChange(filters.copy(type = TypeFilter.values()[it])) },
            modifier = Modifier.padding(bottom = 6.dp)
        )

        FilterSection("ژانر", filters.genre?.fa ?: "همه", open == Section.Genre, { toggle(Section.Genre) }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExploreData.genres.forEach { g ->
                    val selected = filters.genre == g
                    GlassChip(g.fa, selected, { onChange(filters.copy(genre = if (selected) null else g)) })
                }
            }
        }

        FilterSection("سال تولید", filters.year?.toString() ?: "همه", open == Section.Year, { toggle(Section.Year) }) {
            val years = (ExploreData.currentYear downTo 1950).toList()
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(years) { y ->
                    val selected = filters.year == y
                    GlassChip("$y", selected, { onChange(filters.copy(year = if (selected) null else y)) })
                }
            }
        }

        FilterSection("کشور سازنده", filters.country?.fa ?: "همه", open == Section.Country, { toggle(Section.Country) }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExploreData.countries.forEach { c ->
                    val selected = filters.country == c
                    GlassChip(c.fa, selected, { onChange(filters.copy(country = if (selected) null else c)) })
                }
            }
        }

        FilterSection(
            "حداقل امتیاز",
            if (filters.minRating > 0) "${filters.minRating}+" else "همه",
            open == Section.Rating, { toggle(Section.Rating) }
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "همه", 6 to "6+", 7 to "7+", 8 to "8+").forEach { (v, label) ->
                    GlassChip(label, filters.minRating == v, { onChange(filters.copy(minRating = v)) })
                }
            }
        }

        FilterSection("مرتب‌سازی", filters.sort.label, open == Section.Sort, { toggle(Section.Sort) }) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortMode.values().forEach { m ->
                    GlassChip(m.label, filters.sort == m, { onChange(filters.copy(sort = m)) })
                }
            }
        }

        GlassButton(
            text = "پاک کردن فیلترها",
            onClick = { onChange(SearchFilters()) },
            icon = Icons.Rounded.Refresh,
            style = GlassButtonStyle.Glass,
            height = 48.dp,
            enabled = !filters.isEmpty || filters.sort != SortMode.Popular,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )
    }
}

@Composable
private fun FilterSection(
    title: String,
    summary: String,
    open: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    GlassPanel(contentPadding = PaddingValues(0.dp), level = GlassLevel.Subtle) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(pressedScale = 0.99f, onClick = onToggle)
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, color = CinemaText, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(summary, color = CinemaPrimaryLight, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Icon(
                imageVector = if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = CinemaMuted,
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(tween(160)) + expandVertically(tween(200)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(160))
        ) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) { content() }
        }
    }
}
