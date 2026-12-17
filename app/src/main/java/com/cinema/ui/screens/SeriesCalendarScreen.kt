package com.cinema.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import coil.compose.AsyncImage
import com.cinema.data.AppPrefs
import com.cinema.data.SeriesTracker
import com.cinema.data.api.TmdbApi
import com.cinema.data.api.TmdbEpisode
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.Text
import com.cinema.ui.components.glassSurface
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class CalendarEpisode(
    val series: MediaItem,
    val season: Int,
    val episode: Int,
    val name: String,
    val date: LocalDate
)

/** Release calendar for the TV series saved in SeriesTracker. */
@Composable
fun SeriesCalendarScreen(onMediaClick: (MediaItem) -> Unit) {
    val context = LocalContext.current
    val tracked = SeriesTracker.items
    var episodes by remember { mutableStateOf<List<CalendarEpisode>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var refreshKey by remember { mutableStateOf(0) }

    LaunchedEffect(tracked, refreshKey) {
        loading = true
        loadError = false
        val found = mutableListOf<CalendarEpisode>()
        var failed = false
        val language = AppPrefs.contentLang(context)
        val today = LocalDate.now()
        tracked.forEach { record ->
            try {
                val id = record.item.tmdbId?.toIntOrNull()
                    ?: record.item.imdbId?.let { imdbId ->
                        TmdbApi.service.find(imdbId, "imdb_id").tv?.firstOrNull()?.id
                    }
                if (id != null) {
                    val details = TmdbApi.service.tv(id, language, "")
                    val seasons = details.seasons.orEmpty()
                        .filter { (it.seasonNumber ?: 0) > 0 }
                        .sortedByDescending { it.seasonNumber }
                        .take(3)
                        .sortedBy { it.seasonNumber }
                    seasons.forEach seasonLoop@ { seasonInfo ->
                        val seasonNumber = seasonInfo.seasonNumber ?: return@seasonLoop
                        val seasonData = TmdbApi.service.season(id, seasonNumber, language)
                        seasonData.episodes.orEmpty().forEach episodeLoop@ { episode: TmdbEpisode ->
                            val date = episode.airDate?.let { raw ->
                                runCatching { LocalDate.parse(raw) }.getOrNull()
                            } ?: return@episodeLoop
                            if (!date.isBefore(today.minusDays(30)) && !date.isAfter(today.plusDays(365))) {
                                val episodeNumber = episode.episodeNumber ?: return@episodeLoop
                                found += CalendarEpisode(
                                    series = record.item,
                                    season = seasonNumber,
                                    episode = episodeNumber,
                                    name = episode.name.orEmpty(),
                                    date = date
                                )
                            }
                        }
                        delay(90)
                    }
                }
            } catch (_: Exception) {
                failed = true
            }
        }
        episodes = found.distinctBy { "${it.series.key}:${it.season}:${it.episode}" }
            .sortedWith(compareBy<CalendarEpisode> { it.date }.thenBy { it.series.title })
        loadError = failed && found.isEmpty()
        loading = false
    }

    val monthEpisodes = remember(episodes, month) { episodes.filter { YearMonth.from(it.date) == month } }
    val monthTitle = remember(month) {
        month.atDay(1).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
    }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEEE، d MMMM", Locale.getDefault()) }

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(top = 10.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("تقویم انتشار", color = CinemaText, style = MaterialTheme.typography.headlineSmall)
                    Text("تاریخ پخش قسمت‌های سریال‌های تحت پیگیری", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                }
                androidx.compose.material3.IconButton(onClick = { refreshKey++ }, enabled = !loading) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "بروزرسانی", tint = CinemaPrimaryLight)
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                    .glassSurface(level = GlassLevel.Subtle)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                androidx.compose.material3.IconButton(onClick = { month = month.minusMonths(1) }) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "ماه قبل", tint = CinemaText)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(monthTitle, color = CinemaText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("${monthEpisodes.size} قسمت", color = CinemaHint, style = MaterialTheme.typography.labelSmall)
                }
                androidx.compose.material3.IconButton(onClick = { month = month.plusMonths(1) }) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "ماه بعد", tint = CinemaText)
                }
            }

            if (loading) {
                Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = CinemaPrimaryLight, strokeWidth = 2.dp)
                    Text("  در حال دریافت تاریخ انتشار سریال‌ها…", color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (loadError) {
                Text("دریافت اطلاعات از TMDB انجام نشد. اتصال اینترنت و کلید TMDB را بررسی و دوباره تلاش کنید.", color = CinemaMuted, modifier = Modifier.padding(18.dp), style = MaterialTheme.typography.bodyMedium)
            }

            if (!loading && monthEpisodes.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = CinemaMuted, modifier = Modifier.size(42.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("برای این ماه قسمتی ثبت نشده است", color = CinemaMuted, style = MaterialTheme.typography.titleMedium)
                    Text("سریال‌ها را از صفحه جزئیات دنبال کنید؛ تاریخ‌های اعلام‌شده در این تقویم نمایش داده می‌شوند.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(monthEpisodes, key = { "${it.series.key}-${it.season}-${it.episode}" }) { entry ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                                .glassSurface(level = GlassLevel.Normal)
                                .clickable { onMediaClick(entry.series) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = entry.series.posterUrl,
                                contentDescription = entry.series.title,
                                modifier = Modifier.size(width = 62.dp, height = 90.dp)
                            )
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(entry.series.title, color = CinemaText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("فصل ${entry.season} · قسمت ${entry.episode}", color = CinemaPrimaryLight, style = MaterialTheme.typography.labelMedium)
                                if (entry.name.isNotBlank()) Text(entry.name, color = CinemaMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                Spacer(Modifier.height(4.dp))
                                Text(entry.date.format(dateFormatter), color = CinemaHint, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}
