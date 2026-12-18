package com.cinema.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cinema.data.internal.InternalLibrary
import com.cinema.data.internal.InternalMedia
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassSegmentedControl
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Internal Server's private history and favorites, stored separately from Global. */
@Composable
fun InternalLibraryScreen(onBack: () -> Unit, onMediaClick: (InternalMedia) -> Unit) {
    val context = LocalContext.current
    val favorites = InternalLibrary.favorites
    val history = InternalLibrary.history
    var tab by remember { mutableIntStateOf(0) }
    val dateFormat = remember { SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()) }
    val shown = if (tab == 0) history.map { it.item } else favorites

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "بازگشت", onBack)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text("کتابخانه سرور داخلی", color = CinemaText, style = MaterialTheme.typography.titleLarge)
                    Text("مستقل از تاریخچه و علاقه‌مندی‌های Global", color = CinemaMuted, style = MaterialTheme.typography.labelSmall)
                }
                if (shown.isNotEmpty()) GlassChip("پاک کردن", false, {
                    if (tab == 0) InternalLibrary.clearHistory(context) else InternalLibrary.clearFavorites(context)
                })
            }
            GlassSegmentedControl(
                options = listOf("سابقه پخش (${history.size})", "علاقه‌مندی‌ها (${favorites.size})"),
                selectedIndex = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
            if (shown.isEmpty()) {
                Text(
                    if (tab == 0) "هنوز عنوانی از سرور داخلی پخش نشده است." else "هنوز عنوانی به علاقه‌مندی‌های داخلی اضافه نشده است.",
                    color = CinemaMuted,
                    modifier = Modifier.padding(24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(shown, key = { it.cacheKey }) { item ->
                        val watchedAt = history.firstOrNull { it.item.cacheKey == item.cacheKey }?.watchedAt
                        GlassPanel(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.fillMaxWidth().clickable { onMediaClick(item) },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = item.image.takeIf { it.startsWith("http") },
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(68.dp, 96.dp)
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(item.title, color = CinemaText, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        listOf(if (item.isSeries) "سریال" else "فیلم", item.year.takeIf { it > 0 }?.toString())
                                            .filterNotNull().joinToString(" · "),
                                        color = CinemaMuted, style = MaterialTheme.typography.bodySmall
                                    )
                                    if (tab == 0 && watchedAt != null) {
                                        Text(dateFormat.format(Date(watchedAt)), color = CinemaMuted, style = MaterialTheme.typography.labelSmall)
                                    }
                                    if (item.genreLine.isNotBlank()) Text(item.genreLine, color = CinemaMuted, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
