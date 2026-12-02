package com.cinema.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cinema.data.api.Server2
import com.cinema.data.model.AnimeItem
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassBorderBrush
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassRatingBadge
import com.cinema.ui.components.GlassSectionHeader
import com.cinema.ui.components.GlassSettingsRow
import com.cinema.ui.components.GlassStepper
import com.cinema.ui.components.GlassSwitch
import com.cinema.ui.components.glassSurface
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaDimens
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaSecondary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText

@Composable
fun AnimeDetailScreen(
    anime : AnimeItem,
    onBack: () -> Unit,
    onPlay: (url: String, title: String) -> Unit
) {
    var selectedEpisode by rememberSaveable { mutableStateOf(1) }
    var dubEnabled      by rememberSaveable { mutableStateOf(false) }
    val maxEpisodes = anime.episodes.takeIf { it > 0 } ?: 24

    val heroHeight = (LocalConfiguration.current.screenHeightDp * 0.46f).coerceIn(300f, 420f).dp
    val posterShape = CinemaShapes.medium

    // Keep the selected episode visible in the chip row.
    val chipsState = rememberLazyListState()
    LaunchedEffect(selectedEpisode) {
        chipsState.animateScrollToItem((selectedEpisode - 1).coerceAtLeast(0))
    }

    // Anime keeps the same design system with a cooler (cyan) ambient glow.
    CinemaBackdrop(Modifier.fillMaxSize(), glow = CinemaSecondary) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // ── Hero ─────────────────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .background(CinemaCard)
            ) {
                if (anime.posterUrl != null) {
                    // Blurred poster as ambient backdrop (blur only applies on Android 12+, harmless below).
                    AsyncImage(
                        model              = anime.posterUrl,
                        contentDescription = null,
                        contentScale       = ContentScale.Crop,
                        modifier           = Modifier
                            .fillMaxSize()
                            .blur(22.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x99000000),
                                0.5f to CinemaBackground.copy(alpha = 0.55f),
                                1.0f to CinemaBackground
                            )
                        )
                )

                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "بازگشت",
                    onClick = onBack,
                    level = GlassLevel.OnImage,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(8.dp)
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Large poster in a glass frame
                    Box(
                        modifier = Modifier
                            .width(124.dp)
                            .aspectRatio(2f / 3f)
                            .shadow(10.dp, posterShape)
                            .background(CinemaCard, posterShape)
                            .border(1.dp, GlassBorderBrush, posterShape)
                            .clip(posterShape)
                    ) {
                        if (anime.posterUrl != null) {
                            AsyncImage(
                                model              = anime.posterUrl,
                                contentDescription = anime.title,
                                contentScale       = ContentScale.Crop,
                                modifier           = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text  = "انیمه",
                            color = CinemaSecondary,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text     = anime.title,
                            color    = CinemaText,
                            style    = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Content),
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (anime.rating.isNotBlank()) GlassRatingBadge(anime.rating)
                            if (anime.year.isNotBlank()) AnimePill(anime.year)
                            if (anime.episodes > 0) AnimePill("${anime.episodes} قسمت")
                        }
                    }
                }
            }

            // ── Controls ─────────────────────────────────────────────────────
            Column(
                modifier = Modifier
                    .widthIn(max = CinemaDimens.contentMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                // Episode selection: stepper + quick-pick chips
                GlassPanel(contentPadding = PaddingValues(top = 16.dp, bottom = 12.dp)) {
                    GlassSectionHeader("انتخاب قسمت", Modifier.padding(horizontal = 16.dp))
                    Spacer(Modifier.height(8.dp))
                    GlassStepper(
                        label = "قسمت",
                        valueText = "$selectedEpisode",
                        onDecrement = { if (selectedEpisode > 1) selectedEpisode-- },
                        onIncrement = { if (selectedEpisode < maxEpisodes) selectedEpisode++ },
                        canDecrement = selectedEpisode > 1,
                        canIncrement = selectedEpisode < maxEpisodes,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Spacer(Modifier.height(4.dp))
                    LazyRow(
                        state = chipsState,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(maxEpisodes, key = { it }) { index ->
                            val episode = index + 1
                            GlassChip(
                                label = "$episode",
                                selected = episode == selectedEpisode,
                                onClick = { selectedEpisode = episode }
                            )
                        }
                    }
                }

                // Dub switch
                GlassPanel(contentPadding = PaddingValues(0.dp)) {
                    GlassSettingsRow(
                        icon = Icons.Rounded.Language,
                        title = "دوبله انگلیسی",
                        subtitle = "پخش با صدای دوبله",
                        trailing = {
                            GlassSwitch(checked = dubEnabled, onCheckedChange = { dubEnabled = it })
                        },
                        onClick = { dubEnabled = !dubEnabled }
                    )
                }

                // Watch button (URL / dub parameter logic unchanged)
                GlassButton(
                    text = "تماشا · قسمت $selectedEpisode" + if (dubEnabled) " (دوبله)" else "",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = {
                        val watchUrl = Server2.animeUrl(
                            anilistId = anime.anilistId,
                            episode   = selectedEpisode,
                            dub       = dubEnabled
                        )
                        val label = "${anime.title} قسمت $selectedEpisode" +
                            if (dubEnabled) " (دوبله)" else ""
                        onPlay(watchUrl, label)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AnimePill(text: String) {
    Text(
        text = text,
        color = CinemaMuted,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        modifier = Modifier
            .glassSurface(CinemaShapes.pill, GlassLevel.OnImage)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    )
}
