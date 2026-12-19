package com.cinema.ui.screens

import com.cinema.data.I18n
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.cinema.ui.components.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cinema.data.AppPrefs
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.cinema.data.api.Server2
import com.cinema.data.api.TorrentApi
import com.cinema.data.api.TorrentOption
import com.cinema.ui.components.GlassBottomSheet
import com.cinema.ui.components.GlassLoading
import com.cinema.data.api.tmdbImage
import com.cinema.data.api.toMediaItemAs
import com.cinema.data.model.MediaIds
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassErrorPanel
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassPersonCard
import com.cinema.ui.components.GlassRatingBadge
import com.cinema.ui.components.GlassSectionHeader
import com.cinema.ui.components.GlassServerSelector
import com.cinema.ui.components.GlassStepper
import com.cinema.ui.components.MediaRail
import com.cinema.ui.components.PosterCard
import com.cinema.ui.components.TextSkeleton
import com.cinema.ui.components.glassSurface
import com.cinema.ui.components.localizedGenre
import com.cinema.ui.components.pressable
import com.cinema.ui.components.shimmer
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaDimens
import com.cinema.ui.theme.CinemaGold
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaSecondary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText
import com.cinema.ui.theme.CinemaWarning
import com.cinema.viewmodel.DetailViewModel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale

private data class DetailPersonChip(
    val id      : Int,
    val name    : String,
    val subtitle: String,
    val photoUrl: String?
)

private val http = OkHttpClient()

private suspend fun fetchImdbId(tmdbId: String, isTv: Boolean, key: String): String? =
    withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val kind   = if (isTv) "tv" else "movie"
            val bearer = key.startsWith("eyJ")
            val base   = "https://api.themoviedb.org/3/$kind/$tmdbId/external_ids"
            val builder = Request.Builder().url(if (bearer) base else "$base?api_key=$key")
            if (bearer) builder.header("Authorization", "Bearer $key")
            http.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) null
                else MediaIds.imdbOrNull(JSONObject(resp.body?.string().orEmpty()).optString("imdb_id"))
            }
        }.getOrNull()
    }

@Composable
fun DetailScreen(
    item          : MediaItem,
    onBack        : () -> Unit,
    onPlay        : (url: String, title: String, tmdbId: String, isTv: Boolean, season: Int, episode: Int) -> Unit,
    onPersonClick : (id: Int, name: String) -> Unit,
    onMediaClick  : (MediaItem) -> Unit = {},
    vm            : DetailViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state   by vm.state.collectAsStateWithLifecycle()

    // The TMDB key is a fixed project key: it is never editable and never shown.
    val apiKey = remember { AppPrefs.tmdbKey(context) }

    var imdbId     by remember(item) { mutableStateOf(MediaIds.imdbOrNull(item.imdbId)) }
    var lookupDone by remember(item) { mutableStateOf(false) }
    var plotExpanded by rememberSaveable { mutableStateOf(false) }
    var plotOverflow by remember { mutableStateOf(false) }

    var showDownload by remember { mutableStateOf(false) }
    var showSubtitle by remember { mutableStateOf(false) }
    var subtitleTargetLanguage by rememberSaveable { mutableStateOf(AppPrefs.subtitleLang(context)) }
    var subtitleSearchLoading by remember { mutableStateOf(false) }
    var subtitleResults by remember { mutableStateOf<List<com.cinema.data.api.SubtitleFile>>(emptyList()) }
    var subtitleError by remember { mutableStateOf("") }
    var coreLoading by remember { mutableStateOf(false) }
    var coreError by remember { mutableStateOf("") }
    var coreSources by remember { mutableStateOf<List<com.cinema.data.api.CineProResolvedSource>>(emptyList()) }
    var showCoreSources by remember { mutableStateOf(false) }

    val details = state.details

    LaunchedEffect(item.tmdbId, item.imdbId, item.isTv, apiKey) {
        vm.language = AppPrefs.contentLang(context)
        vm.load(item.tmdbId, item.imdbId, item.isTv, apiKey)
    }

    LaunchedEffect(item, apiKey) {
        if (imdbId == null) {
            lookupDone = false
            val tmdb = MediaIds.tmdbOrNull(item.tmdbId)
            if (tmdb != null && apiKey.isNotBlank()) {
                imdbId = fetchImdbId(tmdb, item.isTv, apiKey)
            }
            lookupDone = true
        }
    }

    // Recommendations: TMDB "recommendations", topped up with "similar" when there are few.
    var recs by remember(item) { mutableStateOf<List<MediaItem>>(emptyList()) }
    val detailsId = details?.id
    LaunchedEffect(detailsId) {
        val id = detailsId ?: return@LaunchedEffect
        val type = if (item.isTv) "tv" else "movie"
        val lang = AppPrefs.contentLang(context)
        recs = runCatching {
            val api = com.cinema.data.api.TmdbApi.service
            val first = api.recommendations(type, id, lang, 1).results.orEmpty()
            val all = if (first.size >= 12) first else first + api.similar(type, id, lang, 1).results.orEmpty()
            all.distinctBy { it.id }
                .mapNotNull { it.toMediaItemAs(item.isTv) }
                .filter { it.posterUrl != null && it.tmdbId != item.tmdbId }
                .take(20)
        }.getOrDefault(emptyList())
    }

    // Season / episode state for TV shows
    var selectedSeason  by rememberSaveable { mutableStateOf(1) }
    var selectedEpisode by rememberSaveable { mutableStateOf(1) }
    val subtitleVideoId = remember(item, selectedSeason, selectedEpisode) {
        MediaIds.tmdbOrNull(item.tmdbId)?.toIntOrNull()?.let { id ->
            com.cinema.data.api.VideoId.Tmdb(
                id, if (item.isTv) "tv" else "movie",
                selectedSeason.takeIf { item.isTv }, selectedEpisode.takeIf { item.isTv }
            )
        } ?: com.cinema.data.api.VideoId.ReleaseName(
            if (item.isTv) "${item.title} S${selectedSeason}E${selectedEpisode}" else item.title
        )
    }

    // Load episode list whenever the season changes (TV only)
    LaunchedEffect(item.isTv, selectedSeason, state.details) {
        if (item.isTv && state.details != null) vm.loadSeason(selectedSeason)
    }

    // Real season / episode counts from TMDB (specials = season 0 are skipped).
    val seasonInfos = details?.seasons.orEmpty()
        .filter { (it.seasonNumber ?: 0) > 0 && (it.episodeCount ?: 0) > 0 }
        .sortedBy { it.seasonNumber }
    val maxSeasons = seasonInfos.lastOrNull()?.seasonNumber
        ?: details?.numberOfSeasons?.takeIf { it > 0 } ?: 1
    var latestAiredSeason by remember(item) { mutableStateOf(0) }
    var latestAiredEpisode by remember(item) { mutableStateOf(0) }
    var latestAiredName by remember(item) { mutableStateOf("") }
    var latestAiredDate by remember(item) { mutableStateOf("") }

    // Check the newest aired episode when opening a show. Only recent seasons are queried.
    LaunchedEffect(details?.id, item.isTv, apiKey) {
        if (!item.isTv || details == null || seasonInfos.isEmpty()) return@LaunchedEffect
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())
        val api = com.cinema.data.api.TmdbApi.service
        val seasonsToCheck = seasonInfos.sortedByDescending { it.seasonNumber }.take(4)
        for (seasonInfo in seasonsToCheck) {
            val seasonNumber = seasonInfo.seasonNumber ?: continue
            val aired: com.cinema.data.api.TmdbEpisode? = runCatching {
                val seasonData: com.cinema.data.api.TmdbSeason = api.season(
                    details.id ?: return@runCatching null,
                    seasonNumber,
                    vm.language
                )
                seasonData.episodes.orEmpty()
                    .filter { episode ->
                        val date = episode.airDate
                        !date.isNullOrBlank() && date <= today && (episode.episodeNumber ?: 0) > 0
                    }
                    .maxByOrNull { episode -> episode.episodeNumber ?: 0 }
            }.getOrNull()
            if (aired != null) {
                latestAiredSeason = seasonNumber
                latestAiredEpisode = aired.episodeNumber ?: 0
                latestAiredName = aired.name.orEmpty()
                latestAiredDate = aired.airDate.orEmpty()
                com.cinema.data.SeriesTracker.updateLatest(
                    context, item, latestAiredSeason, latestAiredEpisode,
                    latestAiredName, latestAiredDate
                )
                break
            }
        }
    }

    val trackedSeries = if (item.isTv) com.cinema.data.SeriesTracker.find(item) else null
    val maxEpisodes = seasonInfos.firstOrNull { it.seasonNumber == selectedSeason }?.episodeCount
        ?: state.episodes.size.takeIf { it > 0 }
        ?: 24   // only when TMDB gave no counts at all
    val currentEpisode = state.episodes.firstOrNull { it.episodeNumber == selectedEpisode }
    val todayText = remember { java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date()) }
    val notAired = item.isTv &&
        currentEpisode?.airDate?.takeIf { it.isNotBlank() }?.let { it > todayText } == true

    // Keep the selected episode visible in the quick-pick row.
    val episodeChips = rememberLazyListState()
    LaunchedEffect(selectedSeason, selectedEpisode) {
        episodeChips.animateScrollToItem((selectedEpisode - 1).coerceAtLeast(0))
    }

    // Build the player URL — TV needs season+episode in path
    // Play source: five legacy embeds, two optional backends, direct CineSu, then Torrent.
    val coreSource = Server2.servers.size
    val vidSrcScraperSource = coreSource + 1
    val cineSuSource = vidSrcScraperSource + 1
    val vidApiSource = cineSuSource + 1
    val torrentSource = vidApiSource + 1
    var source by rememberSaveable { mutableStateOf(AppPrefs.playSource(context).coerceIn(0, torrentSource)) }
    var sheetTab by remember { mutableStateOf(0) }
    val subLang = remember { AppPrefs.subtitleLang(context) }

    fun urlFor(index: Int): String? =
        if (item.isTv) Server2.tvUrlFor(index, item.tmdbId, selectedSeason, selectedEpisode, subLang, imdbId)
        else Server2.movieUrlFor(index, item.tmdbId, subLang, imdbId)
    // The Download sheet uses Cinezo, the legacy provider whose video link can be extracted.
    val chosenServerUrl = when {
        source == coreSource -> "cinepro-core"
        source == vidSrcScraperSource -> "vidsrc-scraper"
        source == vidApiSource -> "vidapi-native"
        source == cineSuSource -> if (item.isTv) {
            com.cinema.data.api.CineSuClient.tvUrl(MediaIds.tmdbOrNull(item.tmdbId), selectedSeason, selectedEpisode)
        } else {
            com.cinema.data.api.CineSuClient.movieUrl(MediaIds.tmdbOrNull(item.tmdbId))
        }
        source < coreSource -> urlFor(source)
        else -> null
    }
    // Torrent downloads keep using the extractable Cinezo source when needed.
    val watchUrl = remember(item.tmdbId, item.isTv, selectedSeason, selectedEpisode, subLang, source) {
        urlFor(if (source < coreSource) source else Server2.extractableIndex)
    }

    val directors = remember(details) {
        if (item.isTv) {
            details?.createdBy.orEmpty().mapNotNull { c ->
                c.id?.let { DetailPersonChip(it, c.name.orEmpty(), "سازنده", tmdbImage(c.profilePath, "w185")) }
            }
        } else {
            details?.credits?.crew.orEmpty()
                .filter { it.job == "Director" }
                .distinctBy { it.id }
                .mapNotNull { c ->
                    c.id?.let { DetailPersonChip(it, c.name.orEmpty(), "کارگردان", tmdbImage(c.profilePath, "w185")) }
                }
        }
    }

    val cast = remember(details) {
        details?.credits?.cast.orEmpty().take(15).mapNotNull { c ->
            c.id?.let { DetailPersonChip(it, c.name.orEmpty(), c.character.orEmpty(), tmdbImage(c.profilePath, "w185")) }
        }
    }

    val year = item.year.ifBlank {
        (details?.releaseDate ?: details?.firstAirDate).orEmpty().take(4)
    }
    val rating = details?.voteAverage?.takeIf { it > 0 }
        ?.let { String.format(Locale.US, "%.1f", it) }
        ?: item.rating.ifBlank { null }
    val runtime = (details?.runtime ?: details?.episodeRunTime?.firstOrNull())
        ?.takeIf { it > 0 }?.let { "$it دقیقه" }
    val seasons = if (item.isTv) details?.numberOfSeasons?.takeIf { it > 0 }?.let { "$it فصل" } else null
    val genres  = details?.genres.orEmpty().mapNotNull { it.name }
        .ifEmpty { item.genre.split(",").map { it.trim() }.filter { it.isNotBlank() } }
    val trailer = remember(details) {
        details?.videos?.results.orEmpty()
            .filter { it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank() }
            .sortedWith(compareByDescending<com.cinema.data.api.TmdbVideo> { it.type.equals("Trailer", true) }
                .thenByDescending { it.official == true })
            .firstOrNull()
    }
    val originalTitle = (details?.originalTitle ?: details?.originalName)
        ?.takeIf { it.isNotBlank() && !it.equals(item.title, ignoreCase = true) }

    val heroHeight = (LocalConfiguration.current.screenHeightDp * 0.52f).coerceIn(300f, 480f).dp
    val heroUrl = remember(item.posterUrl) { item.posterUrl?.replace("/w342/", "/w780/") }

    CinemaBackdrop(Modifier.fillMaxSize()) {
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
                if (heroUrl != null) {
                    AsyncImage(
                        model              = heroUrl,
                        contentDescription = null,
                        contentScale       = ContentScale.Crop,
                        alignment          = Alignment.TopCenter,
                        modifier           = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x88000000),
                                0.30f to Color.Transparent,
                                0.62f to CinemaBackground.copy(alpha = 0.70f),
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

                // Heart: add to / remove from "my list"
                val isFavorite = com.cinema.data.Favorites.contains(item)
                GlassIconButton(
                    icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",
                    onClick = {
                        val saved = com.cinema.data.Favorites.toggle(context, item)
                        android.widget.Toast.makeText(
                            context, if (saved) "به علاقه‌مندی‌ها اضافه شد" else "از علاقه‌مندی‌ها حذف شد",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    },
                    selected = isFavorite,
                    level = GlassLevel.OnImage,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(8.dp)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text  = if (item.isTv) "سریال" else "فیلم",
                        color = CinemaSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text     = item.title,
                        color    = CinemaText,
                        style    = MaterialTheme.typography.headlineMedium.copy(textDirection = TextDirection.Content),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier              = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rating?.let { GlassRatingBadge(it) }
                        year.ifBlank { null }?.let { InfoPill(it, onImage = true) }
                        runtime?.let { InfoPill(it, onImage = true) }
                        seasons?.let { InfoPill(it, onImage = true) }
                    }
                }
            }

            // ── Body ─────────────────────────────────────────────────────────
            Column(
                modifier = Modifier
                    .widthIn(max = CinemaDimens.contentMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                val chosenUrl = if (source == torrentSource) "torrent" else chosenServerUrl
                val ready = chosenUrl != null && !notAired && when (source) {
                    vidApiSource -> MediaIds.tmdbOrNull(item.tmdbId) != null
                    coreSource -> com.cinema.data.api.CineProCoreClient.isConfigured(context)
                    vidSrcScraperSource -> com.cinema.data.api.VidSrcScraperClient.isConfigured(context)
                    else -> true
                }
                val preparing = coreLoading

                if (source == coreSource && !com.cinema.data.api.CineProCoreClient.isConfigured(context)) {
                    Text("برای فعال‌کردن این منبع، آدرس CinePro Core را در تنظیمات ← پخش وارد کن.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                }
                if (source == vidSrcScraperSource && !com.cinema.data.api.VidSrcScraperClient.isConfigured(context)) {
                    Text("برای فعال‌کردن این منبع، آدرس VidSrc Scraper را در تنظیمات ← پخش وارد کن.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                }
                if ((source == coreSource || source == vidSrcScraperSource || source == vidApiSource) && coreError.isNotBlank()) {
                    Text(coreError, color = CinemaRed, style = MaterialTheme.typography.bodySmall)
                }

                // Follow a TV show and surface newly aired episodes.
                if (item.isTv && details != null) {
                    val tracked = com.cinema.data.SeriesTracker.find(item)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(
                            label = if (tracked == null) "دنبال کردن سریال" else "دنبال‌شده · لغو پیگیری",
                            selected = tracked != null,
                            onClick = {
                                if (tracked == null) {
                                    com.cinema.data.SeriesTracker.follow(
                                        context, item, latestAiredSeason, latestAiredEpisode,
                                        latestAiredName, latestAiredDate
                                    )
                                    android.widget.Toast.makeText(context, "سریال به فهرست پیگیری اضافه شد", android.widget.Toast.LENGTH_SHORT).show()
                                } else {
                                    com.cinema.data.SeriesTracker.unfollow(context, item)
                                    android.widget.Toast.makeText(context, "پیگیری سریال لغو شد", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                        tracked?.let { entry ->
                            if (entry.hasNewEpisode) {
                                GlassPanel(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                                    Text(
                                        text = "قسمت جدید منتشر شده: فصل ${entry.latestSeason} · قسمت ${entry.latestEpisode}" +
                                            (entry.latestName.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""),
                                        color = CinemaSecondary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (entry.latestAirDate.isNotBlank()) {
                                        Text("تاریخ انتشار: ${entry.latestAirDate}", color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                                    }
                                    GlassChip("علامت‌گذاری به‌عنوان دیده‌شده", false, {
                                        com.cinema.data.SeriesTracker.markCaughtUp(context, item)
                                    })
                                }
                            } else {
                                Text("این سریال در فهرست پیگیری شماست.", color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Season / episode selector (TV only)
                if (item.isTv && details != null) {
                    GlassPanel(contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 14.dp, horizontal = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            GlassStepper(
                                label = "فصل",
                                valueText = "$selectedSeason",
                                onDecrement = { if (selectedSeason > 1) { selectedSeason--; selectedEpisode = 1 } },
                                onIncrement = { if (selectedSeason < maxSeasons) { selectedSeason++; selectedEpisode = 1 } },
                                canDecrement = selectedSeason > 1,
                                canIncrement = selectedSeason < maxSeasons
                            )
                            GlassStepper(
                                label = "قسمت",
                                valueText = "$selectedEpisode",
                                onDecrement = { if (selectedEpisode > 1) selectedEpisode-- },
                                onIncrement = { if (selectedEpisode < maxEpisodes) selectedEpisode++ },
                                canDecrement = selectedEpisode > 1,
                                canIncrement = selectedEpisode < maxEpisodes
                            )
                        }
                        val episodeName = currentEpisode?.name?.takeIf { it.isNotBlank() }
                        if (state.episodesLoading) {
                            Spacer(Modifier.height(10.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth(0.5f)
                                    .height(12.dp)
                                    .align(Alignment.CenterHorizontally)
                                    .shimmer(CinemaShapes.pill)
                            )
                        } else if (episodeName != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = episodeName,
                                color = CinemaSecondary,
                                style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Content),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (notAired) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "این قسمت هنوز پخش نشده است (${currentEpisode?.airDate}).",
                                color = CinemaWarning,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            state = episodeChips,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(maxEpisodes, key = { it }) { index ->
                                val ep = index + 1
                                GlassChip(label = "$ep", selected = ep == selectedEpisode, onClick = { selectedEpisode = ep })
                            }
                        }
                    }
                }

                // Source picker + watch button
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPanel(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("انتخاب سرور پخش", color = CinemaText, style = MaterialTheme.typography.titleSmall)
                                Text("برای تغییر منبع، گزینه دلخواه را انتخاب کن", color = CinemaMuted,
                                    style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = when (source) {
                                    torrentSource -> "تورنت"
                                    vidApiSource -> "VidApi · مستقیم"
                                    cineSuSource -> "CineSu · مستقیم"
                                    coreSource -> "پرووایدرها"
                                    vidSrcScraperSource -> "VidSrc Scraper"
                                    else -> Server2.servers.getOrNull(source)?.label.orEmpty()
                                },
                                color = CinemaGold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        val labels = Server2.servers.map { it.label } + "CinePro Core" + "VidSrc Scraper" + "CineSu · APK" + "VidApi · APK" + "تورنت"
                        GlassServerSelector(
                            labels = labels,
                            selectedIndex = source,
                            onSelect = { index ->
                                source = index
                                AppPrefs.setPlaySource(context, index)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    GlassButton(
                        text = when {
                            preparing -> "در حال دریافت منابع…"
                            notAired  -> "هنوز پخش نشده"
                            !ready    -> "در دسترس نیست"
                            source == torrentSource -> "پخش از تورنت"
                            item.isTv -> "تماشا · فصل $selectedSeason قسمت $selectedEpisode"
                            else      -> "تماشای فیلم"
                        },
                        onClick = {
                            if (source == torrentSource) {
                                sheetTab = 1
                                showDownload = true
                            } else if (source == coreSource || source == vidSrcScraperSource || source == vidApiSource) {
                                if (!coreLoading) scope.launch {
                                    coreLoading = true; coreError = ""; coreSources = emptyList()
                                    val tmdb = MediaIds.tmdbOrNull(item.tmdbId).orEmpty()
                                    val result = when (source) {
                                        coreSource -> com.cinema.data.api.CineProCoreClient.resolve(context, tmdb, item.isTv, selectedSeason, selectedEpisode)
                                        vidSrcScraperSource -> com.cinema.data.api.VidSrcScraperClient.resolve(context, tmdb, item.isTv, selectedSeason, selectedEpisode)
                                        else -> com.cinema.data.api.VidApiPlaybackClient.resolve(tmdb, item.isTv, selectedSeason, selectedEpisode)
                                    }
                                    result.onSuccess { coreSources = it; showCoreSources = true }
                                        .onFailure {
                                            coreError = it.message ?: "دریافت منابع ناموفق بود."
                                            // Still open the provider list so the per-provider reasons are visible.
                                            if (source == coreSource) showCoreSources = true
                                        }
                                    coreLoading = false
                                }
                            } else {
                                chosenUrl?.let { url ->
                                    val epTitle = if (item.isTv)
                                        "${item.title} S${selectedSeason}E${selectedEpisode}"
                                    else item.title
                                    onPlay(url, epTitle, item.tmdbId.orEmpty(), item.isTv, selectedSeason, selectedEpisode)
                                }
                            }
                        },
                        icon = if (ready) Icons.Rounded.PlayArrow else null,
                        enabled = ready,
                        loading = preparing,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (source != torrentSource && chosenUrl == null) {
                        Text(
                            "پلیر این عنوان پیدا نشد.",
                            color = CinemaHint,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Keep the two secondary actions together to reduce vertical scrolling.
                // Weighted buttons remain equal-width on narrow phones and tablets.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassButton(
                        text = "دانلود",
                        icon = Icons.Rounded.Download,
                        style = GlassButtonStyle.Glass,
                        height = 48.dp,
                        onClick = { sheetTab = 0; showDownload = true },
                        modifier = Modifier.weight(1f)
                    )
                    GlassButton(
                        text = "زیرنویس",
                        icon = Icons.Rounded.Translate,
                        style = GlassButtonStyle.Glass,
                        height = 48.dp,
                        onClick = {
                            val repository = com.cinema.data.api.SubtitleRepository(appContext = context.applicationContext)
                            subtitleResults = repository.saved(context, subtitleVideoId)
                            subtitleError = ""
                            showSubtitle = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                trailer?.let { video ->
                    GlassButton(
                        text = "تماشای تریلر${video.name?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}",
                        icon = Icons.Rounded.PlayArrow,
                        style = GlassButtonStyle.Glass,
                        height = 48.dp,
                        onClick = {
                            val url = "https://www.youtube.com/watch?v=${video.key}"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                .onFailure { Toast.makeText(context, "امکان بازکردن تریلر وجود ندارد.", Toast.LENGTH_SHORT).show() }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (genres.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        genres.forEach { InfoPill(localizedGenre(it)) }
                    }
                }

                when {
                    state.loading -> GlassPanel { TextSkeleton(lines = 4) }

                    state.error != null -> GlassErrorPanel(
                        message = state.error.orEmpty(),
                        title   = "اطلاعات بارگذاری نشد",
                        onRetry = { vm.retry(item.tmdbId, item.imdbId, item.isTv, apiKey) }
                    )

                    details != null -> {
                        details.tagline?.takeIf { it.isNotBlank() }?.let {
                            Text(
                                "\u201c$it\u201d",
                                color = CinemaGold,
                                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        val metadata = listOfNotNull(
                            originalTitle?.let { "عنوان اصلی: $it" },
                            details.status?.takeIf { it.isNotBlank() }?.let { "وضعیت: $it" },
                            details.productionCountries.orEmpty().mapNotNull { it.name?.takeIf(String::isNotBlank) }
                                .takeIf { it.isNotEmpty() }?.joinToString("، ")?.let { "کشور: $it" },
                            details.productionCompanies.orEmpty().mapNotNull { it.name?.takeIf(String::isNotBlank) }
                                .distinct().take(4).takeIf { it.isNotEmpty() }?.joinToString("، ")?.let { "شرکت سازنده: $it" },
                            details.spokenLanguages.orEmpty().mapNotNull { (it.englishName ?: it.name)?.takeIf(String::isNotBlank) }
                                .distinct().takeIf { it.isNotEmpty() }?.joinToString("، ")?.let { "زبان‌ها: $it" },
                            details.voteCount?.takeIf { it > 0 }?.let { "تعداد رأی‌ها: $it" },
                            details.budget?.takeIf { it > 0 }?.let { "بودجه: ${String.format(Locale.US, "%,d", it)} دلار" },
                            details.revenue?.takeIf { it > 0 }?.let { "فروش: ${String.format(Locale.US, "%,d", it)} دلار" }
                        )
                        if (metadata.isNotEmpty()) {
                            GlassPanel {
                                GlassSectionHeader("اطلاعات تکمیلی")
                                Spacer(Modifier.height(8.dp))
                                metadata.forEach { line ->
                                    Text(
                                        text = line,
                                        color = CinemaMuted,
                                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        val overview = state.overview
                        if (overview != null) {
                            val showPersian = state.showTranslation && state.translation != null
                            val shown       = if (showPersian) state.translation.orEmpty() else overview
                            val rtl         = showPersian || !state.overviewIsEnglish

                            GlassPanel {
                                GlassSectionHeader("خلاصه داستان")
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text      = shown,
                                    color     = CinemaMuted,
                                    style     = MaterialTheme.typography.bodyMedium.copy(
                                        textDirection = if (rtl) TextDirection.Content else TextDirection.Ltr
                                    ),
                                    textAlign = TextAlign.Start,
                                    maxLines  = if (plotExpanded) Int.MAX_VALUE else 5,
                                    overflow  = TextOverflow.Ellipsis,
                                    onTextLayout = { if (!plotExpanded) plotOverflow = it.hasVisualOverflow },
                                    modifier  = Modifier.fillMaxWidth()
                                )
                                if (plotOverflow || plotExpanded) {
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .pressable(role = Role.Button, pressedScale = 0.96f) { plotExpanded = !plotExpanded },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            if (plotExpanded) "نمایش کمتر" else "ادامه مطلب",
                                            color = CinemaPrimaryLight,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Icon(
                                            if (plotExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = CinemaPrimaryLight,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                val translateTl = AppPrefs.translateLang(context)
                                val translateLabel = I18n.languages.firstOrNull { it.code == translateTl }?.label ?: translateTl
                                val canTranslate = if (state.overviewIsEnglish) translateTl != "en"
                                    else !AppPrefs.contentLang(context).startsWith(translateTl)
                                if (canTranslate) {
                                    Spacer(Modifier.height(8.dp))
                                    GlassButton(
                                        text = when {
                                            state.translating         -> "در حال ترجمه…"
                                            showPersian               -> "نمایش متن اصلی"
                                            state.translation != null -> "نمایش ترجمه ($translateLabel)"
                                            else                      -> "ترجمه به $translateLabel"
                                        },
                                        onClick = { vm.toggleTranslation(translateTl) },
                                        icon = Icons.Rounded.Translate,
                                        style = GlassButtonStyle.Glass,
                                        enabled = !state.translating,
                                        loading = state.translating,
                                        height = 46.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                state.translateError?.let {
                                    Spacer(Modifier.height(6.dp))
                                    Text("ترجمه انجام نشد. بعداً دوباره تلاش کنید.", color = CinemaRed, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        PeopleSection(
                            title   = if (item.isTv) "سازندگان" else "کارگردان",
                            people  = directors,
                            onClick = onPersonClick
                        )
                        PeopleSection(title = "بازیگران", people = cast, onClick = onPersonClick)

                        if (recs.isNotEmpty()) {
                            // The body column already has 16dp side padding: pull the rail out to the screen edges.
                            MediaRail(
                                title = if (item.isTv) "سریال‌های مشابه" else "فیلم‌های پیشنهادی",
                                items = recs, loading = false, failed = false, onRetry = {},
                                modifier = Modifier.layout { measurable, constraints ->
                                    val extra = 16.dp.roundToPx() * 2
                                    val p = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra, minWidth = constraints.maxWidth + extra))
                                    layout(constraints.maxWidth, p.height) { p.place(-extra / 2, 0) }
                                }
                            ) { rec -> PosterCard(rec, onMediaClick) }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
    if (showSubtitle) {
        GlassBottomSheet(onDismiss = { showSubtitle = false }, title = "جست‌وجوی زیرنویس") {
            Text(
                "جست‌وجوی مستقیم زیرنویس از The SubtitleDB؛ بدون API Key و بدون دریافت فایل فیلم یا صوت.",
                color = CinemaMuted, style = MaterialTheme.typography.bodySmall
            )
            Text("زبان زیرنویس", color = CinemaText, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                I18n.languages.forEach { lang ->
                    GlassChip(lang.label, subtitleTargetLanguage == lang.code, {
                        subtitleTargetLanguage = lang.code
                        AppPrefs.setSubtitleLang(context, lang.code)
                    })
                }
            }
            GlassButton(
                text = if (subtitleSearchLoading) "در حال جست‌وجو در TSDB…" else "جست‌وجوی زیرنویس",
                icon = Icons.Rounded.Download,
                loading = subtitleSearchLoading,
                enabled = !subtitleSearchLoading,
                onClick = {
                    subtitleSearchLoading = true
                    subtitleError = ""
                    subtitleResults = emptyList()
                    scope.launch {
                        try {
                            val repository = com.cinema.data.api.SubtitleRepository(appContext = context.applicationContext)
                            val releaseHint = if (item.isTv) {
                                "${item.title} S${selectedSeason.toString().padStart(2, '0')}E${selectedEpisode.toString().padStart(2, '0')}"
                            } else item.title
                            repository.searchAndDownload(
                                context, subtitleVideoId, subtitleTargetLanguage,
                                releaseHint = releaseHint
                            )
                            // Refresh from the persistent library so earlier downloads remain visible.
                            subtitleResults = repository.saved(context, subtitleVideoId)
                            if (subtitleResults.isEmpty()) subtitleError = "زیرنویسی پیدا نشد یا اتصال اینترنت در دسترس نیست."
                        } catch (_: Exception) {
                            subtitleError = "جست‌وجوی زیرنویس انجام نشد. دوباره تلاش کن."
                        } finally { subtitleSearchLoading = false }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (subtitleError.isNotBlank()) Text(subtitleError, color = CinemaRed, style = MaterialTheme.typography.bodySmall)
            subtitleResults.forEach { sub ->
                GlassPanel {
                    Text(sub.releaseName.ifBlank { "زیرنویس ${sub.language.uppercase()}" }, color = CinemaText, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "زبان: ${I18n.languages.firstOrNull { it.code == sub.language }?.label ?: sub.language.uppercase()} · TSDB",
                        color = CinemaMuted, style = MaterialTheme.typography.labelSmall
                    )
                    Text("دانلود شد و در منوی زیرنویس پلیر قابل انتخاب است.", color = CinemaHint, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (showCoreSources && source == coreSource) {
        ProviderSheet(
            tmdb = MediaIds.tmdbOrNull(item.tmdbId).orEmpty(),
            isTv = item.isTv,
            season = selectedSeason,
            episode = selectedEpisode,
            onDismiss = { showCoreSources = false },
            onPick = { resolved ->
                showCoreSources = false
                val epTitle = if (item.isTv) "${item.title} S${selectedSeason}E${selectedEpisode}" else item.title
                onPlay(resolved.url, epTitle, item.tmdbId.orEmpty(), item.isTv, selectedSeason, selectedEpisode)
            }
        )
    }
    if (showCoreSources && source != coreSource) {
        GlassBottomSheet(onDismiss = { showCoreSources = false }, title = "منابع ${when (source) { vidSrcScraperSource -> "VidSrc Scraper"; vidApiSource -> "VidApi"; else -> "CinePro Core" }} · ${coreSources.size}") {
            coreSources.forEach { resolved ->
                GlassPanel(onClick = {
                    showCoreSources = false
                    if (source == vidApiSource) {
                        com.cinema.data.api.PlaybackRequestHeaders.register(resolved.url, mapOf(
                            "Referer" to com.cinema.data.api.VidApiPlaybackClient.REFERER,
                            "Origin" to com.cinema.data.api.VidApiPlaybackClient.ORIGIN,
                            "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36"
                        ))
                    }
                    if (source == vidSrcScraperSource) {
                        runCatching { java.net.URI(resolved.url).host }.getOrNull()?.let {
                            AppPrefs.rememberBackendStreamHost(context, it)
                        }
                    }
                    val epTitle = if (item.isTv) "${item.title} S${selectedSeason}E${selectedEpisode}" else item.title
                    onPlay(resolved.url, epTitle, item.tmdbId.orEmpty(), item.isTv, selectedSeason, selectedEpisode)
                }) {
                    Text(resolved.provider, color = CinemaText, style = MaterialTheme.typography.titleSmall)
                    Text("${resolved.quality} · ${resolved.type.uppercase()}", color = CinemaMuted, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (showDownload) {
        DownloadSheet(
            title = item.title,
            year = item.year,
            isTv = item.isTv,
            imdbId = imdbId,
            lookupDone = lookupDone,
            serverUrls = Server2.servers.indices.map { urlFor(it) },
            initialServer = if (source < coreSource) source else Server2.extractableIndex,
            playTitle = if (item.isTv) "${item.title} S${selectedSeason}E${selectedEpisode}" else item.title,
            onPlay = { url, title ->
                onPlay(
                    url,
                    title,
                    MediaIds.tmdbOrNull(item.tmdbId).orEmpty(),
                    item.isTv,
                    if (item.isTv) selectedSeason else 0,
                    if (item.isTv) selectedEpisode else 0
                )
            },
            onDismiss = { showDownload = false },
            initialTab = sheetTab,
            season = if (item.isTv) selectedSeason else null,
            episode = if (item.isTv) selectedEpisode else null
        )
    }
}

@Composable
private fun InfoPill(text: String, onImage: Boolean = false) {
    Text(
        text  = text,
        color = if (onImage) CinemaText else CinemaMuted,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        modifier = Modifier
            .glassSurface(CinemaShapes.pill, if (onImage) GlassLevel.OnImage else GlassLevel.Subtle)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    )
}

@Composable
private fun PeopleSection(
    title  : String,
    people : List<DetailPersonChip>,
    onClick: (id: Int, name: String) -> Unit
) {
    if (people.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassSectionHeader(
            title = title,
            trailing = {
                Text(
                    text = people.size.toString(),
                    color = CinemaGold,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .glassSurface(CinemaShapes.pill, GlassLevel.Subtle)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        )
        // No item key: the same person can appear twice in a credit list.
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(people) { person ->
                GlassPersonCard(
                    name     = person.name,
                    subtitle = person.subtitle,
                    photoUrl = person.photoUrl,
                    onClick  = { onClick(person.id, person.name) }
                )
            }
        }
    }
}
