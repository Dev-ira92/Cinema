package com.cinema.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cinema.BuildConfig
import com.cinema.data.AppPrefs
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassBottomSheet
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassDialog
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassOptionRow
import com.cinema.ui.components.GlassSettingsDivider
import com.cinema.ui.components.GlassSettingsGroup
import com.cinema.ui.components.GlassSettingsRow
import com.cinema.ui.components.GlassSwitch
import com.cinema.ui.theme.CinemaDimens
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaText

private enum class SettingsSheet { ContentLang, SubtitleLang, Speed }

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var subtitleLang  by remember { mutableStateOf(AppPrefs.subtitleLang(context)) }
    var contentLang   by remember { mutableStateOf(AppPrefs.contentLang(context)) }
    var playbackSpeed by remember { mutableStateOf(AppPrefs.playbackSpeed(context)) }
    var autoPlay      by remember { mutableStateOf(AppPrefs.autoPlay(context)) }
    var gestureSeek   by remember { mutableStateOf(AppPrefs.gestureSeek(context)) }
    var seekSeconds   by remember { mutableStateOf(AppPrefs.seekSeconds(context)) }

    var sheet      by remember { mutableStateOf<SettingsSheet?>(null) }
    var showSources by remember { mutableStateOf(false) }

    val contentLabel  = AppPrefs.contentLanguages.firstOrNull { it.code == contentLang }?.label.orEmpty()
    val subtitleLabel = AppPrefs.subtitleLanguages.firstOrNull { it.code == subtitleLang }
        ?.label?.ifBlank { "خاموش" }.orEmpty()
    val speedLabel    = AppPrefs.playbackSpeeds.firstOrNull { it.value == playbackSpeed }?.label.orEmpty()

    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .displayCutoutPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ── Top bar ──────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .widthIn(max = CinemaDimens.contentMaxWidth)
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "بازگشت",
                    onClick = onBack
                )
                Text("تنظیمات", color = CinemaText, style = MaterialTheme.typography.titleLarge)
            }

            Column(
                modifier = Modifier
                    .widthIn(max = CinemaDimens.contentMaxWidth)
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {

                // ── زبان ─────────────────────────────────────────────────────
                GlassSettingsGroup("زبان") {
                    GlassSettingsRow(
                        icon = Icons.Rounded.Language,
                        title = "زبان محتوا",
                        subtitle = "زبان اطلاعات فیلم و سریال",
                        value = contentLabel,
                        onClick = { sheet = SettingsSheet.ContentLang }
                    )
                    GlassSettingsDivider()
                    GlassSettingsRow(
                        icon = Icons.Rounded.Subtitles,
                        title = "زبان زیرنویس",
                        subtitle = "زیرنویس پیش‌فرض پخش‌کننده",
                        value = subtitleLabel,
                        onClick = { sheet = SettingsSheet.SubtitleLang }
                    )
                }

                // ── پخش ──────────────────────────────────────────────────────
                GlassSettingsGroup("پخش") {
                    GlassSettingsRow(
                        icon = Icons.Rounded.Speed,
                        title = "سرعت پیش‌فرض پخش",
                        subtitle = "سرعت شروع هر ویدیو",
                        value = speedLabel,
                        onClick = { sheet = SettingsSheet.Speed }
                    )
                    GlassSettingsDivider()
                    GlassSettingsRow(
                        icon = Icons.Rounded.PlayArrow,
                        title = "پخش خودکار",
                        subtitle = "بعد از بارگذاری، ویدیو شروع شود",
                        trailing = {
                            GlassSwitch(
                                checked = autoPlay,
                                onCheckedChange = {
                                    autoPlay = it
                                    AppPrefs.setAutoPlay(context, it)
                                }
                            )
                        },
                        onClick = {
                            autoPlay = !autoPlay
                            AppPrefs.setAutoPlay(context, autoPlay)
                        }
                    )
                    GlassSettingsDivider()
                    GlassSettingsRow(
                        icon = Icons.Rounded.TouchApp,
                        title = "کنترل حرکتی",
                        subtitle = "دو ضربه روی تصویر برای جلو و عقب رفتن",
                        trailing = {
                            GlassSwitch(
                                checked = gestureSeek,
                                onCheckedChange = {
                                    gestureSeek = it
                                    AppPrefs.setGestureSeek(context, it)
                                }
                            )
                        },
                        onClick = {
                            gestureSeek = !gestureSeek
                            AppPrefs.setGestureSeek(context, gestureSeek)
                        }
                    )
                    GlassSettingsDivider()
                    GlassSettingsRow(
                        icon = Icons.Rounded.Timer,
                        title = "مقدار جهش",
                        subtitle = "ثانیه‌هایی که با هر جلو یا عقب رفتن جابه‌جا می‌شود",
                        value = "$seekSeconds ثانیه"
                    )
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            GlassChip(
                                label = "$sec ثانیه",
                                selected = seekSeconds == sec,
                                onClick = {
                                    seekSeconds = sec
                                    AppPrefs.setSeekSeconds(context, sec)
                                }
                            )
                        }
                    }
                }

                // ── اطلاعات برنامه ───────────────────────────────────────────
                GlassSettingsGroup("اطلاعات برنامه") {
                    GlassSettingsRow(
                        icon = Icons.Rounded.Info,
                        title = "Cinema",
                        subtitle = "نسخه برنامه",
                        value = BuildConfig.VERSION_NAME
                    )
                    GlassSettingsDivider()
                    GlassSettingsRow(
                        icon = Icons.Rounded.Storage,
                        title = "منابع داده",
                        subtitle = "TMDB · AniList · IMDb · Cinezo",
                        onClick = { showSources = true }
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ── Pickers ──────────────────────────────────────────────────────────────
    when (sheet) {
        SettingsSheet.ContentLang -> GlassBottomSheet(onDismiss = { sheet = null }, title = "زبان محتوا") {
            AppPrefs.contentLanguages.forEach { lang ->
                GlassOptionRow(
                    label = lang.label,
                    selected = contentLang == lang.code,
                    onClick = {
                        contentLang = lang.code
                        AppPrefs.setContentLang(context, lang.code)
                        sheet = null
                    }
                )
            }
        }
        SettingsSheet.SubtitleLang -> GlassBottomSheet(onDismiss = { sheet = null }, title = "زبان زیرنویس") {
            AppPrefs.subtitleLanguages.forEach { lang ->
                GlassOptionRow(
                    label = lang.label.ifBlank { "خاموش" },
                    selected = subtitleLang == lang.code,
                    onClick = {
                        subtitleLang = lang.code
                        AppPrefs.setSubtitleLang(context, lang.code)
                        sheet = null
                    }
                )
            }
        }
        SettingsSheet.Speed -> GlassBottomSheet(onDismiss = { sheet = null }, title = "سرعت پیش‌فرض پخش") {
            AppPrefs.playbackSpeeds.forEach { speed ->
                GlassOptionRow(
                    label = speed.label,
                    selected = playbackSpeed == speed.value,
                    onClick = {
                        playbackSpeed = speed.value
                        AppPrefs.setPlaybackSpeed(context, speed.value)
                        sheet = null
                    }
                )
            }
        }
        null -> Unit
    }

    if (showSources) {
        GlassDialog(onDismiss = { showSources = false }, title = "منابع داده") {
            Text("TMDB — اطلاعات فیلم، سریال و اشخاص", color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text("AniList — فهرست و اطلاعات انیمه", color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text("IMDb — پیشنهاد جستجو", color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text("Cinezo — پخش‌کننده", color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
