package com.cinema.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.cinema.ui.components.GlassErrorPanel
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassPersonCard
import com.cinema.ui.components.GlassRatingBadge
import com.cinema.ui.components.GlassSectionHeader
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
import com.cinema.viewmodel.DetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    withContext(Dispatchers.IO) {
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
    onPlay        : (url: String, title: String) -> Unit,
    onPersonClick : (id: Int, name: String) -> Unit,
    onMediaClick  : (MediaItem) -> Unit = {},
    vm            : DetailViewModel = viewModel()
) {
    val context = LocalContext.current
    val state   by vm.state.collectAsStateWithLifecycle()

    // The TMDB key is a fixed project key: it is never editable and never shown.
    val apiKey = remember { AppPrefs.tmdbKey(context) }

    var imdbId     by remember(item) { mutableStateOf(MediaIds.imdbOrNull(item.imdbId)) }
    var lookupDone by remember(item) { mutableStateOf(false) }
    var plotExpanded by rememberSaveable { mutableStateOf(false) }
    var plotOverflow by remember { mutableStateOf(false) }

    // Download-link sheet (torrent/magnet, movies only)
    var showDownload by remember { mutableStateOf(false) }
    var torrents     by remember { mutableStateOf<List<TorrentOption>?>(null) }
    var torrentsBusy by remember { mutableStateOf(false) }
    var torrentsTry  by remember { mutableStateOf(0) }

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

    LaunchedEffect(showDownload, torrentsTry, imdbId) {
        val id = imdbId
        if (showDownload && !item.isTv && id != null) {
            torrentsBusy = true
            torrents = TorrentApi.forMovie(id, item.title)
            torrentsBusy = false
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

    // Load episode list whenever the season changes (TV only)
    LaunchedEffect(item.isTv, selectedSeason, state.details) {
        if (item.isTv && state.details != null) vm.loadSeason(selectedSeason)
    }

    val maxSeasons = details?.numberOfSeasons?.takeIf { it > 0 } ?: 1
    val maxEpisodes = state.episodes.size.takeIf { it > 0 }
        ?: details?.episodeRunTime?.size?.takeIf { it > 0 }
        ?: 24   // sensible fallback when season data not loaded yet

    // Build the player URL — TV needs season+episode in path
    val watchUrl = remember(item.tmdbId, item.isTv, selectedSeason, selectedEpisode) {
        if (item.isTv)
            Server2.tvUrl(item.tmdbId, selectedSeason, selectedEpisode)
        else
            Server2.movieUrl(item.tmdbId)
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
                val ready     = watchUrl != null
                val preparing = !ready && !lookupDone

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
                        val episodeName = state.episodes.getOrNull(selectedEpisode - 1)?.name
                            ?.takeIf { it.isNotBlank() }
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
                    }
                }

                // Watch button
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(
                        text = when {
                            preparing -> "در حال آماده‌سازی…"
                            !ready    -> "در دسترس نیست"
                            item.isTv -> "تماشا · فصل $selectedSeason قسمت $selectedEpisode"
                            else      -> "تماشای فیلم"
                        },
                        onClick = {
                            watchUrl?.let { url ->
                                val epTitle = if (item.isTv)
                                    "${item.title} S${selectedSeason}E${selectedEpisode}"
                                else item.title
                                onPlay(url, epTitle)
                            }
                        },
                        icon = if (ready) Icons.Rounded.PlayArrow else null,
                        enabled = ready,
                        loading = preparing,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!ready && lookupDone) {
                        Text(
                            "پلیر این عنوان پیدا نشد.",
                            color = CinemaHint,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                GlassButton(
                    text = "لینک دانلود",
                    icon = Icons.Rounded.Download,
                    style = GlassButtonStyle.Glass,
                    height = 50.dp,
                    onClick = { torrents = null; torrentsTry++; showDownload = true },
                    modifier = Modifier.fillMaxWidth()
                )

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

                                if (state.overviewIsEnglish) {
                                    Spacer(Modifier.height(8.dp))
                                    GlassButton(
                                        text = when {
                                            state.translating         -> "در حال ترجمه…"
                                            showPersian               -> "نمایش متن اصلی"
                                            state.translation != null -> "نمایش ترجمه فارسی"
                                            else                      -> "ترجمه به فارسی"
                                        },
                                        onClick = vm::toggleTranslation,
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
    if (showDownload) {
        GlassBottomSheet(onDismiss = { showDownload = false }, title = "لینک دانلود") {
            val ctx = LocalContext.current
            val list = torrents
            when {
                item.isTv -> DownloadMessage("لینک دانلود فعلاً فقط برای فیلم‌ها در دسترس است.")
                imdbId == null && !lookupDone -> GlassLoading(label = "در حال آماده‌سازی…")
                imdbId == null -> DownloadMessage("شناسه IMDb این فیلم پیدا نشد.")
                torrentsBusy -> GlassLoading(label = "در حال جستجوی لینک…")
                list == null -> {
                    DownloadMessage("اتصال به منبع دانلود برقرار نشد.")
                    GlassButton(
                        text = "تلاش مجدد",
                        onClick = { torrentsTry++ },
                        style = GlassButtonStyle.Glass,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                list.orEmpty().isEmpty() -> DownloadMessage("برای این فیلم لینکی پیدا نشد.")
                else -> {
                    Text(
                        "با یک برنامه‌ی تورنت (مثل µTorrent یا LibreTorrent) باز می‌شود.",
                        color = CinemaMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    list.orEmpty().forEach { opt ->
                        GlassPanel(
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${opt.quality}  ·  ${opt.type}",
                                        color = CinemaText,
                                        style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Ltr)
                                    )
                                    Text(
                                        "${opt.size}  ·  ${opt.seeds} سید",
                                        color = CinemaHint,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                GlassIconButton(
                                    icon = Icons.Rounded.ContentCopy,
                                    contentDescription = "کپی لینک",
                                    onClick = {
                                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("magnet", opt.magnet))
                                        Toast.makeText(ctx, "لینک کپی شد", Toast.LENGTH_SHORT).show()
                                    }
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Download,
                                    contentDescription = "دانلود ${opt.quality}",
                                    selected = true,
                                    onClick = {
                                        val ok = runCatching {
                                            ctx.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(opt.magnet))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }.isSuccess
                                        if (!ok) Toast.makeText(
                                            ctx, "برنامه‌ی تورنت نصب نیست. لینک را کپی کنید.", Toast.LENGTH_LONG
                                        ).show()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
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
        GlassSectionHeader(title)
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

@Composable
private fun DownloadMessage(text: String) {
    Text(
        text,
        color = CinemaMuted,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
    )
}
