package com.cinema.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.cinema.data.api.Server2
import com.cinema.data.api.tmdbImage
import com.cinema.data.model.MediaIds
import com.cinema.data.model.MediaItem
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaSecondary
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
    vm            : DetailViewModel = viewModel()
) {
    val context = LocalContext.current
    val state   by vm.state.collectAsStateWithLifecycle()

    var apiKey     by remember { mutableStateOf(AppPrefs.tmdbKey(context)) }
    var editingKey by remember { mutableStateOf(false) }

    var imdbId     by remember(item) { mutableStateOf(MediaIds.imdbOrNull(item.imdbId)) }
    var lookupDone by remember(item) { mutableStateOf(false) }

    val details = state.details

    LaunchedEffect(item.tmdbId, item.imdbId, item.isTv, apiKey) {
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

    // Build the correct Cinezo URL — TV needs season+episode in path
    val watchUrl = remember(item.tmdbId, item.isTv, selectedSeason, selectedEpisode) {
        if (item.isTv)
            Server2.tvUrl(item.tmdbId, selectedSeason, selectedEpisode)
        else
            Server2.movieUrl(item.tmdbId)
    }

    val directors = remember(details) {
        if (item.isTv) {
            details?.createdBy.orEmpty().mapNotNull { c ->
                c.id?.let { DetailPersonChip(it, c.name.orEmpty(), "Creator", tmdbImage(c.profilePath, "w185")) }
            }
        } else {
            details?.credits?.crew.orEmpty()
                .filter { it.job == "Director" }
                .distinctBy { it.id }
                .mapNotNull { c ->
                    c.id?.let { DetailPersonChip(it, c.name.orEmpty(), "Director", tmdbImage(c.profilePath, "w185")) }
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
        ?.takeIf { it > 0 }?.let { "$it min" }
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp)
                .background(CinemaCard)
        ) {
            if (item.posterUrl != null) {
                AsyncImage(
                    model              = item.posterUrl,
                    contentDescription = item.title,
                    contentScale       = ContentScale.Crop,
                    modifier           = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x66000000),
                            0.35f to Color.Transparent,
                            0.75f to CinemaBackground.copy(alpha = 0.85f),
                            1.0f to CinemaBackground
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0x99000000))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = CinemaText)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text  = if (item.isTv) "TV SERIES" else "MOVIE",
                    color = CinemaPrimary,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text     = item.title,
                    color    = CinemaText,
                    style    = MaterialTheme.typography.headlineMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier              = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rating?.let { DetailPill("★ $it", accent = true) }
                    year.ifBlank { null }?.let { DetailPill(it) }
                    runtime?.let { DetailPill(it) }
                    seasons?.let { DetailPill(it) }
                }
            }
        }

        // ── Body ─────────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val ready    = watchUrl != null
                val preparing = !ready && !lookupDone

                // ── Season / Episode picker (TV only) ──────────────────────
                if (item.isTv && details != null) {
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        // Season stepper
                        Column(
                            modifier          = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Season",
                                color = CinemaHint,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Row(
                                verticalAlignment     = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StepButton("-") {
                                    if (selectedSeason > 1) {
                                        selectedSeason--
                                        selectedEpisode = 1
                                    }
                                }
                                Text(
                                    "$selectedSeason",
                                    color = CinemaText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                StepButton("+") {
                                    if (selectedSeason < maxSeasons) {
                                        selectedSeason++
                                        selectedEpisode = 1
                                    }
                                }
                            }
                        }

                        // Episode stepper
                        Column(
                            modifier          = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Episode",
                                color = CinemaHint,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Row(
                                verticalAlignment     = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StepButton("-") {
                                    if (selectedEpisode > 1) selectedEpisode--
                                }
                                Text(
                                    "$selectedEpisode",
                                    color = CinemaText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                StepButton("+") {
                                    if (selectedEpisode < maxEpisodes) selectedEpisode++
                                }
                            }
                        }
                    }

                    // Episode name hint when available
                    state.episodes.getOrNull(selectedEpisode - 1)?.name
                        ?.takeIf { it.isNotBlank() }
                        ?.let { epName ->
                            Text(
                                epName,
                                color  = CinemaSecondary,
                                style  = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    if (state.episodesLoading) {
                        CircularProgressIndicator(
                            modifier    = Modifier.size(16.dp).align(Alignment.CenterHorizontally),
                            strokeWidth = 2.dp,
                            color       = CinemaHint
                        )
                    }
                }

                // ── Watch button ───────────────────────────────────────────
                Button(
                    onClick = {
                        watchUrl?.let { url ->
                            val epTitle = if (item.isTv)
                                "${item.title} S${selectedSeason}E${selectedEpisode}"
                            else item.title
                            onPlay(url, epTitle)
                        }
                    },
                    enabled  = ready,
                    shape    = RoundedCornerShape(28.dp),
                    colors   = ButtonDefaults.buttonColors(
                        containerColor         = CinemaPrimary,
                        contentColor           = CinemaOnPrimary,
                        disabledContainerColor = CinemaCard,
                        disabledContentColor   = CinemaHint
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    if (preparing) {
                        CircularProgressIndicator(
                            modifier    = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color       = CinemaHint
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Preparing…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (ready) "Watch now" else "Not available",
                            fontWeight = FontWeight.Bold,
                            style      = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                when {
                    !ready && lookupDone && apiKey.isBlank() ->
                        Text(
                            "This title needs a TMDB key to find its player. Add one below.",
                            color = CinemaHint, style = MaterialTheme.typography.labelSmall
                        )
                    !ready && lookupDone ->
                        Text(
                            "No player found for this title.",
                            color = CinemaHint, style = MaterialTheme.typography.labelSmall
                        )
                }
            }

            if (genres.isNotEmpty()) {
                Row(
                    modifier              = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    genres.forEach { DetailPill(it) }
                }
            }

            when {
                apiKey.isBlank() || editingKey -> DetailKeyCard(
                    message = if (apiKey.isBlank())
                        "Add a free TMDB key to see the plot, cast and director."
                    else "Enter a new TMDB key.",
                    onSave  = { key ->
                        AppPrefs.setTmdbKey(context, key)
                        apiKey     = key
                        editingKey = false
                    }
                )

                state.loading -> CircularProgressIndicator(color = CinemaPrimary)

                state.error != null -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(state.error.orEmpty(), color = CinemaRed)
                    Row {
                        TextButton(onClick = { vm.retry(item.tmdbId, item.imdbId, item.isTv, apiKey) }) {
                            Text("Retry", color = CinemaPrimary)
                        }
                        TextButton(onClick = { editingKey = true }) {
                            Text("Change key", color = CinemaPrimary)
                        }
                    }
                }

                details != null -> {
                    details.tagline?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            "\u201c$it\u201d",
                            color = CinemaSecondary,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    val overview = state.overview
                    if (overview != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DetailSectionTitle("Plot")

                            val showPersian = state.showTranslation && state.translation != null
                            val shown       = if (showPersian) state.translation.orEmpty() else overview
                            val rtl         = showPersian || !state.overviewIsEnglish

                            Text(
                                text      = shown,
                                color     = CinemaMuted,
                                style     = MaterialTheme.typography.bodyMedium.copy(
                                    textDirection = if (rtl) TextDirection.Content else TextDirection.Ltr,
                                    lineHeight    = MaterialTheme.typography.bodyMedium.lineHeight * 1.15f
                                ),
                                textAlign = TextAlign.Start,
                                modifier  = Modifier.fillMaxWidth()
                            )

                            if (state.overviewIsEnglish) {
                                TextButton(
                                    onClick = vm::toggleTranslation,
                                    enabled = !state.translating
                                ) {
                                    Text(
                                        when {
                                            state.translating         -> "Translating..."
                                            showPersian               -> "Show original"
                                            state.translation != null -> "Show Persian translation"
                                            else                      -> "Translate to Persian"
                                        },
                                        color = CinemaPrimary
                                    )
                                }
                            }

                            state.translateError?.let {
                                Text(it, color = CinemaRed, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    DetailPeopleRow(
                        title   = if (item.isTv) "Created by" else "Director",
                        people  = directors,
                        onClick = onPersonClick
                    )
                    DetailPeopleRow(title = "Cast", people = cast, onClick = onPersonClick)

                    TextButton(onClick = { editingKey = true }) {
                        Text("Change TMDB key", color = CinemaHint)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DetailPill(text: String, accent: Boolean = false) {
    Text(
        text  = text,
        color = if (accent) CinemaSecondary else CinemaMuted,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        modifier = Modifier
            .background(
                if (accent) CinemaSecondary.copy(alpha = 0.16f) else Color(0x66211A25),
                RoundedCornerShape(50)
            )
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

@Composable
private fun DetailSectionTitle(text: String) {
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 4.dp, height = 18.dp)
                .background(CinemaPrimary, RoundedCornerShape(2.dp))
        )
        Text(text, color = CinemaText, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun DetailPeopleRow(
    title  : String,
    people : List<DetailPersonChip>,
    onClick: (id: Int, name: String) -> Unit
) {
    if (people.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DetailSectionTitle(title)
        Row(
            modifier              = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            people.forEach { person ->
                DetailPersonAvatar(
                    photoUrl = person.photoUrl,
                    name     = person.name,
                    subtitle = person.subtitle,
                    onClick  = { onClick(person.id, person.name) }
                )
            }
        }
    }
}

@Composable
private fun DetailPersonAvatar(
    photoUrl: String?,
    name    : String,
    subtitle: String,
    onClick : () -> Unit
) {
    Column(
        modifier            = Modifier
            .width(82.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(CinemaCard)
        ) {
            if (photoUrl != null) {
                AsyncImage(
                    model              = photoUrl,
                    contentDescription = name,
                    contentScale       = ContentScale.Crop,
                    modifier           = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text      = name,
            color     = CinemaText,
            style     = MaterialTheme.typography.labelSmall,
            maxLines  = 1,
            overflow  = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text      = subtitle,
            color     = CinemaHint,
            style     = MaterialTheme.typography.labelSmall,
            maxLines  = 1,
            overflow  = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DetailKeyCard(message: String, onSave: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CinemaCard, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(message, color = CinemaText, style = MaterialTheme.typography.bodyMedium)
        Text(
            "Free key: themoviedb.org → Settings → API. TMDB may need a VPN in some countries.",
            color = CinemaHint, style = MaterialTheme.typography.bodySmall
        )
        OutlinedTextField(
            value         = text,
            onValueChange = { text = it.trim() },
            singleLine    = true,
            placeholder   = { Text("TMDB key", color = CinemaHint) },
            colors        = OutlinedTextFieldDefaults.colors(
                focusedTextColor     = CinemaText,
                unfocusedTextColor   = CinemaText,
                focusedBorderColor   = CinemaPrimary,
                unfocusedBorderColor = CinemaHint,
                cursorColor          = CinemaPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { if (text.isNotBlank()) onSave(text) },
            colors  = ButtonDefaults.buttonColors(
                containerColor = CinemaPrimary,
                contentColor   = CinemaOnPrimary
            )
        ) { Text("Save key", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(CinemaCard)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = CinemaText, fontWeight = FontWeight.Bold)
    }
}
