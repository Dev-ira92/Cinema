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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import com.cinema.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.launch
import com.cinema.BuildConfig
import com.cinema.data.AppPrefs
import com.cinema.ui.components.pressable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import com.cinema.ui.theme.Palette
import com.cinema.ui.theme.AppTheme
import com.cinema.data.I18n
import com.cinema.data.DownloadsStorage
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
    About("درباره"),
    Trackers("منابع تورنت")
}

private enum class SettingsSheet { AppLang, TranslateLang, ContentLang, SubtitleLang, Speed }

/**
 * Settings hub: a short list of category cards (each shows a one-line summary of its current values).
 * Tapping a card opens that category's page, so no single screen is long or crowded.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit, onAccountClick: () -> Unit = {}) {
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
                        null -> HubPage(onOpen = { page = it }, onAccount = onAccountClick)
                        SettingsPage.Language -> LanguagePage()
                        SettingsPage.Playback -> PlaybackPage()
                        SettingsPage.Appearance -> AppearancePage()
                        SettingsPage.Storage -> StoragePage()
                        SettingsPage.About -> AboutPage()
                        SettingsPage.Trackers -> TrackersPage()
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

// ── Hub ───────────────────────────────────────────────────────────────────────

@Composable
private fun HubPage(onOpen: (SettingsPage) -> Unit, onAccount: () -> Unit) {
    val context = LocalContext.current
    val contentLabel = AppPrefs.contentLanguages.firstOrNull { it.code == AppPrefs.contentLang(context) }?.label.orEmpty()
    val subtitleLabel = AppPrefs.subtitleLanguages.firstOrNull { it.code == AppPrefs.subtitleLang(context) }
        ?.label?.ifBlank { "خاموش" }.orEmpty()
    val speedLabel = AppPrefs.playbackSpeeds.firstOrNull { it.value == AppPrefs.playbackSpeed(context) }?.label.orEmpty()
    val sizeLabel = listOf("کوچک", "متوسط", "بزرگ")[UiPrefs.posterSize.coerceIn(0, 2)]

    Text(
        "تنظیمات برنامه و تجربه تماشای خود را از این بخش مدیریت کن.",
        color = CinemaHint,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
    )

    // Brand card
    GlassPanel(level = GlassLevel.Elevated, shape = CinemaShapes.xlarge) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.cinema.R.drawable.app_logo),
                contentDescription = "Cinema",
                modifier = Modifier.size(52.dp).clip(CinemaShapes.medium)
            )
            Column {
                Text("Cinema", color = CinemaText, style = MaterialTheme.typography.titleLarge)
                Text("نسخه ${BuildConfig.VERSION_NAME}", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    CategoryCard(
        Icons.Rounded.Person, "حساب کاربری",
        com.cinema.data.UserProfile.name.ifBlank { "نام، دسته‌بندی و بازیگر مورد علاقه" },
        onAccount
    )
    CategoryCard(Icons.Rounded.Language, "زبان", "برنامه: ${I18n.languages.firstOrNull { it.code == I18n.lang }?.label.orEmpty()}  ·  محتوا: $contentLabel  ·  زیرنویس: $subtitleLabel") { onOpen(SettingsPage.Language) }
    CategoryCard(Icons.Rounded.PlayArrow, "پخش", "سرعت پیش‌فرض: $speedLabel") { onOpen(SettingsPage.Playback) }
    CategoryCard(Icons.Rounded.Palette, "ظاهر", "اندازه پوستر: $sizeLabel") { onOpen(SettingsPage.Appearance) }
    CategoryCard(Icons.Rounded.Storage, "حافظه و داده", "فیلم‌های دانلودشده، حافظه پنهان و بازنشانی") { onOpen(SettingsPage.Storage) }
    CategoryCard(Icons.Rounded.Movie, "منابع تورنت", "UNIT3D، Jackett، Prowlarr و اولویت منابع") { onOpen(SettingsPage.Trackers) }
    CategoryCard(Icons.Rounded.Info, "درباره", "نسخه Cinema") { onOpen(SettingsPage.About) }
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
                Text(summary, color = CinemaHint, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "باز کردن $title",
                tint = CinemaMuted,
                modifier = Modifier.size(20.dp)
            )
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
            icon = Icons.Rounded.Translate, title = "زبان برنامه", subtitle = "منوها و متن‌های کل برنامه",
            value = I18n.languages.firstOrNull { it.code == I18n.lang }?.label.orEmpty(),
            onClick = { sheet = SettingsSheet.AppLang }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Translate, title = "ترجمه‌ی توضیحات به",
            subtitle = "دکمه‌ی ترجمه در صفحه‌ی فیلم، سریال و بازیگر",
            value = I18n.languages.firstOrNull { it.code == AppPrefs.translateLang(context) }?.label.orEmpty(),
            onClick = { sheet = SettingsSheet.TranslateLang }
        )
        GlassSettingsDivider()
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
        SettingsSheet.AppLang -> GlassBottomSheet(onDismiss = { sheet = null }, title = "زبان برنامه") {
            I18n.languages.forEach { l ->
                GlassOptionRow(l.label, I18n.lang == l.code, {
                    I18n.setLanguage(context, l.code)
                    sheet = null
                    if (l.code != "fa") Toast.makeText(context, "ترجمه‌ی متن‌ها در اولین استفاده به اینترنت نیاز دارد", Toast.LENGTH_LONG).show()
                })
            }
        }
        SettingsSheet.TranslateLang -> GlassBottomSheet(onDismiss = { sheet = null }, title = "ترجمه‌ی توضیحات به") {
            I18n.languages.forEach { l ->
                GlassOptionRow(l.label, AppPrefs.translateLang(context) == l.code, {
                    AppPrefs.setTranslateLang(context, l.code)
                    sheet = null
                })
            }
        }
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

// ── Torrent trackers ─────────────────────────────────────────────────────────

@Composable
private fun TrackersPage() {
    val context = LocalContext.current
    var trackerUrl by rememberSaveable { mutableStateOf(AppPrefs.unit3dUrl(context)) }
    var apiToken by remember { mutableStateOf(AppPrefs.unit3dToken(context)) }
    var showToken by rememberSaveable { mutableStateOf(false) }
    var providerOrder by remember { mutableStateOf(AppPrefs.torrentProviderOrder(context)) }
    var enabledProviders by remember { mutableStateOf(AppPrefs.enabledTorrentProviders(context)) }
    var jackettUrl by rememberSaveable { mutableStateOf(AppPrefs.jackettUrl(context)) }
    var jackettKey by remember { mutableStateOf(AppPrefs.jackettApiKey(context)) }
    var showJackettKey by rememberSaveable { mutableStateOf(false) }
    var prowlarrUrl by rememberSaveable { mutableStateOf(AppPrefs.prowlarrUrl(context)) }
    var prowlarrKey by remember { mutableStateOf(AppPrefs.prowlarrApiKey(context)) }
    var showProwlarrKey by rememberSaveable { mutableStateOf(false) }

    // A local configuration summary only: it deliberately does not claim that a
    // remote tracker is reachable until a real connection test is implemented.
    val configuredTrackerCount = listOf(
        trackerUrl.isNotBlank() && apiToken.isNotBlank(),
        jackettUrl.isNotBlank() && jackettKey.isNotBlank(),
        prowlarrUrl.isNotBlank() && prowlarrKey.isNotBlank()
    ).count { it }
    val enabledProviderCount = enabledProviders.size
    GlassSettingsGroup("وضعیت منابع تورنت") {
        Text(
            "این خلاصه فقط کامل‌بودن اطلاعات ذخیره‌شده را نشان می‌دهد؛ اتصال واقعی سرورها هنوز آزمایش نشده است.",
            color = CinemaHint,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
        GlassSettingsRow(
            icon = Icons.Rounded.Check,
            title = "اتصال‌های شخصی تنظیم‌شده",
            subtitle = "UNIT3D، Jackett و Prowlarr",
            value = "$configuredTrackerCount از ۳"
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Tune,
            title = "منابع فعال برای جست‌وجو",
            subtitle = "منابع روشن در فهرست اولویت‌ها",
            value = "$enabledProviderCount"
        )
    }

    GlassSettingsGroup("اتصال UNIT3D") {
        Text(
            "آدرس اصلی Tracker و API Token حساب خود را وارد کن. توکن به‌صورت رمزگذاری‌شده با Android Keystore نگهداری می‌شود. آدرس باید HTTPS باشد.",
            color = CinemaHint,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
        OutlinedTextField(
            value = trackerUrl,
            onValueChange = { trackerUrl = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            label = { Text("آدرس Tracker (مثلاً https://tracker.example)") },
            singleLine = true
        )
        OutlinedTextField(
            value = apiToken,
            onValueChange = { apiToken = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            label = { Text("UNIT3D API Token") },
            singleLine = true,
            visualTransformation = if (showToken) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
            trailingIcon = {
                androidx.compose.material3.TextButton(onClick = { showToken = !showToken }) {
                    Text(if (showToken) "مخفی" else "نمایش")
                }
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    val cleanUrl = trackerUrl.trim().trimEnd('/')
                    val valid = runCatching { java.net.URI(cleanUrl).let { it.scheme == "https" && !it.host.isNullOrBlank() } }.getOrDefault(false)
                    if (!valid) Toast.makeText(context, "آدرس HTTPS معتبر وارد کن", Toast.LENGTH_SHORT).show()
                    else if (apiToken.isBlank()) Toast.makeText(context, "API Token را وارد کن", Toast.LENGTH_SHORT).show()
                    else {
                        AppPrefs.setUnit3dCredentials(context, cleanUrl, apiToken)
                        Toast.makeText(context, "تنظیمات UNIT3D ذخیره شد", Toast.LENGTH_SHORT).show()
                    }
                }, modifier = Modifier.weight(1f)
            ) { Text("ذخیره") }
            OutlinedButton(
                onClick = {
                    trackerUrl = ""; apiToken = ""
                    AppPrefs.setUnit3dCredentials(context, "", "")
                    Toast.makeText(context, "اتصال UNIT3D پاک شد", Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.weight(1f)
            ) { Text("پاک‌کردن") }
        }
    }

    GlassSettingsGroup("اتصال Jackett") {
        Text("آدرس سرور Jackett و API Key را وارد کن. کلید با Android Keystore رمزگذاری می‌شود؛ آدرس باید HTTPS باشد.",
            color = CinemaHint, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        OutlinedTextField(value = jackettUrl, onValueChange = { jackettUrl = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            label = { Text("آدرس Jackett (مثلاً https://server.example)") }, singleLine = true)
        OutlinedTextField(value = jackettKey, onValueChange = { jackettKey = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), label = { Text("Jackett API Key") },
            singleLine = true,
            visualTransformation = if (showJackettKey) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
            trailingIcon = { androidx.compose.material3.TextButton(onClick = { showJackettKey = !showJackettKey }) { Text(if (showJackettKey) "مخفی" else "نمایش") } })
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val clean = jackettUrl.trim().trimEnd('/')
                val valid = runCatching { java.net.URI(clean).let { it.scheme == "https" && !it.host.isNullOrBlank() } }.getOrDefault(false)
                if (!valid) Toast.makeText(context, "آدرس HTTPS معتبر وارد کن", Toast.LENGTH_SHORT).show()
                else if (jackettKey.isBlank()) Toast.makeText(context, "API Key را وارد کن", Toast.LENGTH_SHORT).show()
                else { AppPrefs.setJackettCredentials(context, clean, jackettKey); Toast.makeText(context, "تنظیمات Jackett ذخیره شد", Toast.LENGTH_SHORT).show() }
            }, modifier = Modifier.weight(1f)) { Text("ذخیره") }
            OutlinedButton(onClick = { jackettUrl = ""; jackettKey = ""; AppPrefs.setJackettCredentials(context, "", ""); Toast.makeText(context, "اتصال Jackett پاک شد", Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f)) { Text("پاک‌کردن") }
        }
    }

    GlassSettingsGroup("اتصال Prowlarr") {
        Text("آدرس سرور Prowlarr و API Key را وارد کن. کلید با Android Keystore رمزگذاری می‌شود؛ آدرس باید HTTPS باشد.",
            color = CinemaHint, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        OutlinedTextField(value = prowlarrUrl, onValueChange = { prowlarrUrl = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            label = { Text("آدرس Prowlarr (مثلاً https://server.example)") }, singleLine = true)
        OutlinedTextField(value = prowlarrKey, onValueChange = { prowlarrKey = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), label = { Text("Prowlarr API Key") },
            singleLine = true,
            visualTransformation = if (showProwlarrKey) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
            trailingIcon = { androidx.compose.material3.TextButton(onClick = { showProwlarrKey = !showProwlarrKey }) { Text(if (showProwlarrKey) "مخفی" else "نمایش") } })
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val clean = prowlarrUrl.trim().trimEnd('/')
                val valid = runCatching { java.net.URI(clean).let { it.scheme == "https" && !it.host.isNullOrBlank() } }.getOrDefault(false)
                if (!valid) Toast.makeText(context, "آدرس HTTPS معتبر وارد کن", Toast.LENGTH_SHORT).show()
                else if (prowlarrKey.isBlank()) Toast.makeText(context, "API Key را وارد کن", Toast.LENGTH_SHORT).show()
                else { AppPrefs.setProwlarrCredentials(context, clean, prowlarrKey); Toast.makeText(context, "تنظیمات Prowlarr ذخیره شد", Toast.LENGTH_SHORT).show() }
            }, modifier = Modifier.weight(1f)) { Text("ذخیره") }
            OutlinedButton(onClick = { prowlarrUrl = ""; prowlarrKey = ""; AppPrefs.setProwlarrCredentials(context, "", ""); Toast.makeText(context, "اتصال Prowlarr پاک شد", Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f)) { Text("پاک‌کردن") }
        }
    }

    GlassSettingsGroup("مدیریت منابع جست‌وجو") {
        Text(
            "منابعی را که می‌خواهی در جست‌وجو استفاده شوند روشن یا خاموش کن. با دکمه‌های بالا و پایین، اولویت هر منبع را تغییر بده. تنظیمات به‌صورت خودکار ذخیره می‌شوند.",
            color = CinemaHint, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
        providerOrder.forEachIndexed { index, id ->
            val provider = AppPrefs.torrentProviders.firstOrNull { it.id == id } ?: return@forEachIndexed
            GlassSettingsRow(
                icon = Icons.Rounded.Tune, title = provider.label,
                subtitle = when (id) {
                    "unit3d" -> "فقط با اتصال و API Token معتبر"
                    "jackett" -> "فقط با آدرس سرور و API Key معتبر"
                    "prowlarr" -> "فقط با آدرس سرور و API Key معتبر"
                    else -> "اولویت ${index + 1}"
                },
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        androidx.compose.material3.TextButton(enabled = index > 0, onClick = {
                            val next = providerOrder.toMutableList(); val item = next.removeAt(index); next.add(index - 1, item)
                            providerOrder = next; AppPrefs.setTorrentProviderOrder(context, next)
                        }) { Text("↑") }
                        androidx.compose.material3.TextButton(enabled = index < providerOrder.lastIndex, onClick = {
                            val next = providerOrder.toMutableList(); val item = next.removeAt(index); next.add(index + 1, item)
                            providerOrder = next; AppPrefs.setTorrentProviderOrder(context, next)
                        }) { Text("↓") }
                        GlassSwitch(id in enabledProviders, { checked ->
                            enabledProviders = if (checked) enabledProviders + id else enabledProviders - id
                            AppPrefs.setTorrentProviderEnabled(context, id, checked)
                        })
                    }
                }
            )
            if (index < providerOrder.lastIndex) GlassSettingsDivider()
        }
    }

    var pickRules by remember { mutableStateOf(AppPrefs.pickRules(context)) }
    var showPreferredGroupsDialog by remember { mutableStateOf(false) }
    var showBlockedGroupsDialog by remember { mutableStateOf(false) }
    var showBlockedKeywordsDialog by remember { mutableStateOf(false) }
    var preferredGroupsDraft by remember { mutableStateOf(pickRules.preferredReleaseGroups) }
    var blockedGroupsDraft by remember { mutableStateOf(pickRules.blockedReleaseGroups) }
    var blockedKeywordsDraft by remember { mutableStateOf(pickRules.blockedKeywords) }
    GlassSettingsGroup("قوانین انتخاب هوشمند (Pick Rules)") {
        Text("قوانین زیر روی امتیازدهی و فیلتر نتایج تورنت اعمال می‌شوند و پس از خروج از برنامه باقی می‌مانند.",
            color = CinemaHint, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        GlassSettingsRow(
            icon = Icons.Rounded.Tune, title = "کیفیت ترجیحی",
            subtitle = "کیفیت انتخابی در رتبه‌بندی اولویت می‌گیرد؛ کیفیت‌های دیگر حذف نمی‌شوند",
            value = when (pickRules.preferredResolution) {
                "2160p" -> "4K · 2160p"
                "1080p" -> "Full HD · 1080p"
                "720p" -> "HD · 720p"
                else -> "خودکار · همه کیفیت‌ها"
            }, onClick = {
                val values = listOf("1080p", "2160p", "720p", "auto")
                val current = values.indexOf(pickRules.preferredResolution).let { if (it < 0) 0 else it }
                val next = values[(current + 1).mod(values.size)]
                pickRules = pickRules.copy(preferredResolution = next); AppPrefs.setPickRules(context, pickRules)
            }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Storage, title = "حداقل تعداد سید", subtitle = "کمتر از این مقدار امتیاز کمتری می‌گیرد",
            value = if (pickRules.minimumSeeds == 0) "بدون محدودیت" else pickRules.minimumSeeds.toString(), onClick = {
                val values = listOf(0, 1, 5, 10, 20, 50)
                val next = values[(values.indexOf(pickRules.minimumSeeds) + 1).mod(values.size)]
                pickRules = pickRules.copy(minimumSeeds = next); AppPrefs.setPickRules(context, pickRules)
            }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Storage, title = "حداکثر حجم فایل", subtitle = "فایل‌های بزرگ‌تر از این مقدار حذف می‌شوند",
            value = if (pickRules.maximumSizeGb == 0) "بدون محدودیت" else "${pickRules.maximumSizeGb} GB", onClick = {
                val values = listOf(0, 2, 5, 10, 20, 50, 100)
                val next = values[(values.indexOf(pickRules.maximumSizeGb) + 1).mod(values.size)]
                pickRules = pickRules.copy(
                    maximumSizeGb = next,
                    minimumSizeGb = if (next > 0 && pickRules.minimumSizeGb > next) next else pickRules.minimumSizeGb
                ); AppPrefs.setPickRules(context, pickRules)
            }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Storage, title = "حداقل حجم فایل",
            subtitle = "فایل‌های کوچک‌تر از این مقدار حذف می‌شوند؛ حجم نامشخص حفظ می‌شود",
            value = if (pickRules.minimumSizeGb == 0) "بدون محدودیت" else "${pickRules.minimumSizeGb} GB", onClick = {
                val values = listOf(0, 1, 2, 5)
                val next = values[(values.indexOf(pickRules.minimumSizeGb).coerceAtLeast(0) + 1) % values.size]
                pickRules = pickRules.copy(
                    minimumSizeGb = next,
                    maximumSizeGb = if (pickRules.maximumSizeGb > 0 && pickRules.maximumSizeGb < next) next else pickRules.maximumSizeGb
                ); AppPrefs.setPickRules(context, pickRules)
            }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Star, title = "گروه‌های انتشار ترجیحی",
            subtitle = "نام گروه‌ها را با ویرگول جدا کن؛ نسخه‌های این گروه‌ها امتیاز بیشتری می‌گیرند",
            value = pickRules.preferredReleaseGroups.ifBlank { "بدون ترجیح" },
            onClick = { preferredGroupsDraft = pickRules.preferredReleaseGroups; showPreferredGroupsDialog = true }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Delete, title = "گروه‌های انتشار مسدود",
            subtitle = "نسخه‌های گروه‌های واردشده از نتایج حذف می‌شوند؛ گروه نامشخص حذف نمی‌شود",
            value = pickRules.blockedReleaseGroups.ifBlank { "هیچ‌کدام" },
            onClick = { blockedGroupsDraft = pickRules.blockedReleaseGroups; showBlockedGroupsDialog = true }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Delete,
            title = "کلمات و عبارات نامطلوب",
            subtitle = "هر عبارت را با ویرگول جدا کن؛ نتیجه‌هایی که عنوانشان شامل این عبارت‌ها باشد حذف می‌شوند",
            value = pickRules.blockedKeywords.ifBlank { "بدون محدودیت" },
            onClick = { blockedKeywordsDraft = pickRules.blockedKeywords; showBlockedKeywordsDialog = true }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Star,
            title = "قانون HDR و Dolby Vision",
            subtitle = when (pickRules.hdrMode) {
                AppPrefs.HDR_MODE_ANY -> "همه نسخه‌ها بدون ترجیح HDR نمایش داده شوند"
                AppPrefs.HDR_MODE_PREFER_DV -> "Dolby Vision بالاتر از HDR معمولی قرار می‌گیرد؛ بقیه حذف نمی‌شوند"
                AppPrefs.HDR_MODE_REQUIRE_HDR -> "فقط نسخه‌های دارای HDR یا Dolby Vision نمایش داده شوند"
                AppPrefs.HDR_MODE_REQUIRE_DV -> "فقط نسخه‌های Dolby Vision نمایش داده شوند"
                else -> "نسخه‌های HDR اولویت می‌گیرند؛ نسخه‌های دیگر هم باقی می‌مانند"
            },
            value = when (pickRules.hdrMode) {
                AppPrefs.HDR_MODE_ANY -> "بدون ترجیح"
                AppPrefs.HDR_MODE_PREFER_DV -> "اولویت Dolby Vision"
                AppPrefs.HDR_MODE_REQUIRE_HDR -> "فقط HDR و بالاتر"
                AppPrefs.HDR_MODE_REQUIRE_DV -> "فقط Dolby Vision"
                else -> "اولویت HDR"
            },
            onClick = {
                val modes = listOf(AppPrefs.HDR_MODE_PREFER_HDR, AppPrefs.HDR_MODE_PREFER_DV, AppPrefs.HDR_MODE_ANY, AppPrefs.HDR_MODE_REQUIRE_HDR, AppPrefs.HDR_MODE_REQUIRE_DV)
                val next = modes[(modes.indexOf(pickRules.hdrMode).coerceAtLeast(0) + 1) % modes.size]
                pickRules = pickRules.copy(hdrMode = next); AppPrefs.setPickRules(context, pickRules)
            }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Star,
            title = "ترجیح صدای Dolby Atmos",
            subtitle = "نسخه‌هایی که در عنوانشان Dolby Atmos مشخص شده باشد، امتیاز بیشتری می‌گیرند؛ سایر نسخه‌ها حذف نمی‌شوند",
            trailing = { GlassSwitch(pickRules.preferAtmos, { checked ->
                pickRules = pickRules.copy(preferAtmos = checked); AppPrefs.setPickRules(context, pickRules)
            }) }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Tune,
            title = "نحوه نمایش نسخه‌های پرده‌ای",
            subtitle = when (pickRules.camReleaseMode) {
                AppPrefs.CAM_MODE_SHOW_ALL -> "همه نسخه‌ها با امتیازدهی عادی نمایش داده شوند"
                AppPrefs.CAM_MODE_EXCLUDE -> "CAM، TS و نسخه‌های مشابه از نتایج حذف شوند"
                else -> "نسخه‌های غیرپرده‌ای بالاتر؛ نسخه‌های پرده‌ای همچنان قابل مشاهده‌اند"
            },
            value = when (pickRules.camReleaseMode) {
                AppPrefs.CAM_MODE_SHOW_ALL -> "نمایش همه نسخه‌ها"
                AppPrefs.CAM_MODE_EXCLUDE -> "حذف نسخه‌های پرده‌ای"
                else -> "اولویت غیرپرده‌ای"
            },
            onClick = {
                val modes = listOf(
                    AppPrefs.CAM_MODE_PREFER_NON_CAM,
                    AppPrefs.CAM_MODE_SHOW_ALL,
                    AppPrefs.CAM_MODE_EXCLUDE
                )
                val next = modes[(modes.indexOf(pickRules.camReleaseMode).coerceAtLeast(0) + 1) % modes.size]
                pickRules = pickRules.copy(camReleaseMode = next)
                AppPrefs.setPickRules(context, pickRules)
            }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Language,
            title = "زبان صدای ترجیحی",
            subtitle = "نسخه‌هایی که زبان صدایشان در عنوان مشخص است، اولویت می‌گیرند؛ موارد نامشخص حذف نمی‌شوند",
            value = pickLanguageLabel(pickRules.preferredAudioLanguage),
            onClick = {
                val values = listOf("any", "fa", "en", "ar", "tr", "ja", "fr", "de", "ru", "es", "hi")
                val next = values[(values.indexOf(pickRules.preferredAudioLanguage).coerceAtLeast(0) + 1) % values.size]
                pickRules = pickRules.copy(preferredAudioLanguage = next)
                AppPrefs.setPickRules(context, pickRules)
            }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Subtitles,
            title = "زبان زیرنویس ترجیحی",
            subtitle = "نسخه‌هایی با برچسب زبان زیرنویس ترجیحی بالاتر می‌آیند؛ نبود برچسب باعث حذف نمی‌شود",
            value = pickLanguageLabel(pickRules.preferredSubtitleLanguage),
            onClick = {
                val values = listOf("any", "fa", "en", "ar", "tr", "ja", "fr", "de", "ru", "es", "hi")
                val next = values[(values.indexOf(pickRules.preferredSubtitleLanguage).coerceAtLeast(0) + 1) % values.size]
                pickRules = pickRules.copy(preferredSubtitleLanguage = next)
                AppPrefs.setPickRules(context, pickRules)
            }
        )
    }
    if (showPreferredGroupsDialog) {
        GlassDialog(
            onDismiss = { showPreferredGroupsDialog = false },
            title = "گروه‌های انتشار ترجیحی",
            dismissLabel = "انصراف",
            confirmLabel = "ذخیره",
            onConfirm = {
                pickRules = pickRules.copy(preferredReleaseGroups = preferredGroupsDraft.trim())
                AppPrefs.setPickRules(context, pickRules)
                showPreferredGroupsDialog = false
            }
        ) {
            OutlinedTextField(
                value = preferredGroupsDraft,
                onValueChange = { preferredGroupsDraft = it.take(500) },
                modifier = Modifier.fillMaxWidth(),
                label = { androidx.compose.material3.Text("مثلاً گروه‌های معتبر") },
                placeholder = { androidx.compose.material3.Text("GROUP1, GROUP2, GROUP3") },
                minLines = 2
            )
        }
    }
    if (showBlockedGroupsDialog) {
        GlassDialog(
            onDismiss = { showBlockedGroupsDialog = false },
            title = "گروه‌های انتشار مسدود",
            dismissLabel = "انصراف",
            confirmLabel = "ذخیره",
            onConfirm = {
                pickRules = pickRules.copy(blockedReleaseGroups = blockedGroupsDraft.trim())
                AppPrefs.setPickRules(context, pickRules)
                showBlockedGroupsDialog = false
            }
        ) {
            OutlinedTextField(
                value = blockedGroupsDraft,
                onValueChange = { blockedGroupsDraft = it.take(500) },
                modifier = Modifier.fillMaxWidth(),
                label = { androidx.compose.material3.Text("گروه‌هایی که نمی‌خواهی") },
                placeholder = { androidx.compose.material3.Text("GROUP1, GROUP2, GROUP3") },
                minLines = 2
            )
        }
    }
    if (showBlockedKeywordsDialog) {
        GlassDialog(
            onDismiss = { showBlockedKeywordsDialog = false },
            title = "کلمات و عبارات نامطلوب",
            dismissLabel = "انصراف",
            confirmLabel = "ذخیره",
            onConfirm = {
                pickRules = pickRules.copy(blockedKeywords = blockedKeywordsDraft.trim())
                AppPrefs.setPickRules(context, pickRules)
                showBlockedKeywordsDialog = false
            }
        ) {
            OutlinedTextField(
                value = blockedKeywordsDraft,
                onValueChange = { blockedKeywordsDraft = it.take(500) },
                modifier = Modifier.fillMaxWidth(),
                label = { androidx.compose.material3.Text("عبارت‌های مسدود") },
                placeholder = { androidx.compose.material3.Text("CAM, SAMPLE, LOW QUALITY") },
                minLines = 2
            )
        }
    }
}

private fun pickLanguageLabel(code: String): String = when (code) {
    "fa" -> "فارسی"
    "en" -> "English"
    "ar" -> "عربی"
    "tr" -> "ترکی"
    "ja" -> "ژاپنی"
    "fr" -> "فرانسوی"
    "de" -> "آلمانی"
    "ru" -> "روسی"
    "es" -> "اسپانیایی"
    "hi" -> "هندی"
    else -> "بدون ترجیح"
}

// ── Playback ──────────────────────────────────────────────────────────────────

@Composable
private fun PlaybackPage() {
    val context = LocalContext.current
    var source by rememberSaveable { mutableStateOf("global") }
    var speed by remember(source) { mutableStateOf(AppPrefs.playbackSpeed(context, source)) }
    var subtitleLang by remember(source) { mutableStateOf(AppPrefs.subtitleLang(context, source)) }
    var autoPlay by remember(source) { mutableStateOf(AppPrefs.autoPlay(context, source)) }
    var gesture by remember(source) { mutableStateOf(AppPrefs.gestureSeek(context, source)) }
    var seekSec by remember(source) { mutableStateOf(AppPrefs.seekSeconds(context, source)) }
    var remaining by remember(source) { mutableStateOf(AppPrefs.showRemaining(context, source)) }
    var autoFull by remember(source) { mutableStateOf(AppPrefs.autoFullscreen(context, source)) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSubtitle by remember { mutableStateOf(false) }

    GlassSettingsGroup("پروفایل تنظیمات پخش") {
        Text("تنظیمات هر سرور جداگانه ذخیره می‌شود.", color = CinemaHint,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip("Global Server", source == "global", { source = "global" })
            GlassChip("Internal Server", source == "internal", { source = "internal" })
        }
    }

    GlassSettingsGroup("پخش‌کننده") {
        GlassSettingsRow(
            icon = Icons.Rounded.Subtitles, title = "زبان زیرنویس", subtitle = "زبان پیش‌فرض همین سرور",
            value = AppPrefs.subtitleLanguages.firstOrNull { it.code == subtitleLang }?.label?.ifBlank { "خاموش" }.orEmpty(),
            onClick = { showSubtitle = true }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Speed, title = "سرعت پیش‌فرض", subtitle = "سرعت شروع هر ویدیو",
            value = AppPrefs.playbackSpeeds.firstOrNull { it.value == speed }?.label.orEmpty(),
            onClick = { showSpeed = true }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.PlayArrow, title = "پخش خودکار", subtitle = "بعد از بارگذاری، ویدیو شروع شود",
            trailing = { GlassSwitch(autoPlay, { autoPlay = it; AppPrefs.setAutoPlay(context, it, source) }) },
            onClick = { autoPlay = !autoPlay; AppPrefs.setAutoPlay(context, autoPlay, source) }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Fullscreen, title = "شروع تمام‌صفحه", subtitle = "پخش‌کننده به‌صورت افقی باز شود",
            trailing = { GlassSwitch(autoFull, { autoFull = it; AppPrefs.setAutoFullscreen(context, it, source) }) },
            onClick = { autoFull = !autoFull; AppPrefs.setAutoFullscreen(context, autoFull, source) }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Timer, title = "نمایش زمان باقی‌مانده", subtitle = "به‌جای مدت کل ویدیو",
            trailing = { GlassSwitch(remaining, { remaining = it; AppPrefs.setShowRemaining(context, it, source) }) },
            onClick = { remaining = !remaining; AppPrefs.setShowRemaining(context, remaining, source) }
        )
    }

    var cineProUrl by rememberSaveable { mutableStateOf(AppPrefs.cineProBaseUrl(context)) }
    var cineProTesting by remember { mutableStateOf(false) }
    var cineProStatus by remember { mutableStateOf("") }
    val cineProScope = androidx.compose.runtime.rememberCoroutineScope()
    GlassSettingsGroup("اتصال CinePro Core") {
        Text(
            "برای استفاده از منابع چندگانه، آدرس سرور شخصی CinePro Core را وارد کن. این برنامه به‌تنهایی Backend را میزبانی نمی‌کند؛ سرور باید روی رایانه یا شبکه خانگی در حال اجرا باشد.",
            color = CinemaHint, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
        OutlinedTextField(
            value = cineProUrl, onValueChange = { cineProUrl = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            label = { Text("مثلاً http://192.168.1.10:3000") }, singleLine = true
        )
        if (cineProStatus.isNotBlank()) {
            Text(cineProStatus, color = CinemaHint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (com.cinema.data.api.CineProCoreClient.validBase(cineProUrl)) {
                    AppPrefs.setCineProBaseUrl(context, cineProUrl)
                    Toast.makeText(context, "آدرس CinePro Core ذخیره شد", Toast.LENGTH_SHORT).show()
                } else Toast.makeText(context, "آدرس HTTP یا HTTPS معتبر وارد کن", Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.weight(1f)) { Text("ذخیره") }
            OutlinedButton(onClick = {
                if (com.cinema.data.api.CineProCoreClient.validBase(cineProUrl)) {
                    AppPrefs.setCineProBaseUrl(context, cineProUrl)
                    cineProTesting = true; cineProStatus = "در حال بررسی اتصال…"
                    cineProScope.launch {
                        val result = com.cinema.data.api.CineProCoreClient.health(context)
                        cineProStatus = result.fold({ "متصل: $it" }, { "اتصال ناموفق: ${it.message ?: "خطای نامشخص"}" })
                        cineProTesting = false
                    }
                } else Toast.makeText(context, "ابتدا آدرس معتبر وارد کن", Toast.LENGTH_SHORT).show()
            }, enabled = !cineProTesting, modifier = Modifier.weight(1f)) { Text(if (cineProTesting) "در حال بررسی…" else "تست اتصال") }
            OutlinedButton(onClick = {
                cineProUrl = ""; AppPrefs.setCineProBaseUrl(context, ""); cineProStatus = ""
                Toast.makeText(context, "آدرس CinePro Core پاک شد", Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.weight(1f)) { Text("پاک‌کردن") }
        }
    }

    var vidSrcScraperUrl by rememberSaveable { mutableStateOf(AppPrefs.vidSrcScraperBaseUrl(context)) }
    var vidSrcTesting by remember { mutableStateOf(false) }
    var vidSrcStatus by remember { mutableStateOf("") }
    val vidSrcScope = androidx.compose.runtime.rememberCoroutineScope()
    GlassSettingsGroup("اتصال VidSrc Scraper") {
        Text(
            "این سرویس جدا از اپ اجرا می‌شود و به Node.js، Playwright و Chromium نیاز دارد. آدرس API را پس از اجرای سرویس وارد کن.",
            color = CinemaHint, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
        OutlinedTextField(
            value = vidSrcScraperUrl, onValueChange = { vidSrcScraperUrl = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            label = { Text("مثلاً http://192.168.1.10:4000") }, singleLine = true
        )
        if (vidSrcStatus.isNotBlank()) Text(vidSrcStatus, color = CinemaHint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (com.cinema.data.api.VidSrcScraperClient.validBase(vidSrcScraperUrl)) {
                    AppPrefs.setVidSrcScraperBaseUrl(context, vidSrcScraperUrl)
                    Toast.makeText(context, "آدرس VidSrc Scraper ذخیره شد", Toast.LENGTH_SHORT).show()
                } else Toast.makeText(context, "آدرس HTTP یا HTTPS معتبر وارد کن", Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.weight(1f)) { Text("ذخیره") }
            OutlinedButton(onClick = {
                if (com.cinema.data.api.VidSrcScraperClient.validBase(vidSrcScraperUrl)) {
                    AppPrefs.setVidSrcScraperBaseUrl(context, vidSrcScraperUrl)
                    vidSrcTesting = true; vidSrcStatus = "در حال بررسی اتصال…"
                    vidSrcScope.launch {
                        val result = com.cinema.data.api.VidSrcScraperClient.health(context)
                        vidSrcStatus = result.fold({ "متصل: $it" }, { "اتصال ناموفق: ${it.message ?: "خطای نامشخص"}" })
                        vidSrcTesting = false
                    }
                } else Toast.makeText(context, "ابتدا آدرس معتبر وارد کن", Toast.LENGTH_SHORT).show()
            }, enabled = !vidSrcTesting, modifier = Modifier.weight(1f)) { Text(if (vidSrcTesting) "در حال بررسی…" else "تست اتصال") }
            OutlinedButton(onClick = {
                vidSrcScraperUrl = ""; AppPrefs.setVidSrcScraperBaseUrl(context, ""); vidSrcStatus = ""
                Toast.makeText(context, "آدرس VidSrc Scraper پاک شد", Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.weight(1f)) { Text("پاک‌کردن") }
        }
    }

    GlassSettingsGroup("کنترل حرکتی") {
        GlassSettingsRow(
            icon = Icons.Rounded.TouchApp, title = "دو ضربه برای جلو و عقب", subtitle = "دو ضربه روی طرف چپ یا راست تصویر",
            trailing = { GlassSwitch(gesture, { gesture = it; AppPrefs.setGestureSeek(context, it, source) }) },
            onClick = { gesture = !gesture; AppPrefs.setGestureSeek(context, gesture, source) }
        )
        GlassSettingsDivider()
        GlassSettingsRow(icon = Icons.Rounded.Tune, title = "مقدار جهش", subtitle = "ثانیه‌ها در هر جلو یا عقب رفتن", value = "$seekSec ثانیه")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(5, 10, 15, 30).forEach { sec ->
                GlassChip("$sec ثانیه", seekSec == sec, { seekSec = sec; AppPrefs.setSeekSeconds(context, sec, source) })
            }
        }
    }

    if (showSubtitle) {
        GlassBottomSheet(onDismiss = { showSubtitle = false }, title = "زبان زیرنویس") {
            AppPrefs.subtitleLanguages.forEach { lang ->
                GlassOptionRow(lang.label.ifBlank { "خاموش" }, subtitleLang == lang.code, {
                    subtitleLang = lang.code
                    AppPrefs.setSubtitleLang(context, lang.code, source)
                    showSubtitle = false
                })
            }
        }
    }

    if (showSpeed) {
        GlassBottomSheet(onDismiss = { showSpeed = false }, title = "سرعت پیش‌فرض پخش") {
            AppPrefs.playbackSpeeds.forEach { s ->
                GlassOptionRow(s.label, speed == s.value, {
                    speed = s.value
                    AppPrefs.setPlaybackSpeed(context, s.value, source)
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

    GlassSettingsGroup("تم برنامه") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("ظاهر کل برنامه را انتخاب کنید", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
            AppTheme.all.forEach { p ->
                ThemeOption(p, selected = AppTheme.selectedId == p.id, onClick = { AppTheme.select(context, p.id) })
            }
        }
    }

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
    var confirmDownloads by remember { mutableStateOf(false) }
    var confirmSubtitleCleanup by remember { mutableStateOf(false) }
    var downloads by remember { mutableStateOf<List<com.cinema.data.DownloadedFile>?>(null) }
    var subtitleStats by remember { mutableStateOf<com.cinema.data.api.SubtitleRepository.StorageStats?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    suspend fun refreshSubtitleStats() {
        subtitleStats = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.cinema.data.api.SubtitleRepository().storageStats(context)
        }
    }
    LaunchedEffect(Unit) {
        downloads = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { DownloadsStorage.list(context) }
        refreshSubtitleStats()
    }
    val dl = downloads

    GlassSettingsGroup("حافظه") {
        GlassSettingsRow(
            icon = Icons.Rounded.Subtitles, title = "فضای زیرنویس‌ها",
            subtitle = subtitleStats?.let { "${it.fileCount} فایل · ${DownloadsStorage.formatSize(it.totalBytes)}" }
                ?: "در حال بررسی فضای مصرفی…",
            value = subtitleStats?.let { if (it.orphanCount > 0) "${it.orphanCount} بلااستفاده" else "مرتب" }.orEmpty()
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Delete, title = "پاک‌سازی فایل‌های بلااستفاده زیرنویس",
            subtitle = subtitleStats?.let {
                if (it.orphanCount == 0) "فایل اضافه‌ای پیدا نشد"
                else "${it.orphanCount} فایل · ${DownloadsStorage.formatSize(it.orphanBytes)} قابل پاک‌سازی"
            } ?: "فقط فایل‌هایی حذف می‌شوند که در کتابخانه ثبت نشده‌اند",
            onClick = { if ((subtitleStats?.orphanCount ?: 0) > 0) confirmSubtitleCleanup = true }
        )
        GlassSettingsDivider()
        GlassSettingsRow(
            icon = Icons.Rounded.Delete, title = "پاک کردن فیلم‌های دانلودشده",
            subtitle = if (dl == null) "در حال بررسی…"
                else if (dl.isEmpty()) "فیلم دانلودشده‌ای وجود ندارد"
                else "${dl.size} فایل · ${DownloadsStorage.formatSize(dl.sumOf { it.sizeBytes })}",
            onClick = { if (!dl.isNullOrEmpty()) confirmDownloads = true }
        )
        GlassSettingsDivider()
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


    if (confirmSubtitleCleanup) {
        GlassDialog(
            onDismiss = { confirmSubtitleCleanup = false },
            title = "پاک‌سازی زیرنویس‌های بلااستفاده",
            dismissLabel = "انصراف",
            confirmLabel = "پاک‌سازی امن",
            onConfirm = {
                confirmSubtitleCleanup = false
                scope.launch {
                    val removed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        com.cinema.data.api.SubtitleRepository().cleanupOrphanedFiles(context)
                    }
                    refreshSubtitleStats()
                    Toast.makeText(context, "$removed فایل اضافی پاک شد", Toast.LENGTH_SHORT).show()
                }
            }
        ) {
            Text(
                "فقط فایل‌های داخل پوشه‌ی زیرنویس Cinema که در هیچ کتابخانه‌ای ثبت نشده‌اند حذف می‌شوند. زیرنویس‌های ذخیره‌شده و قابل استفاده دست‌نخورده می‌مانند.",
                color = CinemaMuted, style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    if (confirmDownloads) {
        GlassDialog(
            onDismiss = { confirmDownloads = false },
            title = "پاک کردن فیلم‌های دانلودشده",
            dismissLabel = "انصراف",
            confirmLabel = "پاک کن",
            onConfirm = {
                val n = DownloadsStorage.deleteAll(context)
                confirmDownloads = false
                Toast.makeText(context, "$n فایل پاک شد", Toast.LENGTH_SHORT).show()
            }
        ) {
            Text(
                "همه‌ی فیلم‌هایی که با این برنامه دانلود کرده‌اید از گوشی حذف می‌شوند و برگشت‌پذیر نیست.",
                color = CinemaMuted, style = MaterialTheme.typography.bodyMedium
            )
        }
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
    GlassSettingsGroup("اطلاعات برنامه") {
        GlassSettingsRow(icon = Icons.Rounded.Info, title = "Cinema", subtitle = "نسخه برنامه", value = BuildConfig.VERSION_NAME)
    }
}


/** One selectable theme: its name, a short description and its main colours as dots. */
@Composable
private fun ThemeOption(p: Palette, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(CinemaShapes.medium, GlassLevel.Subtle, selected)
            .pressable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(p.background, p.primary, p.secondary).forEach { c ->
                Box(
                    Modifier
                        .size(26.dp)
                        .background(c, CircleShape)
                        .border(1.dp, Color(0x55808080), CircleShape)
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(p.name, color = CinemaText, style = MaterialTheme.typography.titleSmall)
            Text(p.description, color = CinemaHint, style = MaterialTheme.typography.bodySmall)
        }
        if (selected) Icon(Icons.Rounded.Check, null, tint = CinemaPrimaryLight)
    }
}
