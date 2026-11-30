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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinema.data.AppPrefs
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaElevated
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaSurface
import com.cinema.ui.theme.CinemaText

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var subtitleLang  by remember { mutableStateOf(AppPrefs.subtitleLang(context)) }
    var contentLang   by remember { mutableStateOf(AppPrefs.contentLang(context)) }
    var playbackSpeed by remember { mutableStateOf(AppPrefs.playbackSpeed(context)) }
    var autoPlay      by remember { mutableStateOf(AppPrefs.autoPlay(context)) }
    var gestureSeek   by remember { mutableStateOf(AppPrefs.gestureSeek(context)) }
    var seekSeconds   by remember { mutableStateOf(AppPrefs.seekSeconds(context)) }
    var tmdbKey       by remember { mutableStateOf(AppPrefs.tmdbKey(context)) }
    var tmdbKeyEdit   by remember { mutableStateOf(tmdbKey) }
    var tmdbSaved     by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBackground)
    ) {

        // ── Top bar ───────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CinemaCard)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگشت",
                    tint = CinemaText, modifier = Modifier.size(20.dp))
            }
            Text(
                "تنظیمات",
                color = CinemaText,
                style = MaterialTheme.typography.titleLarge
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // ── زبان محتوا ────────────────────────────────────────────────
            SettingsSection(title = "🌐  زبان محتوا") {
                AppPrefs.contentLanguages.forEach { lang ->
                    SettingsOptionRow(
                        label    = "${lang.flag}  ${lang.label}",
                        selected = contentLang == lang.code,
                        onClick  = {
                            contentLang = lang.code
                            AppPrefs.setContentLang(context, lang.code)
                        }
                    )
                }
            }

            // ── زبان زیرنویس ──────────────────────────────────────────────
            SettingsSection(title = "💬  زبان زیرنویس") {
                AppPrefs.subtitleLanguages.forEach { lang ->
                    SettingsOptionRow(
                        label    = lang.label.ifBlank { "خاموش" },
                        selected = subtitleLang == lang.code,
                        onClick  = {
                            subtitleLang = lang.code
                            AppPrefs.setSubtitleLang(context, lang.code)
                        }
                    )
                }
            }

            // ── سرعت پخش ─────────────────────────────────────────────────
            SettingsSection(title = "⚡  سرعت پخش پیش‌فرض") {
                AppPrefs.playbackSpeeds.forEach { speed ->
                    SettingsOptionRow(
                        label    = speed.label,
                        selected = playbackSpeed == speed.value,
                        onClick  = {
                            playbackSpeed = speed.value
                            AppPrefs.setPlaybackSpeed(context, speed.value)
                        }
                    )
                }
            }

            // ── تنظیمات پلیر ──────────────────────────────────────────────
            SettingsSection(title = "🎬  پلیر") {
                SettingsToggleRow(
                    label    = "gesture برای جلو/عقب",
                    subtitle = "swipe افقی برای seek",
                    checked  = gestureSeek,
                    onToggle = {
                        gestureSeek = it
                        AppPrefs.setGestureSeek(context, it)
                    }
                )
                HorizontalDivider(color = CinemaElevated)

                SettingsToggleRow(
                    label    = "پخش خودکار",
                    subtitle = "بعد از لود، ویدیو شروع می‌شه",
                    checked  = autoPlay,
                    onToggle = {
                        autoPlay = it
                        AppPrefs.setAutoPlay(context, it)
                    }
                )
                HorizontalDivider(color = CinemaElevated)

                // Seek duration
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "زمان جهش (ثانیه)",
                        color = CinemaText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "وقتی دوبار روی پلیر ضربه می‌زنی چقدر جلو/عقب بره",
                        color = CinemaHint,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            val selected = seekSeconds == sec
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) CinemaPrimary
                                        else CinemaElevated
                                    )
                                    .clickable {
                                        seekSeconds = sec
                                        AppPrefs.setSeekSeconds(context, sec)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${sec}s",
                                    color = if (selected) CinemaOnPrimary else CinemaMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }

            // ── TMDB Key ──────────────────────────────────────────────────
            SettingsSection(title = "🔑  کلید TMDB") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "کلید رایگان TMDB رو از themoviedb.org/settings/api بگیر.",
                        color = CinemaHint,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value         = tmdbKeyEdit,
                        onValueChange = { tmdbKeyEdit = it; tmdbSaved = false },
                        singleLine    = true,
                        placeholder   = { Text("API key", color = CinemaHint) },
                        colors        = OutlinedTextFieldDefaults.colors(
                            focusedTextColor     = CinemaText,
                            unfocusedTextColor   = CinemaText,
                            focusedBorderColor   = CinemaPrimary,
                            unfocusedBorderColor = CinemaHint,
                            cursorColor          = CinemaPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                AppPrefs.setTmdbKey(context, tmdbKeyEdit.trim())
                                tmdbKey  = tmdbKeyEdit.trim()
                                tmdbSaved = true
                            }
                        ) {
                            Text("ذخیره", color = CinemaPrimary, fontWeight = FontWeight.Bold)
                        }
                        if (tmdbSaved) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Check, null,
                                    tint     = CinemaPrimary,
                                    modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ذخیره شد", color = CinemaPrimary,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // ── درباره ───────────────────────────────────────────────────
            SettingsSection(title = "ℹ️  درباره برنامه") {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Cinema", color = CinemaText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold)
                    Text("نسخه ۱.۰", color = CinemaHint,
                        style = MaterialTheme.typography.bodySmall)
                    Text("منبع داده: TMDB · AniList · Cinezo",
                        color = CinemaHint,
                        style = MaterialTheme.typography.bodySmall)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

// ── UI components ─────────────────────────────────────────────────────────────

@Composable
private fun SettingsSection(
    title  : String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CinemaSurface)
    ) {
        Text(
            text     = title,
            color    = CinemaPrimary,
            style    = MaterialTheme.typography.labelSmall.copy(
                fontWeight    = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
        HorizontalDivider(color = CinemaElevated)
        content()
    }
}

@Composable
private fun SettingsOptionRow(
    label   : String,
    selected: Boolean,
    onClick : () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .background(if (selected) CinemaPrimary.copy(alpha = 0.08f) else Color.Transparent)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            color      = if (selected) CinemaText else CinemaMuted,
            style      = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
        if (selected) {
            Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint     = CinemaPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label   : String,
    subtitle: String,
    checked : Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = CinemaText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium)
            Text(subtitle, color = CinemaHint,
                style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked         = checked,
            onCheckedChange = onToggle,
            colors          = SwitchDefaults.colors(
                checkedThumbColor   = CinemaOnPrimary,
                checkedTrackColor   = CinemaPrimary,
                uncheckedThumbColor = CinemaHint,
                uncheckedTrackColor = CinemaCard
            )
        )
    }
}
