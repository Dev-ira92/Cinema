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
import androidx.compose.ui.platform.LocalContext
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaWarning
import com.cinema.ui.components.pressable
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.TextSkeleton
import com.cinema.ui.components.GlassErrorPanel
import com.cinema.ui.components.MediaRail
import com.cinema.ui.components.AnimeCard
import com.cinema.data.model.AnimeDetails
import com.cinema.data.AppPrefs
import com.cinema.data.api.AniListApi
import androidx.compose.ui.layout.layout
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.rounded.Download
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.runtime.remember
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
    onPlay: (url: String, title: String) -> Unit,
    onAnimeClick: (AnimeItem) -> Unit = {}
) {
    val context = LocalContext.current
    val subLang = remember { AppPrefs.subtitleLang(context) }
    var selectedEpisode by rememberSaveable { mutableStateOf(1) }
    var dubEnabled      by rememberSaveable { mutableStateOf(false) }
    var details by remember(anime.anilistId) { mutableStateOf<AnimeDetails?>(null) }
    var detailsFailed by remember { mutableStateOf(false) }
    var detailsTry by remember { mutableStateOf(0) }
    var plotExpanded by rememberSaveable { mutableStateOf(false) }
    var plotOverflow by remember { mutableStateOf(false) }
    var showDownload by remember { mutableStateOf(false) }

    LaunchedEffect(anime.anilistId, detailsTry) {
        detailsFailed = false
        val d = AniListApi.details(anime.anilistId)
        details = d
        detailsFailed = d == null
    }

    // Episodes that can really be watched now (airing shows: next episode - 1).
    val maxEpisodes = details?.available?.takeIf { it > 0 }
        ?: anime.episodes.takeIf { it > 0 }
        ?: 12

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

                // Info: status, studio, genres, synopsis
                val d = details
                when {
                    d != null -> AnimeInfoPanel(
                        d = d,
                        expanded = plotExpanded,
                        onToggle = { plotExpanded = !plotExpanded },
                        overflow = plotOverflow,
                        onOverflow = { plotOverflow = it }
                    )
                    detailsFailed -> GlassErrorPanel(
                        message = "اطلاعات انیمه بارگذاری نشد.",
                        title = "خطا در دریافت اطلاعات",
                        onRetry = { detailsTry++ }
                    )
                    else -> GlassPanel { TextSkeleton(lines = 4) }
                }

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
                            dub       = dubEnabled,
                            subLang   = subLang
                        )
                        val label = "${anime.title} قسمت $selectedEpisode" +
                            if (dubEnabled) " (دوبله)" else ""
                        onPlay(watchUrl, label)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                GlassButton(
                    text = "لینک دانلود",
                    icon = Icons.Rounded.Download,
                    style = GlassButtonStyle.Glass,
                    height = 50.dp,
                    onClick = { showDownload = true },
                    modifier = Modifier.fillMaxWidth()
                )

                val recs = details?.recommendations.orEmpty()
                if (recs.isNotEmpty()) {
                    // Body column has 16dp side padding: pull the rail out to the screen edges.
                    MediaRail(
                        title = "انیمه‌های مشابه",
                        items = recs, loading = false, failed = false, onRetry = {},
                        modifier = Modifier.layout { measurable, constraints ->
                            val extra = 16.dp.roundToPx() * 2
                            val p = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
                            layout(constraints.maxWidth, p.height) { p.place(-extra / 2, 0) }
                        }
                    ) { a -> AnimeCard(a, onAnimeClick) }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
    if (showDownload) {
        val watchUrl = Server2.animeUrl(anilistId = anime.anilistId, episode = selectedEpisode, dub = dubEnabled, subLang = subLang)
        DownloadSheet(
            title = anime.title,
            year = anime.year,
            isTv = true,
            imdbId = null,
            lookupDone = true,
            watchUrl = watchUrl,
            playTitle = "${anime.title} قسمت $selectedEpisode" + if (dubEnabled) " (دوبله)" else "",
            onPlay = onPlay,
            onDismiss = { showDownload = false },
            showTorrent = true,
            season = 1,
            episode = selectedEpisode
        )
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

private fun statusText(status: String) = when (status) {
    "RELEASING"        -> "در حال پخش"
    "FINISHED"         -> "پایان‌یافته"
    "NOT_YET_RELEASED" -> "به‌زودی"
    "CANCELLED"        -> "لغوشده"
    "HIATUS"           -> "متوقف‌شده"
    else               -> ""
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimeInfoPanel(
    d: AnimeDetails,
    expanded: Boolean,
    onToggle: () -> Unit,
    overflow: Boolean,
    onOverflow: (Boolean) -> Unit
) {
    GlassPanel {
        val facts = listOf(
            statusText(d.status),
            d.format.replace("_", " "),
            d.studio,
            if (d.durationMin > 0) "${d.durationMin} دقیقه" else "",
            d.season.lowercase().replaceFirstChar { it.uppercase() }
        ).filter { it.isNotBlank() }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            facts.forEach { AnimePill(it) }
        }

        if (d.status == "RELEASING") {
            val next = buildString {
                append("قسمت‌های موجود: ${d.available}")
                if (d.nextEpisode > 0) {
                    append("  ·  قسمت ${d.nextEpisode}")
                    if (d.daysToNext >= 0) append(if (d.daysToNext == 0) " امروز" else " تا ${d.daysToNext} روز دیگر")
                }
            }
            Text(next, color = CinemaSecondary, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 10.dp))
        } else if (d.status == "NOT_YET_RELEASED") {
            Text("هنوز قسمتی منتشر نشده است.", color = CinemaWarning,
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp))
        }

        if (d.genres.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                d.genres.forEach { g ->
                    Text(
                        g, color = CinemaMuted, style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .glassSurface(CinemaShapes.pill, GlassLevel.Subtle)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (d.description.isNotBlank()) {
            GlassSectionHeader("خلاصه داستان", Modifier.padding(top = 14.dp))
            Text(
                text = d.description,
                color = CinemaMuted,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                maxLines = if (expanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!expanded) onOverflow(it.hasVisualOverflow) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            if (overflow || expanded) {
                Text(
                    if (expanded) "نمایش کمتر" else "ادامه مطلب",
                    color = CinemaPrimaryLight,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .pressable(pressedScale = 0.96f, onClick = onToggle)
                )
            }
        }
    }
}
