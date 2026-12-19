package com.cinema.ui.components

import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaElevated
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.cinema.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cinema.data.UiPrefs
import com.cinema.data.model.MediaItem
import com.cinema.ui.theme.CinemaGold
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaSecondary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText

// Poster placeholder: shown while the image loads and when it fails (the image is drawn on top).
private val PosterFallback: Brush get() = Brush.verticalGradient(listOf(CinemaElevated, CinemaCard))

@Composable
fun GlassRatingBadge(rating: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = "امتیاز $rating" }
            .glassSurface(CinemaShapes.pill, GlassLevel.OnImage)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(Icons.Rounded.Star, contentDescription = null, tint = CinemaGold, modifier = Modifier.size(13.dp))
        Text(rating, color = CinemaText, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun TypeBadge(label: String, modifier: Modifier = Modifier) {
    Text(
        text = label,
        color = CinemaText,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        modifier = modifier
            .glassSurface(CinemaShapes.pill, GlassLevel.OnImage)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/**
 * Standard poster card used by Home, search results, Person filmography.
 * Poster is the hero (2:3, never stretched); text lives below the image so it is always readable.
 */
@Composable
fun GlassPosterCard(
    title: String,
    posterUrl: String?,
    subtitle: String,
    rating: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    typeLabel: String? = null
) {
    val posterShape = CinemaShapes.medium
    Column(
        modifier = modifier.pressable(pressedScale = 0.96f, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(4.dp, posterShape)
                .background(PosterFallback, posterShape)
                .border(0.8.dp, GlassBorderBrush, posterShape)
                .clip(posterShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = CinemaHint.copy(alpha = 0.45f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
            )
            if (posterUrl != null) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // A restrained bottom fade keeps the artwork cinematic and badges legible
            // without covering the poster or changing its crop/interaction behavior.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.48f))
                        )
                    )
            )
            if (rating.isNotBlank() && UiPrefs.showRatings) {
                GlassRatingBadge(rating, Modifier.align(Alignment.TopEnd).padding(6.dp))
            }
            if (typeLabel != null) {
                TypeBadge(typeLabel, Modifier.align(Alignment.TopStart).padding(6.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = CinemaText,
                style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Content),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = CinemaMuted,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun PosterCard(item: MediaItem, onClick: (MediaItem) -> Unit, showType: Boolean = false) {
    val subtitle = remember(item.year, item.genre) {
        val firstGenre = item.genre.split(",").firstOrNull().orEmpty().trim()
        listOf(item.year, if (firstGenre.isNotEmpty()) localizedGenre(firstGenre) else "")
            .filter { it.isNotBlank() }
            .joinToString("  ·  ")
    }
    GlassPosterCard(
        title = item.title,
        posterUrl = item.posterUrl,
        subtitle = subtitle,
        rating = item.rating,
        typeLabel = if (showType) (if (item.isTv) "سریال" else "فیلم") else null,
        onClick = { onClick(item) }
    )
}

/** Small glass card with a round photo: used for cast/crew and people search results. */
@Composable
fun GlassPersonCard(
    name: String,
    subtitle: String,
    photoUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = railItemWidth(),
    fillWidth: Boolean = false
) {
    // Same width as a poster tile (follows the "poster size" setting), so people and posters line up.
    val photoSize = width * 0.66f
    Column(
        modifier = modifier
            .let { if (fillWidth) it.fillMaxWidth() else it.width(width) }
            .pressable(pressedScale = 0.95f, onClick = onClick)
            .glassSurface(CinemaShapes.medium, GlassLevel.Subtle)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(photoSize)
                .background(PosterFallback, CircleShape)
                .border(1.2.dp, GlassBorderBrush, CircleShape)
                .clip(CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = CinemaHint.copy(alpha = 0.55f),
                modifier = Modifier.size(30.dp)
            )
            if (photoUrl != null) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Small brand accent makes cast portraits feel connected to Cinema's gold theme.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(10.dp)
                    .background(CinemaGold, CircleShape)
                    .border(1.5.dp, CinemaCard, CircleShape)
            )
        }
        Text(
            text = name,
            color = CinemaText,
            style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Content),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                color = CinemaHint,
                style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Section title with a small brand-gradient accent bar. */
@Composable
fun GlassSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier
                .size(width = 4.dp, height = 18.dp)
                .background(
                    Brush.verticalGradient(listOf(CinemaSecondary, CinemaPrimary)),
                    CinemaShapes.pill
                )
        )
        Text(
            text = title,
            color = CinemaText,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}


/**
 * Text-only tile for categories (genres, rating bands). Same width and 2:3 shape as a poster,
 * so it lines up with every other tile in rails and grids.
 */
@Composable
fun CategoryTile(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .pressable(pressedScale = 0.96f, onClick = onClick)
            .glassSurface(CinemaShapes.medium, GlassLevel.Subtle)
            .background(
                Brush.verticalGradient(listOf(CinemaPrimary.copy(alpha = 0.30f), CinemaSecondary.copy(alpha = 0.10f))),
                CinemaShapes.medium
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                title, color = CinemaText, style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = CinemaHint, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
            }
        }
    }
}
