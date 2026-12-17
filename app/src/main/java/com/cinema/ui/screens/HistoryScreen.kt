package com.cinema.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cinema.data.WatchHistory
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassDialog
import com.cinema.ui.components.GlassPosterCard
import com.cinema.ui.components.GlassSearchBar
import com.cinema.ui.components.GlassSegmentedControl
import com.cinema.ui.components.MediaGrid
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Watch history and the user's locally saved media library. */
@Composable
fun HistoryScreen(onMediaClick: (MediaItem) -> Unit) {
    val context = LocalContext.current
    val entries = WatchHistory.entries
    var confirmClear by remember { mutableStateOf(false) }
    var confirmClearFavorites by remember { mutableStateOf(false) }
    val date = remember { SimpleDateFormat("MM/dd  HH:mm", Locale.getDefault()) }

    var tab by remember { mutableStateOf(0) }   // 0 = history, 1 = library
    val favorites = com.cinema.data.Favorites.items
    val followedSeries = com.cinema.data.SeriesTracker.items
    var libraryQuery by remember { mutableStateOf("") }
    var libraryType by remember { mutableStateOf(0) } // all, movies, series
    var librarySort by remember { mutableStateOf(0) } // newest, title, rating

    val visibleFavorites = remember(favorites, libraryQuery, libraryType, librarySort) {
        val query = libraryQuery.trim().lowercase(Locale.ROOT)
        favorites
            .filter { item ->
                (libraryType == 0 || (libraryType == 1 && !item.isTv) || (libraryType == 2 && item.isTv)) &&
                    (query.isBlank() || item.title.lowercase(Locale.ROOT).contains(query))
            }
            .let { list ->
                when (librarySort) {
                    1 -> list.sortedBy { it.title.lowercase(Locale.getDefault()) }
                    2 -> list.sortedByDescending { it.rating.toDoubleOrNull() ?: -1.0 }
                    else -> list
                }
            }
    }

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(when (tab) { 0 -> "سابقه"; 1 -> "کتابخانه من"; else -> "سریال‌های تحت پیگیری" }, color = CinemaText, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        when (tab) { 0 -> "آخرین فیلم‌ها و سریال‌هایی که پخش کرده‌اید"; 1 -> "فیلم‌ها و سریال‌هایی که برای تماشا ذخیره کرده‌اید"; else -> "قسمت‌های تازه سریال‌های دنبال‌شده را اینجا ببینید" },
                        color = CinemaHint, style = MaterialTheme.typography.bodySmall
                    )
                }
                if (tab == 0 && entries.isNotEmpty()) {
                    GlassChip("پاک کردن", false, { confirmClear = true })
                } else if (tab == 1 && favorites.isNotEmpty()) {
                    GlassChip("پاک کردن کتابخانه", false, { confirmClearFavorites = true })
                }
            }
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip("سابقه (${entries.size})", tab == 0, { tab = 0 })
                GlassChip("کتابخانه (${favorites.size})", tab == 1, { tab = 1 })
                GlassChip("پیگیری سریال‌ها (${followedSeries.size})", tab == 2, { tab = 2 })
            }

            if (tab == 1 && favorites.isNotEmpty()) {
                GlassSearchBar(
                    query = libraryQuery,
                    onQueryChange = { libraryQuery = it },
                    placeholder = "جستجو در کتابخانه…",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                GlassSegmentedControl(
                    options = listOf("همه", "فیلم‌ها", "سریال‌ها"),
                    selectedIndex = libraryType,
                    onSelect = { libraryType = it },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    height = 44.dp
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassChip("جدیدترین", librarySort == 0, { librarySort = 0 })
                    GlassChip("نام", librarySort == 1, { librarySort = 1 })
                    GlassChip("امتیاز", librarySort == 2, { librarySort = 2 })
                }
            }

            val empty = when (tab) { 0 -> entries.isEmpty(); 1 -> favorites.isEmpty(); else -> followedSeries.isEmpty() }
            if (empty) {
                Column(
                    Modifier.fillMaxSize().padding(bottom = 80.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        when (tab) { 0 -> "هنوز چیزی تماشا نکرده‌اید"; 1 -> "کتابخانه شما خالی است"; else -> "هنوز سریالی را دنبال نمی‌کنید" },
                        color = CinemaMuted, style = MaterialTheme.typography.titleMedium
                    )
                    if (tab == 1) Text("در صفحه‌ی هر فیلم یا سریال روی قلب بزنید تا ذخیره شود.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                    if (tab == 2) Text("در صفحه جزئیات هر سریال گزینه «دنبال کردن سریال» را انتخاب کنید.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                }
            } else if (tab == 0) {
                MediaGrid(
                    list = entries, itemKey = { it.item.key + it.watchedAt },
                    loading = false, error = null, emptyText = "",
                    modifier = Modifier.weight(1f)
                ) { e ->
                    GlassPosterCard(
                        title = e.item.title,
                        posterUrl = e.item.posterUrl,
                        subtitle = date.format(Date(e.watchedAt)) + if (e.label != e.item.title) "  ·  " + e.label.removePrefix(e.item.title).trim() else "",
                        rating = e.item.rating,
                        onClick = { onMediaClick(e.item) }
                    )
                }
            } else if (tab == 2) {
                MediaGrid(
                    list = followedSeries, itemKey = { it.item.key },
                    loading = false, error = null,
                    emptyText = "هنوز سریالی را دنبال نمی‌کنید.",
                    modifier = Modifier.weight(1f)
                ) { tracked ->
                    GlassPosterCard(
                        title = tracked.item.title,
                        posterUrl = tracked.item.posterUrl,
                        subtitle = when {
                            tracked.hasNewEpisode -> "قسمت جدید: فصل ${tracked.latestSeason} قسمت ${tracked.latestEpisode}"
                            tracked.latestSeason > 0 -> "آخرین قسمت: فصل ${tracked.latestSeason} قسمت ${tracked.latestEpisode}"
                            else -> "در حال پیگیری"
                        },
                        rating = tracked.item.rating,
                        onClick = { onMediaClick(tracked.item) }
                    )
                }
            } else {
                MediaGrid(
                    list = visibleFavorites, itemKey = { it.key },
                    loading = false, error = null,
                    emptyText = if (libraryQuery.isNotBlank()) "موردی با این عبارت پیدا نشد." else "در این دسته عنوانی ذخیره نشده است.",
                    modifier = Modifier.weight(1f)
                ) { item ->
                    GlassPosterCard(
                        title = item.title, posterUrl = item.posterUrl,
                        subtitle = item.subtitleLine, rating = item.rating,
                        onClick = { onMediaClick(item) }
                    )
                }
            }
        }
    }

    if (confirmClear) {
        GlassDialog(
            onDismiss = { confirmClear = false },
            title = "پاک کردن سابقه",
            dismissLabel = "انصراف",
            confirmLabel = "پاک کن",
            onConfirm = { WatchHistory.clear(context); confirmClear = false }
        ) {
            Text("فهرست فیلم‌ها و سریال‌های دیده‌شده پاک می‌شود. فایل‌های دانلودشده حذف نمی‌شوند.", color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (confirmClearFavorites) {
        GlassDialog(
            onDismiss = { confirmClearFavorites = false },
            title = "پاک کردن کتابخانه",
            dismissLabel = "انصراف",
            confirmLabel = "پاک کن",
            onConfirm = { com.cinema.data.Favorites.clear(context); confirmClearFavorites = false }
        ) {
            Text("تمام فیلم‌ها و سریال‌های ذخیره‌شده از کتابخانه حذف می‌شوند. سابقه تماشا و فایل‌های دانلودشده دست‌نخورده باقی می‌مانند.", color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
