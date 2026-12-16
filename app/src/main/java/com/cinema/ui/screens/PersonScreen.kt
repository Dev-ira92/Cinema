package com.cinema.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.cinema.ui.components.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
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
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.GlassButton
import com.cinema.data.api.TranslateApi
import com.cinema.data.I18n
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.rounded.Translate
import com.cinema.data.api.WikiApi
import com.cinema.data.api.tmdbImage
import com.cinema.data.model.MediaItem
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassBorderBrush
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassSectionHeader
import com.cinema.ui.components.MediaGrid
import com.cinema.ui.components.PosterCard
import com.cinema.ui.components.localizedDepartment
import com.cinema.ui.components.pressable
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaSecondary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText
import com.cinema.viewmodel.PersonViewModel

@Composable
fun PersonScreen(
    personId: Int,
    fallbackName: String,
    onBack: () -> Unit,
    onTitleClick: (MediaItem) -> Unit,
    vm: PersonViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var bioExpanded by rememberSaveable { mutableStateOf(false) }
    var bioOverflow by rememberSaveable { mutableStateOf(false) }
    var showAllWorks by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    var wiki by remember { mutableStateOf<String?>(null) }
    val translateTl = AppPrefs.translateLang(context)
    val translateLabel = I18n.languages.firstOrNull { it.code == translateTl }?.label ?: translateTl
    var bioTranslation by remember { mutableStateOf<String?>(null) }
    var showBioTranslation by remember { mutableStateOf(false) }
    var bioTranslating by remember { mutableStateOf(false) }
    var bioTranslateFailed by remember { mutableStateOf(false) }
    val translateScope = rememberCoroutineScope()

    LaunchedEffect(personId) { vm.load(personId) }

    val person = state.person

    // "Who is this?" – short Wikipedia intro (content language first, English as fallback).
    LaunchedEffect(person?.name) {
        val name = person?.name ?: return@LaunchedEffect
        val dept = person.knownForDepartment.orEmpty()
        val fa = AppPrefs.contentLang(context).startsWith("fa")
        val faHint = when (dept) { "Acting" -> "بازیگر"; "Directing" -> "کارگردان"; "Writing" -> "نویسنده"; else -> "" }
        val enHint = when (dept) { "Acting" -> "actor"; "Directing" -> "film director"; "Writing" -> "screenwriter"; else -> "" }
        wiki = (if (fa) WikiApi.summary(name, "fa", faHint) else null) ?: WikiApi.summary(name, "en", enHint)
    }

    val works = if (showAllWorks) state.titles else state.titles.take(12)

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding()
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "بازگشت",
                onClick = onBack,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp)
            )

            // One scrolling grid: profile card + biography + filmography.
            MediaGrid(
                list       = works,
                itemKey    = { it.key },
                loading    = state.loading,
                error      = state.error,
                emptyText  = "اثری یافت نشد.",
                onRetry    = { vm.retry(personId) },
                modifier   = Modifier.weight(1f),
                header     = {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ProfileCard(
                            name = person?.name ?: fallbackName,
                            photoUrl = tmdbImage(person?.profilePath, "w342"),
                            department = person?.knownForDepartment.orEmpty(),
                            birthday = person?.birthday.orEmpty(),
                            birthplace = person?.placeOfBirth.orEmpty()
                        )
                    }
                    val bio = person?.biography?.trim().orEmpty()
                    val intro = wiki ?: bio
                    if (intro.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            GlassPanel {
                                GlassSectionHeader("معرفی")
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (showBioTranslation) bioTranslation ?: intro else intro,
                                    color = CinemaMuted,
                                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                                    maxLines = if (bioExpanded) Int.MAX_VALUE else 4,
                                    overflow = TextOverflow.Ellipsis,
                                    onTextLayout = { if (!bioExpanded) bioOverflow = it.hasVisualOverflow },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (bioOverflow || bioExpanded) {
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .pressable(role = Role.Button, pressedScale = 0.96f) { bioExpanded = !bioExpanded },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            if (bioExpanded) "نمایش کمتر" else "ادامه مطلب",
                                            color = CinemaPrimaryLight,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Icon(
                                            if (bioExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = null,
                                            tint = CinemaPrimaryLight,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                val arabicScript = Regex("[\u0600-\u06FF]").containsMatchIn(intro)
                                val canTranslate = when (translateTl) {
                                    "fa", "ar" -> !arabicScript
                                    "en"       -> arabicScript
                                    else       -> true
                                }
                                if (canTranslate) {
                                    Spacer(Modifier.height(8.dp))
                                    GlassButton(
                                        text = when {
                                            bioTranslating           -> "در حال ترجمه…"
                                            showBioTranslation       -> "نمایش متن اصلی"
                                            bioTranslation != null   -> "نمایش ترجمه ($translateLabel)"
                                            else                     -> "ترجمه به $translateLabel"
                                        },
                                        onClick = {
                                            if (bioTranslation != null) {
                                                showBioTranslation = !showBioTranslation
                                            } else if (!bioTranslating) {
                                                bioTranslating = true; bioTranslateFailed = false
                                                translateScope.launch {
                                                    runCatching { TranslateApi.translate(intro, translateTl) }
                                                        .onSuccess { bioTranslation = it; showBioTranslation = true }
                                                        .onFailure { bioTranslateFailed = true }
                                                    bioTranslating = false
                                                }
                                            }
                                        },
                                        icon = Icons.Rounded.Translate,
                                        style = GlassButtonStyle.Glass,
                                        enabled = !bioTranslating,
                                        loading = bioTranslating,
                                        height = 46.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (bioTranslateFailed) {
                                        Text("ترجمه انجام نشد. بعداً دوباره تلاش کنید.", color = CinemaRed, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (wiki != null) {
                                    Text("منبع: Wikipedia", color = CinemaHint, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (state.titles.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            if (state.titles.size > 12) {
                                GlassSectionHeader(
                                    title = "آثار برجسته",
                                    trailing = {
                                        GlassChip(
                                            label = if (showAllWorks) "نمایش کمتر" else "همه (${state.titles.size})",
                                            selected = showAllWorks,
                                            onClick = { showAllWorks = !showAllWorks }
                                        )
                                    }
                                )
                            } else {
                                GlassSectionHeader(title = "آثار برجسته")
                            }
                        }
                    }
                }
            ) { item -> PosterCard(item, onTitleClick) }
        }
    }
}

@Composable
private fun ProfileCard(
    name: String,
    photoUrl: String?,
    department: String,
    birthday: String,
    birthplace: String
) {
    GlassPanel(level = GlassLevel.Elevated, shape = CinemaShapes.xlarge) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .shadow(8.dp, CircleShape)
                    .background(CinemaCard, CircleShape)
                    .border(2.dp, GlassBorderBrush, CircleShape)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Person, null, tint = CinemaHint.copy(alpha = 0.5f), modifier = Modifier.size(56.dp))
                if (photoUrl != null) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Text(
                text = name,
                color = CinemaText,
                style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Content),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            if (department.isNotBlank()) {
                Text(
                    text = localizedDepartment(department),
                    color = CinemaSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            if (birthday.isNotBlank()) InfoLine(Icons.Rounded.Cake, birthday)
            if (birthplace.isNotBlank()) InfoLine(Icons.Rounded.Place, birthplace)
        }
    }
}

@Composable
private fun InfoLine(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = CinemaHint, modifier = Modifier.size(16.dp))
        Text(
            text = text,
            color = CinemaMuted,
            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content),
            textAlign = TextAlign.Center
        )
    }
}
