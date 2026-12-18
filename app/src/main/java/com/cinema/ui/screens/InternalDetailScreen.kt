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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cinema.data.internal.InternalCatalogApi
import com.cinema.data.internal.InternalCatalogStore
import com.cinema.data.internal.InternalMedia
import com.cinema.data.internal.InternalSeason
import com.cinema.data.internal.InternalSource
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassSectionHeader
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun InternalDetailScreen(
    id: Int,
    isSeries: Boolean,
    fallbackTitle: String,
    onBack: () -> Unit,
    onPlay: (url: String, title: String, isSeries: Boolean, season: Int?, episode: Int?) -> Unit
) {
    var media by remember(id, isSeries) { mutableStateOf(InternalCatalogStore.get(id, isSeries)) }
    var seasons by remember(id) { mutableStateOf<List<InternalSeason>>(emptyList()) }
    var selectedSeason by remember(id) { mutableIntStateOf(0) }
    var loading by remember(id) { mutableStateOf(media == null) }
    var error by remember(id) { mutableStateOf<String?>(null) }

    LaunchedEffect(id, isSeries) {
        if (media == null) {
            loading = true
            val found = withContext(Dispatchers.IO) { InternalCatalogApi.findById(id, isSeries, fallbackTitle) }
            media = found
            found?.let(InternalCatalogStore::put)
            if (found == null) error = "اطلاعات این عنوان از سرور داخلی دریافت نشد."
        }
        if (isSeries) {
            runCatching { InternalCatalogApi.seasons(id) }
                .onSuccess { seasons = it }
                .onFailure { error = it.message ?: "فصل‌ها دریافت نشدند." }
        }
        loading = false
    }

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "بازگشت", onBack)
                Spacer(Modifier.width(8.dp))
                Text("جزئیات سرور داخلی", color = CinemaText, style = MaterialTheme.typography.titleMedium)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when {
                    loading -> GlassPanel { Text("در حال دریافت اطلاعات…", color = CinemaMuted) }
                    media == null -> GlassPanel { Text(error ?: "عنوان پیدا نشد.", color = CinemaText) }
                    else -> {
                        val item = media!!
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                            AsyncImage(
                                model = item.image.takeIf { it.startsWith("http") },
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(width = 116.dp, height = 174.dp)
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(item.title, color = CinemaText, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    listOf(item.year.takeIf { it > 0 }?.toString(), if (item.rating > 0) "★ ${"%.1f".format(item.rating)}" else null, item.duration)
                                        .filterNotNull().filter { it.isNotBlank() }.joinToString("  ·  "),
                                    color = CinemaMuted, style = MaterialTheme.typography.bodySmall
                                )
                                if (item.genreLine.isNotBlank()) Text(item.genreLine, color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        val context = LocalContext.current
                        val isSaved = com.cinema.data.internal.InternalLibrary.isFavorite(item)
                        GlassChip(
                            if (isSaved) "ذخیره‌شده در کتابخانه داخلی" else "افزودن به کتابخانه داخلی",
                            isSaved,
                            { com.cinema.data.internal.InternalLibrary.toggleFavorite(context, item) }
                        )
                        if (item.description.isNotBlank()) {
                            GlassPanel { Text(item.description, color = CinemaText, style = MaterialTheme.typography.bodyMedium) }
                        }
                        if (!isSeries) {
                            GlassSectionHeader("انتخاب کیفیت و پخش")
                            if (item.sources.isEmpty()) Text("برای این فیلم منبع پخشی ثبت نشده است.", color = CinemaMuted)
                            item.sources.forEach { source ->
                                SourcePlayButton(source) { onPlay(source.url, item.title, false, null, null) }
                            }
                        } else {
                            GlassSectionHeader("فصل‌ها و قسمت‌ها")
                            if (seasons.isEmpty()) Text("قسمتی برای این سریال در دسترس نیست.", color = CinemaMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                seasons.forEachIndexed { index, season ->
                                    GlassChip(season.title, selectedSeason == index, { selectedSeason = index })
                                }
                            }
                            val season = seasons.getOrNull(selectedSeason)
                            season?.episodes?.forEachIndexed { episodeIndex, episode ->
                                GlassPanel {
                                    Text(episode.title, color = CinemaText, style = MaterialTheme.typography.titleSmall)
                                    if (episode.description.isNotBlank()) Text(episode.description, color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.height(6.dp))
                                    if (episode.sources.isEmpty()) Text("منبع پخش موجود نیست.", color = CinemaMuted)
                                    episode.sources.forEach { source ->
                                        SourcePlayButton(source) {
                                            onPlay(source.url, "${item.title} · ${season.title} · ${episode.title}", true, selectedSeason + 1, episodeIndex + 1)
                                        }
                                    }
                                }
                            }
                        }
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourcePlayButton(source: InternalSource, onClick: () -> Unit) {
    GlassButton(
        text = listOf(source.quality, source.type).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "پخش" },
        icon = Icons.Rounded.PlayArrow,
        style = GlassButtonStyle.Glass,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        height = 48.dp
    )
}
