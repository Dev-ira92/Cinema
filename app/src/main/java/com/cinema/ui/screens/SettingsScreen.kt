package com.cinema.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.imageLoader
import com.cinema.BuildConfig
import com.cinema.data.AppPrefs
import com.cinema.data.UiPrefs
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassBottomSheet
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassDialog
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassOptionRow
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassPrimaryGradient
import com.cinema.ui.components.GlassSegmentedControl
import com.cinema.ui.components.GlassSelectedBorder
import com.cinema.ui.components.GlassSettingsDivider
import com.cinema.ui.components.GlassSettingsGroup
import com.cinema.ui.components.GlassSettingsRow
import com.cinema.ui.components.GlassSwitch
import com.cinema.ui.components.glassSurface
import com.cinema.ui.theme.CinemaDimens
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText

private enum class SettingsPage(val title: String) {
    Language("زبان"),
    Playback("پخش"),
    Appearance("ظاهر"),
    Storage("حافظه و داده"),
    About("درباره")
}

private enum class SettingsSheet { ContentLang, SubtitleLang, Speed }

/**
 * Settings hub: a short list of category cards (each shows a one-line summary of its current values).
 * Tapping a card opens that category's page, so no single screen is long or crowded.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    BackHandler(enabled = page != null) { page = null }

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
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "بازگشت",
                    onClick = { if (page != null) page = null else onBack() }
                )
                Text(page?.title ?: "تنظیمات", color = CinemaText, style = MaterialTheme.typography.titleLarge)
            }

            Crossfade(
                targetState = page,
                modifier = Modifier.weight(1f),
                animationSpec = tween(180),
                label = "settingsPage"
            ) { current ->
                Column(
                    modifier = Modifier
                        .widthIn(max = CinemaDimens.contentMaxWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (current) {
                        null -> HubPage(onOpen = { page = it })
                        SettingsPage.Language -> LanguagePage()
                        SettingsPage.Playback -> PlaybackPage()
                        SettingsPage.Appearance -> AppearancePage()
                        SettingsPage.Storage -> StoragePage()
                        SettingsPage.About -> AboutPage()
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

// ── Hub ───────────────────────────────────────────────────────────────────────

@Composable
private fun HubPage(onOpen: (SettingsPage) -> Unit) {
    val context = LocalContext.current
    val contentLabel = AppPrefs.contentLanguages.firstOrNull { it.code == AppPrefs.contentLang(context) }?.label.orEmpty()
    val subtitleLabel = AppPrefs.subtitleLanguages.firstOrNull { it.code == AppPrefs.subtitleLang(context) }
        ?.label?.ifBlank { "خاموش" }.orEmpty()
    val speedLabel = AppPrefs.playbackSpeeds.firstOrNull { it.value == AppPrefs.playbackSpeed(context) }?.label.orEmpty()
    val sizeLabel = listOf("کوچک", "متوسط", "بزرگ")[UiPrefs.posterSize.coerceIn(0, 2)]

    // Brand card
    GlassPanel(level = GlassLevel.Elevated, shape = CinemaShapes.xlarge) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(GlassPrimaryGradient, CinemaShapes.medium)
                    .border(0.8.dp, GlassSelectedBorder, CinemaShapes.medium),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Movie, null, tint = CinemaOnPrimary, modifier = Modifier.size(28.dp))
            }
            Column {
                Text("Cinema", color = CinemaText, style = MaterialTheme.typography.titleLarge)
                Text("نسخه ${BuildConfig.VERSION_NAME}", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    CategoryCard(Icons.Rounded.Language, "زبان", "محتوا: $contentLabel  ·  زیرنویس: $subtitleLabel") { onOpen(SettingsPage.Language) }
    CategoryCard(Icons.Rounded.PlayArrow, "پخش", "سرعت پیش‌فرض: $speedLabel") { onOpen(SettingsPage.Playback) }
    CategoryCard(Icons.Rounded.Palette, "ظاهر", "اندازه پوستر: $sizeLabel") { onOpen(SettingsPage.Appearance) }
    CategoryCard(Icons.Rounded.Storage, "حافظه و داده", "پاک‌سازی حافظه پنهان و بازنشانی") { onOpen(SettingsPage.Storage) }
    CategoryCard(Icons.Rounded.Info, "درباره", "منابع داده و اطلاعات نسخه") { onOpen(SettingsPage.About) }
}

@Composable
private fun CategoryCard(icon: ImageVector, title: String, summary: String, onClick: () -> Unit) {
    GlassPanel(onClick = onClick, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier.size(46.dp).glassSurface(CinemaShapes.medium, GlassLevel.Subtle),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = CinemaPrimaryLight, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = CinemaText, style = MaterialTheme.typography.titleMedium)
                Text(summary, color = CinemaHint, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
}

// ── Language ──────────────────────────────────────────────────────────────────

@Composable
private fun LanguagePage() {
    val context = LocalContext.current
    var contentLang by remember { mutableStateOf(AppPrefs.contentLang(context)) }
    var subtitleLang by remember { mutableStateOf(AppPrefs.subtitleLang(context)) }
    var sheet by remember { mutableStateOf<SettingsSheet?>(null) }

    GlassSettingsGroup("زبان") {
        GlassSettingsRow(
            icon = Icons.Rounded.Language, title = "زبان محتوا", subtitle = "زبان اطلاعات فیلم و سریال",
            value = AppPrefs.contentLanguages.firstOrNull { it.code == contentLang }?.label.orEmpty(),
            onClick = { sheet = SettingsSheet.ContentLang }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Subtitles, title = "زبان زیرنویس", subtitle = "زیرنویس پیش‌فرض پخش‌کننده",
            value = AppPrefs.subtitleLanguages.firstOrNull { it.code == subtitleLang }?.label?.ifBlank { "خاموش" }.orEmpty(),
            onClick = { sheet = SettingsSheet.SubtitleLang }
        )
    }

    when (sheet) {
        SettingsSheet.ContentLang -> GlassBottomSheet(onDismiss = { sheet = null }, title = "زبان محتوا") {
            AppPrefs.contentLanguages.forEach { lang ->
                GlassOptionRow(lang.label, contentLang == lang.code, {
                    contentLang = lang.code
                    AppPrefs.setContentLang(context, lang.code)
                    sheet = null
                })
            }
        }
        SettingsSheet.SubtitleLang -> GlassBottomSheet(onDismiss = { sheet = null }, title = "زبان زیرنویس") {
            AppPrefs.subtitleLanguages.forEach { lang ->
                GlassOptionRow(lang.label.ifBlank { "خاموش" }, subtitleLang == lang.code, {
                    subtitleLang = lang.code
                    AppPrefs.setSubtitleLang(context, lang.code)
                    sheet = null
                })
            }
        }
        else -> Unit
    }
}

// ── Playback ──────────────────────────────────────────────────────────────────

@Composable
private fun PlaybackPage() {
    val context = LocalContext.current
    var speed by remember { mutableStateOf(AppPrefs.playbackSpeed(context)) }
    var autoPlay by remember { mutableStateOf(AppPrefs.autoPlay(context)) }
    var gesture by remember { mutableStateOf(AppPrefs.gestureSeek(context)) }
    var seekSec by remember { mutableStateOf(AppPrefs.seekSeconds(context)) }
    var remaining by remember { mutableStateOf(AppPrefs.showRemaining(context)) }
    var autoFull by remember { mutableStateOf(AppPrefs.autoFullscreen(context)) }
    var showSpeed by remember { mutableStateOf(false) }

    GlassSettingsGroup("پخش‌کننده") {
        GlassSettingsRow(
            icon = Icons.Rounded.Speed, title = "سرعت پیش‌فرض", subtitle = "سرعت شروع هر ویدیو",
            value = AppPrefs.playbackSpeeds.firstOrNull { it.value == speed }?.label.orEmpty(),
            onClick = { showSpeed = true }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.PlayArrow, title = "پخش خودکار", subtitle = "بعد از بارگذاری، ویدیو شروع شود",
            trailing = { GlassSwitch(autoPlay, { autoPlay = it; AppPrefs.setAutoPlay(context, it) }) },
            onClick = { autoPlay = !autoPlay; AppPrefs.setAutoPlay(context, autoPlay) }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Fullscreen, title = "شروع تمام‌صفحه", subtitle = "پخش‌کننده به‌صورت افقی باز شود",
            trailing = { GlassSwitch(autoFull, { autoFull = it; AppPrefs.setAutoFullscreen(context, it) }) },
            onClick = { autoFull = !autoFull; AppPrefs.setAutoFullscreen(context, autoFull) }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Timer, title = "نمایش زمان باقی‌مانده", subtitle = "به‌جای مدت کل ویدیو",
            trailing = { GlassSwitch(remaining, { remaining = it; AppPrefs.setShowRemaining(context, it) }) },
            onClick = { remaining = !remaining; AppPrefs.setShowRemaining(context, remaining) }
        )
    }

    GlassSettingsGroup("کنترل حرکتی") {
        GlassSettingsRow(
            icon = Icons.Rounded.TouchApp, title = "دو ضربه برای جلو و عقب", subtitle = "دو ضربه روی طرف چپ یا راست تصویر",
            trailing = { GlassSwitch(gesture, { gesture = it; AppPrefs.setGestureSeek(context, it) }) },
            onClick = { gesture = !gesture; AppPrefs.setGestureSeek(context, gesture) }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Tune, title = "مقدار جهش", subtitle = "ثانیه‌ها در هر جلو یا عقب رفتن",
            value = "$seekSec ثانیه"
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(5, 10, 15, 30).forEach { sec ->
                GlassChip("$sec ثانیه", seekSec == sec, { seekSec = sec; AppPrefs.setSeekSeconds(context, sec) })
            }
        }
    }

    if (showSpeed) {
        GlassBottomSheet(onDismiss = { showSpeed = false }, title = "سرعت پیش‌فرض پخش") {
            AppPrefs.playbackSpeeds.forEach { s ->
                GlassOptionRow(s.label, speed == s.value, {
                    speed = s.value
                    AppPrefs.setPlaybackSpeed(context, s.value)
                    showSpeed = false
                })
            }
        }
    }
}

// ── Appearance ────────────────────────────────────────────────────────────────

@Composable
private fun AppearancePage() {
    val context = LocalContext.current

    GlassSettingsGroup("پوسترها") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("اندازه پوستر", color = CinemaText, style = MaterialTheme.typography.titleSmall)
            Text("روی لیست‌ها و ردیف‌های صفحه اول اعمال می‌شود", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
            GlassSegmentedControl(
                options = listOf("کوچک", "متوسط", "بزرگ"),
                selectedIndex = UiPrefs.posterSize.coerceIn(0, 2),
                onSelect = { AppPrefs.setPosterSize(context, it) }
            )
        }
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Star, title = "نمایش امتیاز روی پوستر", subtitle = "نشان ستاره‌دار گوشه‌ی کارت",
            trailing = { GlassSwitch(UiPrefs.showRatings, { AppPrefs.setShowRatings(context, it) }) },
            onClick = { AppPrefs.setShowRatings(context, !UiPrefs.showRatings) }
        )
    }

    GlassSettingsGroup("بازخورد") {
        GlassSettingsRow(
            icon = Icons.Rounded.Vibration, title = "لرزش لمسی", subtitle = "لرزش کوتاه هنگام لمس دکمه‌ها",
            trailing = { GlassSwitch(UiPrefs.haptics, { AppPrefs.setHaptics(context, it) }) },
            onClick = { AppPrefs.setHaptics(context, !UiPrefs.haptics) }
        )
    }
}

// ── Storage ───────────────────────────────────────────────────────────────────

@Composable
private fun StoragePage() {
    val context = LocalContext.current
    var confirmReset by remember { mutableStateOf(false) }

    GlassSettingsGroup("حافظه") {
        GlassSettingsRow(
            icon = Icons.Rounded.Delete, title = "پاک کردن حافظه پنهان تصاویر",
            subtitle = "پوسترها دوباره از اینترنت بارگذاری می‌شوند",
            onClick = {
                context.imageLoader.memoryCache?.clear()
                context.imageLoader.diskCache?.clear()
                Toast.makeText(context, "حافظه پنهان پاک شد", Toast.LENGTH_SHORT).show()
            }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Refresh, title = "بازنشانی تنظیمات",
            subtitle = "همه‌ی تنظیمات به حالت پیش‌فرض برمی‌گردد",
            onClick = { confirmReset = true }
        )
    }

    if (confirmReset) {
        GlassDialog(
            onDismiss = { confirmReset = false },
            title = "بازنشانی تنظیمات",
            dismissLabel = "انصراف",
            confirmLabel = "بازنشانی",
            onConfirm = {
                AppPrefs.resetAll(context)
                confirmReset = false
                Toast.makeText(context, "تنظیمات بازنشانی شد. صفحه را ببندید و دوباره باز کنید.", Toast.LENGTH_LONG).show()
            }
        ) {
            Text("همه‌ی تنظیمات به حالت اولیه برمی‌گردند. مطمئن هستید؟", color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ── About ─────────────────────────────────────────────────────────────────────

@Composable
private fun AboutPage() {
    var showSources by remember { mutableStateOf(false) }

    GlassSettingsGroup("اطلاعات برنامه") {
        GlassSettingsRow(icon = Icons.Rounded.Info, title = "Cinema", subtitle = "نسخه برنامه", value = BuildConfig.VERSION_NAME)
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Storage, title = "منابع داده",
            subtitle = "TMDB · AniList · IMDb · Cinezo",
            onClick = { showSources = true }
        )
    }

    if (showSources) {
        GlassDialog(onDismiss = { showSources = false }, title = "منابع داده") {
            listOf(
                "TMDB — اطلاعات فیلم، سریال، اشخاص و پیشنهادها",
                "AniList — فهرست و اطلاعات انیمه",
                "IMDb — پیشنهاد جستجو",
                "Cinezo — پخش‌کننده"
            ).forEach {
                Text(it, color = CinemaMuted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "این برنامه از TMDB API استفاده می‌کند ولی توسط TMDB تأیید یا پشتیبانی نشده است.",
                color = CinemaHint, style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
