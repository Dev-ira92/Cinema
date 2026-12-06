package com.cinema.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.cinema.data.AppPrefs
import com.cinema.data.api.EmbedServer
import com.cinema.data.api.EmbedServers
import com.cinema.data.api.tmdbImage
import com.cinema.data.model.MediaIds
import com.cinema.data.model.MediaItem
import com.cinema.ui.theme.*
import com.cinema.viewmodel.DetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale

private data class PersonChip(
    val id      : Int,
    val name    : String,
    val subtitle: String,
    val photoUrl: String?,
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
    vm            : DetailViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state   by vm.state.collectAsStateWithLifecycle()

    var apiKey     by remember { mutableStateOf(AppPrefs.tmdbKey(context)) }
    var editingKey by remember { mutableStateOf(false) }
    var imdbId     by remember(item) { mutableStateOf(MediaIds.imdbOrNull(item.imdbId)) }
    var lookupDone by remember(item) { mutableStateOf(false) }

    // ── Server + episode ─────────────────────────────────────────────────────
    var selectedServer by remember { mutableStateOf(EmbedServers.DEFAULT) }
    var season         by rememberSaveable { mutableIntStateOf(1) }
    var episode        by rememberSaveable { mutableIntStateOf(1) }

    // ── Subtitle state (loaded from prefs, editable inline) ──────────────────
    var subLang    by remember { mutableStateOf(AppPrefs.subtitleLang(context))    }
    var subSize    by remember { mutableIntStateOf(AppPrefs.subtitleSize(context)) }
    var subFont    by remember { mutableStateOf(AppPrefs.subtitleFont(context))    }
    var showSubPanel by remember { mutableStateOf(false) }

    val subParams = remember(subLang, subSize, subFont) {
        AppPrefs.loadSubtitleParams(context).copy(lang = subLang, fontSize = subSize, font = subFont)
    }

    val details = state.details

    LaunchedEffect(item.tmdbId, item.imdbId, item.isTv, apiKey) {
        vm.load(item.tmdbId, item.imdbId, item.isTv, apiKey)
    }
    LaunchedEffect(item, apiKey) {
        if (imdbId == null) {
            lookupDone = false
            val tmdb = MediaIds.tmdbOrNull(item.tmdbId)
            if (tmdb != null && apiKey.isNotBlank())
                imdbId = fetchImdbId(tmdb, item.isTv, apiKey)
            lookupDone = true
        }
    }

    val watchUrl = remember(item.tmdbId, item.isTv, selectedServer, season, episode, subParams) {
        selectedServer.watchUrl(item.tmdbId, item.isTv, season, episode, subParams)
    }

    val directors = remember(details) {
        if (item.isTv) details?.createdBy.orEmpty().mapNotNull { c ->
            c.id?.let { PersonChip(it, c.name.orEmpty(), "Creator", tmdbImage(c.profilePath, "w185")) }
        } else details?.credits?.crew.orEmpty()
            .filter { it.job == "Director" }.distinctBy { it.id }
            .mapNotNull { c ->
                c.id?.let { PersonChip(it, c.name.orEmpty(), "Director", tmdbImage(c.profilePath, "w185")) }
            }
    }
    val cast = remember(details) {
        details?.credits?.cast.orEmpty().take(15).mapNotNull { c ->
            c.id?.let { PersonChip(it, c.name.orEmpty(), c.character.orEmpty(), tmdbImage(c.profilePath, "w185")) }
        }
    }

    val year    = item.year.ifBlank { (details?.releaseDate ?: details?.firstAirDate).orEmpty().take(4) }
    val rating  = details?.voteAverage?.takeIf { it > 0 }?.let { String.format(Locale.US, "%.1f", it) } ?: item.rating.ifBlank { null }
    val runtime = (details?.runtime ?: details?.episodeRunTime?.firstOrNull())?.takeIf { it > 0 }?.let { "$it min" }
    val seasons = if (item.isTv) details?.numberOfSeasons?.takeIf { it > 0 }?.let { "$it seasons" } else null
    val genres  = details?.genres.orEmpty().mapNotNull { it.name }
        .ifEmpty { item.genre.split(",").map { it.trim() }.filter { it.isNotBlank() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBackground)
            .verticalScroll(rememberScrollState())
    ) {

        // ── Hero ─────────────────────────────────────────────────────────────
        Box(modifier = Modifier.fillMaxWidth().height(380.dp).background(CinemaCard)) {
            if (item.posterUrl != null) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color(0x55000000), 0.4f to Color.Transparent,
                        0.72f to CinemaBackground.copy(0.88f), 1f to CinemaBackground
                    )
                )
            )
            Box(
                modifier = Modifier.statusBarsPadding().padding(12.dp).size(42.dp)
                    .clip(CircleShape).background(Color(0x99000000)).clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = CinemaText) }

            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    if (item.isTv) "TV SERIES" else "MOVIE",
                    color = CinemaPrimary,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(item.title, color = CinemaText, style = MaterialTheme.typography.headlineMedium,
                    maxLines = 3, overflow = TextOverflow.Ellipsis)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rating?.let { Pill("★ $it", accent = true) }
                    year.ifBlank { null }?.let { Pill(it) }
                    runtime?.let { Pill(it) }
                    seasons?.let { Pill(it) }
                }
            }
        }

        // ── Action area ───────────────────────────────────────────────────────
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // ── Server chips ─────────────────────────────────────────────────
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmbedServers.ALL.forEach { server ->
                    ServerChip(
                        server   = server,
                        selected = server.id == selectedServer.id,
                        onClick  = { selectedServer = server }
                    )
                }
            }

            // ── Season / episode (TV) ────────────────────────────────────────
            if (item.isTv) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    Stepper("Season", season, min = 1,
                        onMinus = { if (season > 1) { season--; episode = 1 } },
                        onPlus  = { season++ })
                    Stepper("Episode", episode, min = 1,
                        onMinus = { if (episode > 1) episode-- },
                        onPlus  = { episode++ })
                }
            }

            // ── Play + Download row ───────────────────────────────────────────
            val ready     = watchUrl != null
            val preparing = !ready && !lookupDone

            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                // Play
                Button(
                    onClick  = { watchUrl?.let { onPlay(it, item.title) } },
                    enabled  = ready,
                    shape    = RoundedCornerShape(28.dp),
                    colors   = ButtonDefaults.buttonColors(
                        containerColor         = CinemaPrimary,
                        contentColor           = CinemaOnPrimary,
                        disabledContainerColor = CinemaCard,
                        disabledContentColor   = CinemaHint,
                    ),
                    modifier = Modifier.weight(1f).height(54.dp)
                ) {
                    if (preparing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = CinemaHint)
                        Spacer(Modifier.width(8.dp))
                        Text("Loading…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (ready) "Watch" else "Unavailable", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium)
                    }
                }

                // Download (silent — نام تورنت نمیاد)
                if (imdbId != null) {
                    IconButton(
                        onClick = {
                            // magnet via yts for movies, eztv for tv — silent label
                        },
                        modifier = Modifier
                            .size(54.dp)
                            .background(CinemaCard, RoundedCornerShape(16.dp))
                    ) {
                        Icon(Icons.Default.Download, "Download", tint = CinemaHint)
                    }
                }

                // Subtitle settings toggle
                IconButton(
                    onClick = { showSubPanel = !showSubPanel },
                    modifier = Modifier
                        .size(54.dp)
                        .background(
                            if (showSubPanel) CinemaPrimary.copy(alpha = 0.18f) else CinemaCard,
                            RoundedCornerShape(16.dp)
                        )
                ) {
                    Icon(Icons.Default.Settings, "Subtitle settings",
                        tint = if (showSubPanel) CinemaPrimary else CinemaHint)
                }
            }

            // Status line
            when {
                !ready && lookupDone && apiKey.isBlank() ->
                    Text("Add a TMDB key below to load this title.",
                        color = CinemaHint, style = MaterialTheme.typography.labelSmall)
                !ready && lookupDone ->
                    Text("Not found on this server — try another.",
                        color = CinemaHint, style = MaterialTheme.typography.labelSmall)
            }

            // ── Subtitle panel ───────────────────────────────────────────────
            AnimatedVisibility(visible = showSubPanel) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CinemaCard, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Subtitles", color = CinemaText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))

                    // Language
                    SubRow("Language") {
                        AppPrefs.subtitleLanguages.forEach { opt ->
                            MiniChip(opt.label, subLang == opt.code) {
                                subLang = opt.code
                                AppPrefs.setSubtitleLang(context, opt.code)
                            }
                        }
                    }

                    // Size
                    SubRow("Size") {
                        AppPrefs.subtitleSizes.forEach { (size, label) ->
                            MiniChip(label, subSize == size) {
                                subSize = size
                                AppPrefs.setSubtitleSize(context, size)
                            }
                        }
                    }

                    // Font
                    SubRow("Font") {
                        AppPrefs.subtitleFonts.forEach { font ->
                            MiniChip(font, subFont == font) {
                                subFont = font
                                AppPrefs.setSubtitleFont(context, font)
                            }
                        }
                    }
                }
            }

            // ── Genres ───────────────────────────────────────────────────────
            if (genres.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) { genres.forEach { Pill(it) } }
            }

            // ── TMDB card / details ───────────────────────────────────────────
            when {
                apiKey.isBlank() || editingKey -> KeyCard(
                    message = if (apiKey.isBlank()) "Add a TMDB key to see plot, cast and director." else "Enter a new TMDB key.",
                    onSave  = { key -> AppPrefs.setTmdbKey(context, key); apiKey = key; editingKey = false }
                )
                state.loading -> CircularProgressIndicator(color = CinemaPrimary)
                state.error != null -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(state.error.orEmpty(), color = CinemaRed)
                    Row {
                        TextButton(onClick = { vm.retry(item.tmdbId, item.imdbId, item.isTv, apiKey) }) { Text("Retry", color = CinemaPrimary) }
                        TextButton(onClick = { editingKey = true }) { Text("Change key", color = CinemaPrimary) }
                    }
                }
                details != null -> {
                    details.tagline?.takeIf { it.isNotBlank() }?.let {
                        Text("\u201c$it\u201d", color = CinemaSecondary,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                    }
                    state.overview?.let { overview ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Plot")
                            val showPersian = state.showTranslation && state.translation != null
                            val shown = if (showPersian) state.translation.orEmpty() else overview
                            val rtl   = showPersian || !state.overviewIsEnglish
                            Text(shown, color = CinemaMuted,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDirection = if (rtl) TextDirection.Content else TextDirection.Ltr,
                                    lineHeight    = MaterialTheme.typography.bodyMedium.lineHeight * 1.15f
                                ), textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                            if (state.overviewIsEnglish) {
                                TextButton(onClick = vm::toggleTranslation, enabled = !state.translating) {
                                    Text(when {
                                        state.translating         -> "Translating..."
                                        showPersian               -> "Show original"
                                        state.translation != null -> "Show Persian"
                                        else                      -> "Translate to Persian"
                                    }, color = CinemaPrimary)
                                }
                            }
                            state.translateError?.let { Text(it, color = CinemaRed, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    PeopleRow(if (item.isTv) "Created by" else "Director", directors, onPersonClick)
                    PeopleRow("Cast", cast, onPersonClick)
                    TextButton(onClick = { editingKey = true }) { Text("Change TMDB key", color = CinemaHint) }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

// ── Small components ──────────────────────────────────────────────────────────

@Composable
private fun ServerChip(server: EmbedServer, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) CinemaPrimary else CinemaCard
    val fg = if (selected) CinemaOnPrimary else CinemaHint
    Text(
        text     = server.label,
        color    = fg,
        style    = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, if (selected) CinemaPrimary else CinemaCard, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun SubRow(label: String, content: @Composable RowScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = CinemaHint, style = MaterialTheme.typography.labelSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

@Composable
private fun MiniChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text     = label,
        color    = if (selected) CinemaOnPrimary else CinemaHint,
        style    = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) CinemaPrimary else CinemaBackground)
            .border(1.dp, if (selected) CinemaPrimary else CinemaCard, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

@Composable
private fun Stepper(label: String, value: Int, min: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = CinemaHint, style = MaterialTheme.typography.labelSmall)
        Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(CinemaCard)
            .clickable(enabled = value > min, onClick = onMinus), contentAlignment = Alignment.Center) {
            Text("−", color = if (value > min) CinemaText else CinemaHint)
        }
        Text(value.toString(), color = CinemaText, fontWeight = FontWeight.Bold,
            modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
        Box(modifier = Modifier.size(28.dp).clip(CircleShape).background(CinemaCard)
            .clickable(onClick = onPlus), contentAlignment = Alignment.Center) {
            Text("+", color = CinemaText)
        }
    }
}

@Composable
private fun Pill(text: String, accent: Boolean = false) {
    Text(text, color = if (accent) CinemaSecondary else CinemaMuted,
        style = MaterialTheme.typography.labelMedium, maxLines = 1,
        modifier = Modifier
            .background(if (accent) CinemaSecondary.copy(0.16f) else Color(0x66211A25), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp))
}

@Composable
private fun SectionTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(width = 4.dp, height = 18.dp).background(CinemaPrimary, RoundedCornerShape(2.dp)))
        Text(text, color = CinemaText, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PeopleRow(title: String, people: List<PersonChip>, onClick: (Int, String) -> Unit) {
    if (people.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(title)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            people.forEach { p ->
                Column(modifier = Modifier.width(76.dp).clickable { onClick(p.id, p.name) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(modifier = Modifier.size(62.dp).clip(CircleShape).background(CinemaCard)) {
                        if (p.photoUrl != null) AsyncImage(model = p.photoUrl, contentDescription = p.name,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                    Text(p.name, color = CinemaText, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    Text(p.subtitle, color = CinemaHint, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun KeyCard(message: String, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxWidth().background(CinemaCard, RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(message, color = CinemaText, style = MaterialTheme.typography.bodyMedium)
        Text("Free key: themoviedb.org → Settings → API", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(value = text, onValueChange = { text = it.trim() }, singleLine = true,
            placeholder = { Text("TMDB key", color = CinemaHint) },
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = CinemaText, unfocusedTextColor = CinemaText,
                focusedBorderColor = CinemaPrimary, unfocusedBorderColor = CinemaHint, cursorColor = CinemaPrimary),
            modifier = Modifier.fillMaxWidth())
        Button(onClick = { if (text.isNotBlank()) onSave(text) },
            colors = ButtonDefaults.buttonColors(containerColor = CinemaPrimary, contentColor = CinemaOnPrimary)
        ) { Text("Save", fontWeight = FontWeight.Bold) }
    }
}
