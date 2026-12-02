package com.cinema.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cinema.data.AppPrefs
import com.cinema.data.api.TmdbApi
import com.cinema.data.api.toMediaItemAs
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.MediaGrid
import com.cinema.ui.components.PosterCard
import com.cinema.ui.theme.CinemaText

/** All films of one TMDB collection (e.g. Harry Potter), oldest first. */
@Composable
fun CollectionScreen(
    collectionId: Int,
    name: String,
    onBack: () -> Unit,
    onMediaClick: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var title by remember { mutableStateOf(name) }

    LaunchedEffect(collectionId, attempt) {
        loading = true
        error = null
        try {
            val c = TmdbApi.service.collection(collectionId, AppPrefs.contentLang(context))
            if (!c.name.isNullOrBlank()) title = c.name
            items = c.parts.orEmpty()
                .sortedBy { it.releaseDate.orEmpty().ifBlank { "9999" } }
                .mapNotNull { it.toMediaItemAs(false) }
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "اتصال برقرار نشد. اینترنت را بررسی کنید."
        }
        loading = false
    }

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().displayCutoutPadding()) {
            Row(
                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "بازگشت", onBack)
                Text(
                    title, color = CinemaText,
                    style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Content),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            MediaGrid(
                list = items, itemKey = { it.key },
                loading = loading, error = error,
                emptyText = "فیلمی در این مجموعه نیست.",
                onRetry = { attempt++ },
                modifier = Modifier.weight(1f)
            ) { item -> PosterCard(item, onMediaClick) }
        }
    }
}
