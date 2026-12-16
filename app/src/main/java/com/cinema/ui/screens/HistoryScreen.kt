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
import com.cinema.ui.components.MediaGrid
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Everything the user pressed play on, newest first. Tap a poster to open that title again. */
@Composable
fun HistoryScreen(onMediaClick: (MediaItem) -> Unit) {
    val context = LocalContext.current
    val entries = WatchHistory.entries
    var confirmClear by remember { mutableStateOf(false) }
    val date = remember { SimpleDateFormat("MM/dd  HH:mm", Locale.getDefault()) }

    var tab by remember { mutableStateOf(0) }   // 0 = history, 1 = my list
    val favorites = com.cinema.data.Favorites.items

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (tab == 0) "سابقه" else "علاقه‌مندی‌ها", color = CinemaText, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        if (tab == 0) "آخرین فیلم‌ها و سریال‌هایی که پخش کرده‌اید" else "عنوان‌هایی که با قلب ذخیره کرده‌اید",
                        color = CinemaHint, style = MaterialTheme.typography.bodySmall
                    )
                }
                if (tab == 0 && entries.isNotEmpty()) GlassChip("پاک کردن", false, { confirmClear = true })
            }
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip("سابقه (${entries.size})", tab == 0, { tab = 0 })
                GlassChip("علاقه‌مندی‌ها (${favorites.size})", tab == 1, { tab = 1 })
            }

            val empty = if (tab == 0) entries.isEmpty() else favorites.isEmpty()
            if (empty) {
                Column(
                    Modifier.fillMaxSize().padding(bottom = 80.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (tab == 0) "هنوز چیزی تماشا نکرده‌اید" else "هنوز چیزی ذخیره نکرده‌اید",
                        color = CinemaMuted, style = MaterialTheme.typography.titleMedium
                    )
                    if (tab == 1) Text("در صفحه‌ی هر فیلم روی قلب بزنید.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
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
            } else {
                MediaGrid(
                    list = favorites, itemKey = { it.key },
                    loading = false, error = null, emptyText = "",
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
}
