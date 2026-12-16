package com.cinema.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cinema.data.AppPrefs
import com.cinema.data.UserProfile
import com.cinema.data.api.PersonItem
import com.cinema.data.api.TmdbApi
import com.cinema.data.api.toPersonItem
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassSettingsGroup
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaDimens
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaText
import com.cinema.viewmodel.ExploreData
import kotlinx.coroutines.delay

/**
 * Account page: name, favourite genres and favourite actor.
 * The home screen uses them for a greeting and for the "picked for you" rows.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(UserProfile.name) }
    var genres by remember { mutableStateOf(UserProfile.favGenres) }
    var actorId by remember { mutableIntStateOf(UserProfile.actorId) }
    var actorName by remember { mutableStateOf(UserProfile.actorName) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PersonItem>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.trim().length < 2) { results = emptyList(); searching = false; return@LaunchedEffect }
        searching = true
        delay(400)
        results = runCatching {
            val people = TmdbApi.service
                .searchMulti(query.trim(), AppPrefs.contentLang(context), 1, false)
                .results.orEmpty().mapNotNull { it.toPersonItem() }
            people.filter { it.department.equals("Acting", ignoreCase = true) }.ifEmpty { people }.take(8)
        }.getOrDefault(emptyList())
        searching = false
    }

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().displayCutoutPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = CinemaDimens.contentMaxWidth)
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "بازگشت", onBack)
                Text("حساب کاربری", color = CinemaText, style = MaterialTheme.typography.titleLarge)
            }

            Column(
                modifier = Modifier
                    .widthIn(max = CinemaDimens.contentMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassSettingsGroup("نام شما") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        OutlinedTextField(
                            value = name, onValueChange = { name = it.take(30) },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            textStyle = TextStyle(color = CinemaText),
                            placeholder = { Text("مثلاً علی", color = CinemaHint) }
                        )
                    }
                }

                GlassSettingsGroup("دسته‌بندی‌های مورد علاقه") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("بخش «پیشنهاد برای شما» در صفحه اول بر اساس این‌ها ساخته می‌شود", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ExploreData.genres.forEach { g ->
                                GlassChip(g.fa, genres.contains(g.en), {
                                    genres = if (genres.contains(g.en)) genres - g.en else genres + g.en
                                })
                            }
                        }
                    }
                }

                GlassSettingsGroup("بازیگر مورد علاقه") {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (actorId > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.Check, null, tint = CinemaPrimaryLight)
                                Text(actorName, color = CinemaText, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                GlassIconButton(
                                    icon = Icons.Rounded.Close, contentDescription = "حذف بازیگر",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    onClick = { actorId = 0; actorName = "" }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            textStyle = TextStyle(color = CinemaText),
                            placeholder = { Text("جستجوی نام بازیگر", color = CinemaHint) },
                            trailingIcon = {
                                if (searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = CinemaPrimaryLight)
                            }
                        )
                        results.forEach { p ->
                            GlassPanel(
                                level = GlassLevel.Subtle,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                onClick = {
                                    actorId = p.id; actorName = p.name
                                    query = ""; results = emptyList()
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.size(44.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
                                        if (p.photoUrl != null) {
                                            AsyncImage(p.photoUrl, p.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        } else {
                                            Icon(Icons.Rounded.Person, null, tint = CinemaMuted)
                                        }
                                    }
                                    Text(p.name, color = CinemaText, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }

                GlassButton(
                    text = "ذخیره",
                    onClick = {
                        UserProfile.save(context, name, genres, actorId, actorName)
                        Toast.makeText(context, "ذخیره شد", Toast.LENGTH_SHORT).show()
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

