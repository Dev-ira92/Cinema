package com.cinema.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.cinema.data.api.Server2
import com.cinema.data.model.AnimeItem
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBackground)
            .verticalScroll(rememberScrollState())
    ) {

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(CinemaCard)
        ) {
            if (anime.posterUrl != null) {
                AsyncImage(
                    model              = anime.posterUrl,
                    contentDescription = anime.title,
                    contentScale       = ContentScale.Crop,
                    modifier           = Modifier.fillMaxSize()
                )
            }

            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.0f to Color(0x55000000),
                        0.6f to CinemaBackground.copy(alpha = 0.8f),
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
                    .clickable { onBack() }
                    .align(Alignment.TopStart),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگشت", tint = CinemaText)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "ANIME",
                    color = CinemaPrimary,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    anime.title,
                    color    = CinemaText,
                    style    = MaterialTheme.typography.headlineMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (anime.year.isNotBlank())
                        Text(anime.year, color = CinemaHint,
                            style = MaterialTheme.typography.labelMedium)
                    if (anime.episodes > 0)
                        Text("${anime.episodes} قسمت", color = CinemaHint,
                            style = MaterialTheme.typography.labelMedium)
                    if (anime.rating.isNotBlank())
                        Text("★ ${anime.rating}", color = CinemaHint,
                            style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column(
                    modifier            = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("قسمت", color = CinemaHint,
                        style = MaterialTheme.typography.labelSmall)
                    Row(
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StepButton("−") { if (selectedEpisode > 1) selectedEpisode-- }
                        Text(
                            "$selectedEpisode",
                            color      = CinemaText,
                            style      = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        StepButton("+") { if (selectedEpisode < maxEpisodes) selectedEpisode++ }
                    }
                }

                Column(
                    modifier            = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("دوبله انگلیسی", color = CinemaHint,
                        style = MaterialTheme.typography.labelSmall)
                    Switch(
                        checked         = dubEnabled,
                        onCheckedChange = { dubEnabled = it },
                        colors          = SwitchDefaults.colors(
                            checkedThumbColor   = CinemaOnPrimary,
                            checkedTrackColor   = CinemaPrimary,
                            uncheckedThumbColor = CinemaHint,
                            uncheckedTrackColor = CinemaCard
                        )
                    )
                }
            }

            Button(
                onClick = {
                    val watchUrl = Server2.animeUrl(anime.anilistId, selectedEpisode, dubEnabled)
                    val label    = "${anime.title} قسمت $selectedEpisode" +
                        if (dubEnabled) " (دوبله)" else ""
                    onPlay(watchUrl, label)
                },
                shape    = RoundedCornerShape(28.dp),
                colors   = ButtonDefaults.buttonColors(
                    containerColor = CinemaPrimary,
                    contentColor   = CinemaOnPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(Icons.Default.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text(
                    "تماشا — قسمت $selectedEpisode",
                    fontWeight = FontWeight.Bold,
                    style      = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}
