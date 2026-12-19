package com.cinema.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.view.View
import java.io.File
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceResponse
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import com.cinema.ui.components.GlassOptionRow
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.util.Locale
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.media3.common.Tracks
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Format
import androidx.media3.common.C
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassErrorPanel
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassLoading
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.glassSurface
import com.cinema.ui.components.pressable
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaShapes
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.TextStyle
import com.cinema.ui.components.HamburgerToggle
import com.cinema.ui.components.CircularSeek
import com.cinema.ui.components.parseTimeInput
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.cinema.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cinema.data.AppPrefs
import com.cinema.data.api.Server2
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

// ── State ─────────────────────────────────────────────────────────────────────

private sealed interface PlayerState {
    data object Extracting : PlayerState
    data object Buffering  : PlayerState
    data object Playing    : PlayerState
    data object Paused     : PlayerState
    data class  Error(val msg: String) : PlayerState
}

private enum class HintSide { Left, Center, Right }

private data class GestureHint(
    val text: String,
    val icon: ImageVector? = null,
    val side: HintSide = HintSide.Center,
    /** 0..1: shows a small bar (brightness / volume). */
    val progress: Float? = null
)

// ── Helpers ───────────────────────────────────────────────────────────────────

private val TOKEN_PLAYLIST = Regex("/pl/[^/?]+\\?")

private val NOT_A_STREAM = Regex("manifest\\.vfm|\\.vfs|thumbs|/init-[^/]*\\.mp4|/seg(ment)?-\\d+|chunk-|\\.m4s|\\.vtt|\\.srt")

private val SUB_QUERY_REGEX = Regex("[?&](format|type|ext)=(vtt|srt)|/(subtitles?|captions?|subs)/[^?]*\\.(vtt|srt)", RegexOption.IGNORE_CASE)

internal fun isSubtitleUrl(url: String): Boolean {
    val l = url.lowercase()
    if (l.contains("thumbs") || l.contains("preview") || l.contains("sprite")) return false
    return SUB_URL_REGEX.containsMatchIn(l) || SUB_QUERY_REGEX.containsMatchIn(l)
}

internal fun isStreamUrl(url: String): Boolean {
    val l = url.lowercase()
    if (NOT_A_STREAM.containsMatchIn(l)) return false
    return TOKEN_PLAYLIST.containsMatchIn(l) || l.contains(".m3u8") || l.contains(".mpd") || l.contains(".mp4") ||
        l.contains(".mkv")  || l.contains(".ts?")  ||
        l.contains("manifest") || l.contains("playlist.m3u") ||
        (l.contains("video") && (l.contains("mp4") || l.contains("stream")))
}

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

private fun formatTime(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s)
    else "%02d:%02d".format(m, s)
}

// ── JS Bridge ─────────────────────────────────────────────────────────────────

internal val SUB_URL_REGEX = Regex("\\.(vtt|srt|ass|ssa)(\\?|#|$)", RegexOption.IGNORE_CASE)

private fun langKey(code: String?): String {
    val c = code.orEmpty().lowercase()
    return if (c.startsWith("per") || c.startsWith("fas")) "fa" else c.take(2)
}

/** Human-readable, stable labels for common ISO-639 subtitle language codes. */
private fun subtitleLanguageLabel(code: String): String {
    return when (code.trim().lowercase()) {
        "fa", "fas", "per" -> "فارسی"
        "en", "eng" -> "English"
        "ar", "ara" -> "العربية"
        "tr", "tur" -> "Türkçe"
        "es", "spa" -> "Español"
        "fr", "fra", "fre" -> "Français"
        "de", "deu", "ger" -> "Deutsch"
        "ru", "rus" -> "Русский"
        "ja", "jpn" -> "日本語"
        "ko", "kor" -> "한국어"
        "zh", "zho", "chi" -> "中文"
        "", "und" -> "زبان نامشخص"
        else -> Locale(code.trim()).getDisplayLanguage(Locale.getDefault()).takeIf { it.isNotBlank() }
            ?: code.uppercase()
    }
}

/** Best-effort language guess from a subtitle file name ("Persian.vtt", "movie.en.srt"…). */
private fun guessSubLang(name: String): String? {
    val n = name.lowercase()
    fun has(vararg tokens: String) = tokens.any { Regex("(^|[^a-z])" + it + "([^a-z]|$)").containsMatchIn(n) }
    return when {
        has("persian", "farsi", "fa", "per", "fas") -> "fa"
        has("english", "en", "eng") -> "en"
        has("arabic", "ar", "ara") -> "ar"
        has("spanish", "es", "spa") -> "es"
        has("french", "fr", "fre", "fra") -> "fr"
        has("german", "de", "ger", "deu") -> "de"
        has("turkish", "tr", "tur") -> "tr"
        has("russian", "ru", "rus") -> "ru"
        has("japanese", "ja", "jpn") -> "ja"
        has("korean", "ko", "kor") -> "ko"
        has("chinese", "zh", "chi", "zho") -> "zh"
        else -> null
    }
}

internal class JsBridge(private val onUrl: (String) -> Unit) {
    @JavascriptInterface
    fun postUrl(url: String) { onUrl(url) }
}

internal val INTERCEPT_JS = """
(function() {
    var sent = {};
    function send(url) {
        if (!url || typeof url !== 'string') return;
        if (sent[url]) return;
        sent[url] = true;
        try { window.Cinema.postUrl(url); } catch(e) {}
    }
    var origOpen = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function(m, url) {
        send(url);
        return origOpen.apply(this, arguments);
    };
    var origFetch = window.fetch;
    window.fetch = function(input) {
        send(typeof input === 'string' ? input : (input && input.url) ? input.url : '');
        return origFetch.apply(this, arguments);
    };
    function checkVideo() {
        document.querySelectorAll('video,source').forEach(function(v) {
            send(v.src || v.currentSrc || v.getAttribute('src') || '');
        });
    }
    setInterval(checkVideo, 500);
    var obs = new MutationObserver(function(muts) {
        muts.forEach(function(m) {
            m.addedNodes.forEach(function(n) {
                if (n.nodeName === 'VIDEO' || n.nodeName === 'SOURCE')
                    send(n.src || n.currentSrc || n.getAttribute('src') || '');
            });
        });
    });
    obs.observe(document.documentElement, { childList: true, subtree: true });
})();
""".trimIndent()

// ── PlayerScreen ──────────────────────────────────────────────────────────────

/** The player is always laid out LTR: the time bar and left/right double-tap zones must not mirror. */
@Composable
fun PlayerScreen(
    url   : String,
    title : String,
    tmdbId: String = "",
    isTv: Boolean = false,
    season: Int? = null,
    episode: Int? = null,
    allowExternalUrl: Boolean = false,
    onBack: () -> Unit
) {
    // The video player is always dark, whatever theme is selected.
    DisposableEffect(Unit) {
        com.cinema.ui.theme.AppTheme.forceDark = true
        onDispose { com.cinema.ui.theme.AppTheme.forceDark = false }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        PlayerContent(url, title, tmdbId, isTv, season, episode, allowExternalUrl, onBack)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(UnstableApi::class)
@Composable
private fun PlayerContent(
    url   : String,
    title : String,
    tmdbId: String,
    isTv: Boolean,
    season: Int?,
    episode: Int?,
    allowExternalUrl: Boolean,
    onBack: () -> Unit
) {
    val context   = LocalContext.current
    // Internal playback uses a separate resume namespace; Global retains its existing records.
    val progressSource = if (allowExternalUrl) "internal" else "global"
    val activity  = remember(context) { context.findActivity() }
    val safeUrl   = remember(url, allowExternalUrl) {
        url.takeIf { candidate ->
            if (!allowExternalUrl) (com.cinema.data.api.PlaybackRequestHeaders.isRegistered(candidate) || Server2.isAllowedUrl(candidate, context))
            else runCatching {
                val parsed = Uri.parse(candidate)
                parsed.scheme in setOf("https", "http") && !parsed.host.isNullOrBlank()
            }.getOrDefault(false)
        }
    }
    val direct    = remember(url, context) {
        url.startsWith("content://") ||
            url.startsWith("file://") || url.startsWith("http://127.0.0.1") ||
            Server2.isConfiguredBackendUrl(url, context) ||
            Server2.isDirectCineSuStream(url) || com.cinema.data.api.PlaybackRequestHeaders.isRegistered(url)
    }
    val interactive = remember(url) { Server2.isInteractive(url) }
    val scope     = rememberCoroutineScope()

    // Settings
    val gestureSeek   = remember { AppPrefs.gestureSeek(context, progressSource) }
    val seekSec       = remember { AppPrefs.seekSeconds(context, progressSource) }
    val showRemaining = remember { AppPrefs.showRemaining(context, progressSource) }
    val defaultSpeed  = remember { AppPrefs.playbackSpeed(context, progressSource) }

    // Player state
    var state       by remember { mutableStateOf<PlayerState>(PlayerState.Extracting) }
    var streamUrl   by remember { mutableStateOf<String?>(null) }
    var extractTry  by remember { mutableIntStateOf(0) }
    var bufferPct   by remember { mutableFloatStateOf(0f) }

    // Playback tracking
    var position    by remember { mutableLongStateOf(0L) }
    var resumeChecked by remember { mutableStateOf(false) }
    var sleepMinutes  by remember { mutableIntStateOf(0) }   // 0 = off
    // Live translation of the English subtitles (when the wanted language has no file)
    var duration    by remember { mutableLongStateOf(0L) }
    var isSeeking   by remember { mutableStateOf(false) }
    var seekPosition by remember { mutableFloatStateOf(0f) }

    // Controls visibility
    var controlsVisible by remember { mutableStateOf(true) }
    var isFullscreen    by remember { mutableStateOf(AppPrefs.autoFullscreen(context, progressSource)) }
    var isLocked        by remember { mutableStateOf(false) }
    var showSpeedMenu   by remember { mutableStateOf(false) }
    var showTracksMenu  by remember { mutableStateOf(false) }
    var selectedSubtitleReportLabel by remember { mutableStateOf("") }
    var showSubtitleReportDialog by remember { mutableStateOf(false) }
    var tsdbSubtitleResults by remember { mutableStateOf<List<com.cinema.data.api.SubtitleFile>>(emptyList()) }
    var tsdbSubtitleLoading by remember { mutableStateOf(false) }
    var tsdbSubtitleError by remember { mutableStateOf("") }
    var pendingSubtitleDelete by remember { mutableStateOf<com.cinema.data.api.SubtitleFile?>(null) }
    var savedSubtitleFilter by remember { mutableStateOf("all") }
    LaunchedEffect(tmdbId, isTv, season, episode) {
        val numericId = tmdbId.toIntOrNull() ?: 0
        if (numericId > 0) {
            val videoId = com.cinema.data.api.VideoId.Tmdb(numericId, if (isTv) "tv" else "movie", season, episode)
            tsdbSubtitleResults = com.cinema.data.api.SubtitleRepository().saved(context, videoId)
        }
    }
    var menuOpen        by remember { mutableStateOf(false) }   // the hamburger menu with the secondary actions
    var tracksTab       by remember { mutableIntStateOf(2) }    // 0 quality, 1 audio, 2 subtitles
    var preferredSubtitleLanguage by remember { mutableStateOf(AppPrefs.subtitleLang(context, progressSource)) }
    // Offset applies to the app-rendered live-translation track; positive values delay it.
    var externalSubtitleDelayMs by remember { mutableIntStateOf(AppPrefs.subtitleDelayMs(context, progressSource)) }
    var repeatOn        by remember { mutableStateOf(false) }
    var showGoTo        by remember { mutableStateOf(false) }
    var resizeIdx       by remember { mutableIntStateOf(0) }   // 0 fit, 1 fill, 2 zoom
    var tracksTick      by remember { mutableIntStateOf(0) }
    var currentSpeed    by remember { mutableFloatStateOf(defaultSpeed) }

    // Gesture feedback
    var gestureHint by remember { mutableStateOf<GestureHint?>(null) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = AppPrefs.autoPlay(context, progressSource)
            setPlaybackParameters(PlaybackParameters(defaultSpeed))
            AppPrefs.subtitleLang(context, progressSource).takeIf { it.isNotBlank() }?.let { lang ->
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setPreferredTextLanguage(lang)
                    .setSelectUndeterminedTextLanguage(true)
                    .build()
            }
            // Diagnostics: a subtitle file that fails to download/parse is otherwise silent.
            addAnalyticsListener(object : androidx.media3.exoplayer.analytics.AnalyticsListener {
                override fun onLoadError(
                    eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                    loadEventInfo: androidx.media3.exoplayer.source.LoadEventInfo,
                    mediaLoadData: androidx.media3.exoplayer.source.MediaLoadData,
                    error: java.io.IOException,
                    wasCanceled: Boolean
                ) {
                    if (mediaLoadData.trackType == C.TRACK_TYPE_TEXT)
                        android.util.Log.w("CinemaSubs", "subtitle load failed: ${loadEventInfo.uri.host} ${error}")
                }
            })
        }
    }

    val webView = remember { mutableStateOf<WebView?>(null) }
    var webMode by remember { mutableStateOf(interactive) }   // compatibility mode: show the embed page itself
    var autoFallbackDone by remember { mutableStateOf(false) }
    // Rebuilds the media source (same item, same headers). Needed to apply a new video quality right away.
    val sourceBuilder = remember { arrayOfNulls<() -> androidx.media3.exoplayer.source.MediaSource>(1) }
    var activeMediaItem by remember { mutableStateOf<ExoMediaItem?>(null) }
    val subs = remember { java.util.Collections.synchronizedList(mutableListOf<String>()) }

    // Auto-hide controls: one timer (a new interaction restarts it), never hides while seeking or in a menu.
    val hideJob = remember { arrayOfNulls<Job>(1) }
    fun resetHideTimer() {
        hideJob[0]?.cancel()
        hideJob[0] = scope.launch {
            delay(5000)
            while (isSeeking || showSpeedMenu || showTracksMenu || showGoTo) delay(500)
            controlsVisible = false
            menuOpen = false
        }
    }

    fun showControls() {
        controlsVisible = true
        if (state is PlayerState.Playing) resetHideTimer()
    }

    // Sleep timer: pause playback after the chosen number of minutes
    LaunchedEffect(sleepMinutes) {
        if (sleepMinutes > 0) {
            delay(sleepMinutes * 60_000L)
            exoPlayer.pause()
            sleepMinutes = 0
            gestureHint = GestureHint("تایمر خواب: پخش متوقف شد", Icons.Rounded.Bedtime)
        }
    }

    // Gesture feedback auto-hide
    LaunchedEffect(gestureHint) {
        if (gestureHint != null) {
            delay(1200)
            gestureHint = null
        }
    }

    // Position update loop
    LaunchedEffect(state) {
        var lastSave = 0L
        while (true) {
            delay(500)
            if (state is PlayerState.Playing || state is PlayerState.Buffering) {
                position = exoPlayer.currentPosition
                duration = exoPlayer.duration.coerceAtLeast(0)
                bufferPct = exoPlayer.bufferedPercentage / 100f
                val now = System.currentTimeMillis()
                if (now - lastSave > 10_000 && duration > 0) {
                    lastSave = now
                    com.cinema.data.WatchProgress.save(context, url, position, duration, progressSource)
                }
            }
        }
    }

    // ── Start ExoPlayer ───────────────────────────────────────────────────
    @OptIn(UnstableApi::class)
    /** Apply a new video quality immediately: a track override only changes what is loaded next. */
    fun reloadForQuality() {
        val b = sourceBuilder[0] ?: return
        val pos = exoPlayer.currentPosition
        val play = exoPlayer.playWhenReady
        exoPlayer.setMediaSource(b(), pos)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = play
    }

    fun startPlayback(sUrl: String) {
        if (streamUrl != null) return
        streamUrl = sUrl
        state     = PlayerState.Buffering

        scope.launch {
            // Subtitle files are usually requested a moment after the video link appears.
            if (!direct && subs.isEmpty()) delay(1500)

            // The tokenised streams of server 2 expect the embed page as referer.
            val requestHeaders = com.cinema.data.api.PlaybackRequestHeaders.headersFor(url)
            val referer = requestHeaders?.get("Referer") ?: Server2.refererFor(url)
            val dataSourceFactory = OkHttpDataSource.Factory(
                OkHttpClient.Builder().addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("Referer", referer)
                            .header("Origin", requestHeaders?.get("Origin") ?: referer.trimEnd('/'))
                            .header("User-Agent", requestHeaders?.get("User-Agent") ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
                            .build()
                    )
                }.build()
            )

            // Subtitle discovery for the dedicated subtitle section is torrent-only.
            // Keep subtitle URLs supplied by the currently selected playback server below.
            val prefLang = langKey(AppPrefs.subtitleLang(context, progressSource))
            // External files are normalized and cached locally. This avoids remote subtitle
            // hosts breaking mid-playback and fixes legacy Persian/Arabic text encodings.
            val directExternalConfigs = kotlinx.coroutines.coroutineScope {
                subs.toList().distinct().take(8).mapIndexed { i, u ->
                    async {
                        kotlinx.coroutines.withTimeoutOrNull(7_000) {
                            val clean = u.substringBefore('?').substringBefore('#')
                            val ext = clean.substringAfterLast('.', "srt").lowercase()
                            val name = clean.substringAfterLast('/').substringBeforeLast('.').ifBlank { "Subtitle ${i + 1}" }
                            val lang = guessSubLang(name)
                            val cached = com.cinema.data.api.SubtitleFileCache.download(context, u, name, lang, ext)
                            val uri = cached?.localUri ?: u
                            val mime = if (cached != null) MimeTypes.TEXT_VTT else when (ext) {
                                "srt" -> MimeTypes.APPLICATION_SUBRIP
                                "ass", "ssa" -> MimeTypes.TEXT_SSA
                                else -> MimeTypes.TEXT_VTT
                            }
                            ExoMediaItem.SubtitleConfiguration.Builder(Uri.parse(uri))
                                .setMimeType(mime).setLanguage(lang).setLabel(name)
                                .setSelectionFlags(if (lang != null && lang == prefLang) C.SELECTION_FLAG_DEFAULT else 0)
                                .build()
                        }
                    }
                }.awaitAll().filterNotNull()
            }

            val mediaItem = ExoMediaItem.Builder()
                .setUri(Uri.parse(sUrl))
                .apply { if (sUrl.contains(".m3u8") || TOKEN_PLAYLIST.containsMatchIn(sUrl)) setMimeType(MimeTypes.APPLICATION_M3U8) }
                .setSubtitleConfigurations(directExternalConfigs.distinctBy { it.uri.toString() }.take(16))
                .build()
            activeMediaItem = mediaItem

            try {
                val build = {
                    DefaultMediaSourceFactory(DefaultDataSource.Factory(context, dataSourceFactory))
                        .createMediaSource(activeMediaItem ?: mediaItem)
                }
                sourceBuilder[0] = build
                exoPlayer.setMediaSource(build())
                exoPlayer.prepare()
                webView.value?.let { w -> w.stopLoading(); w.loadUrl("about:blank"); w.onPause() }
                showControls()
            } catch (e: Exception) {
                android.util.Log.w("CinemaPlayer", "Could not start playback", e)
                state = PlayerState.Error("پخش این ویدیو انجام نشد.\nدوباره تلاش کنید.")
            }
        }
    }

    fun retryExtract() {
        val wasPlaying = streamUrl != null
        streamUrl  = null
        state      = PlayerState.Extracting
        extractTry++
        val wv = webView.value
        if (wasPlaying) {
            // The old WebView was detached when playback started: drop it, a fresh one is created.
            wv?.let { it.stopLoading(); it.loadUrl("about:blank"); it.destroy() }
            webView.value = null
        } else {
            wv?.loadUrl(safeUrl ?: return)
        }
    }

    // ── ExoPlayer listener ────────────────────────────────────────────────
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(s: Int) {
                when (s) {
                    Player.STATE_BUFFERING -> state = PlayerState.Buffering
                    Player.STATE_READY     -> {
                        state    = if (exoPlayer.isPlaying) PlayerState.Playing
                                   else PlayerState.Paused
                        duration = exoPlayer.duration.coerceAtLeast(0)
                        // Continue where the user stopped last time (only once per opening).
                        if (!resumeChecked) {
                            resumeChecked = true
                            com.cinema.data.WatchProgress.resumePosition(context, url, progressSource)?.let { p ->
                                exoPlayer.seekTo(p)
                                gestureHint = GestureHint("ادامه از ${formatTime(p)}", Icons.Rounded.PlayArrow)
                            }
                        }
                    }
                    else -> Unit
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                state = if (isPlaying) PlayerState.Playing else PlayerState.Paused
                if (isPlaying) resetHideTimer()
            }
            override fun onPlayerError(e: PlaybackException) {
                android.util.Log.w("CinemaPlayer", "Playback error: ${e.errorCodeName}", e)
                state = PlayerState.Error("پخش این ویدیو انجام نشد.\nدوباره تلاش کنید.")
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            com.cinema.data.WatchProgress.save(
                context, url, exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0), progressSource
            )
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            webView.value?.let { wv ->
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.destroy()
            }
            webView.value = null
        }
    }

    // ── Brightness / volume (left / right vertical swipe, like MX Player) ──
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    fun currentBrightness(): Float {
        val v = activity?.window?.attributes?.screenBrightness ?: -1f
        return if (v >= 0f) v else runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.5f)
    }
    fun applyBrightness(v: Float) {
        activity?.let { a ->
            val lp = a.window.attributes
            lp.screenBrightness = v.coerceIn(0.02f, 1f)
            a.window.attributes = lp
        }
    }
    fun currentVolume(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
    }
    fun applyVolume(f: Float) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (f * max).roundToInt().coerceIn(0, max), 0)
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.let { a ->
                val lp = a.window.attributes
                lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                a.window.attributes = lp
            }
        }
    }
    // Audio / subtitle track changes
    DisposableEffect(exoPlayer) {
        var autoPicked = false
        val l = object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                tracksTick++
                val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                if (!autoPicked && textGroups.isNotEmpty()) {
                    autoPicked = true
                    val pref = langKey(AppPrefs.subtitleLang(context, progressSource))
                    if (pref.isBlank()) {
                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                    } else if (textGroups.none { it.isSelected }) {
                        // preferred language first, English as a fallback, otherwise the user picks from the menu
                        for (want in listOf(pref, "en")) {
                            var done = false
                            for (g in textGroups) {
                                val idx = (0 until g.length).firstOrNull { langKey(g.getTrackFormat(it).language) == want }
                                if (idx != null) {
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, idx))
                                        .build()
                                    done = true
                                    break
                                }
                            }
                            if (done) break
                        }
                        // Neither the preferred language nor English found: show the first subtitle track
                        // instead of leaving the user with nothing.
                        if (exoPlayer.trackSelectionParameters.overrides.keys.none { it.type == C.TRACK_TYPE_TEXT }) {
                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(TrackSelectionOverride(textGroups.first().mediaTrackGroup, 0))
                                .build()
                        }
                    }
                }
            }
        }
        exoPlayer.addListener(l)
        onDispose { exoPlayer.removeListener(l) }
    }

    // ── Fullscreen ────────────────────────────────────────────────────────
    DisposableEffect(isFullscreen) {
        val act = activity ?: return@DisposableEffect onDispose {}
        if (isFullscreen) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(act.window, act.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(act.window, act.window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler(enabled = isFullscreen) { isFullscreen = false }
    BackHandler(enabled = !isFullscreen && showSpeedMenu) { showSpeedMenu = false }

    // ── Extraction timeout ────────────────────────────────────────────────
    LaunchedEffect(extractTry) {
        if (direct) { startPlayback(url); return@LaunchedEffect }
        if (interactive) return@LaunchedEffect
        if (safeUrl == null) { state = PlayerState.Error("آدرس پخش معتبر نیست."); return@LaunchedEffect }
        delay(25_000)
        if (state == PlayerState.Extracting)
            state = PlayerState.Error("لینک پخش پیدا نشد.\nممکن است این محتوا فعلاً در دسترس نباشد.")
    }

    // A torrent stream lives only as long as its player.
    DisposableEffect(Unit) {
        onDispose { if (url.startsWith("http://127.0.0.1")) com.cinema.data.TorrentStreamer.stop() }
    }

    // Never stay on an endless spinner: after 25s without a duration, treat it as a failure.
    LaunchedEffect(streamUrl, state is PlayerState.Buffering) {
        if (streamUrl != null && state is PlayerState.Buffering) {
            delay(25_000)
            if (state is PlayerState.Buffering && exoPlayer.duration <= 0L) {
                exoPlayer.stop()
                state = PlayerState.Error("ویدیو بارگذاری نشد.")
            }
        }
    }
    // On the first failure open the embed page itself (it works like the browser).
    LaunchedEffect(state) {
        if (state is PlayerState.Error && safeUrl != null && !webMode && !autoFallbackDone) {
            autoFallbackDone = true
            delay(600)
            exoPlayer.pause()
            webMode = true
        }
    }

    // ── Root ──────────────────────────────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {

        // ── Hidden WebView ────────────────────────────────────────────────
        if (safeUrl != null && streamUrl == null && !webMode) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).also { wv ->
                        wv.visibility = View.GONE
                        wv.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                        wv.settings.apply {
                            javaScriptEnabled                = true
                            domStorageEnabled                = true
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            userAgentString  = WebSettings.getDefaultUserAgent(ctx)
                                .replace("; wv", "").replace(" Version/4.0", "")
                            cacheMode = WebSettings.LOAD_DEFAULT
                        }
                        wv.addJavascriptInterface(JsBridge { foundUrl ->
                            if (isSubtitleUrl(foundUrl) && !subs.contains(foundUrl)) subs.add(foundUrl)
                            if (isStreamUrl(foundUrl)) wv.post { startPlayback(foundUrl) }
                        }, "Cinema")
                        wv.webChromeClient = object : WebChromeClient() {}
                        wv.webViewClient   = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, u: String?) {
                                view?.evaluateJavascript(INTERCEPT_JS, null)
                            }
                            override fun shouldOverrideUrlLoading(
                                view: WebView?, request: WebResourceRequest?
                            ): Boolean {
                                val u = request?.url?.toString() ?: return false
                                if (isStreamUrl(u)) { wv.post { startPlayback(u) }; return true }
                                return false
                            }

                            // Every network request of the page (also from web workers and iframes).
                            override fun shouldInterceptRequest(
                                view: WebView?, request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val u = request?.url?.toString() ?: return null
                                if (isSubtitleUrl(u) && !subs.contains(u)) subs.add(u)
                                if (isStreamUrl(u)) view?.post { startPlayback(u) }
                                return null
                            }
                        }
                        webView.value = wv
                        wv.loadUrl(safeUrl)
                    }
                },
                modifier = Modifier.size(1.dp)
            )
        }

        // ── ExoPlayer view ────────────────────────────────────────────────
        if (streamUrl != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked) {
                        if (isLocked) {
                            detectTapGestures { showControls() }
                            return@pointerInput
                        }
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                if (!gestureSeek) return@detectTapGestures
                                val mid = size.width / 2f
                                if (offset.x < mid) {
                                    exoPlayer.seekTo(
                                        (exoPlayer.currentPosition - seekSec * 1000L)
                                            .coerceAtLeast(0)
                                    )
                                    gestureHint = GestureHint(
                                        "−${seekSec}s", Icons.Rounded.FastRewind, HintSide.Left)
                                } else {
                                    exoPlayer.seekTo(
                                        (exoPlayer.currentPosition + seekSec * 1000L)
                                            .coerceAtMost(exoPlayer.duration.coerceAtLeast(0))
                                    )
                                    gestureHint = GestureHint(
                                        "+${seekSec}s", Icons.Rounded.FastForward, HintSide.Right)
                                }
                                showControls()
                            },
                            onTap = { showControls() }
                        )
                    }
                    // Swipe: horizontal = seek, vertical left = brightness, vertical right = volume.
                    .pointerInput(isLocked) {
                        if (isLocked) return@pointerInput
                        var axis = 0            // 0 undecided, 1 horizontal, 2 vertical
                        var total = Offset.Zero
                        var onLeft = true
                        var startPos = 0L
                        var target = 0L
                        var level = 0f
                        detectDragGestures(
                            onDragStart = { o ->
                                axis = 0
                                total = Offset.Zero
                                onLeft = o.x < size.width / 2f
                                startPos = exoPlayer.currentPosition
                                target = startPos
                            },
                            onDragEnd = {
                                if (axis == 1) exoPlayer.seekTo(target)
                                axis = 0
                            },
                            onDragCancel = { axis = 0 },
                            onDrag = { _, amount ->
                                total += amount
                                if (axis == 0 && (abs(total.x) > 28f || abs(total.y) > 28f)) {
                                    axis = if (abs(total.x) > abs(total.y)) 1 else 2
                                    if (axis == 2) level = if (onLeft) currentBrightness() else currentVolume()
                                }
                                when (axis) {
                                    1 -> {
                                        val dur = exoPlayer.duration.coerceAtLeast(0L)
                                        val deltaMs = (total.x / size.width * 90_000f).toLong()
                                        target = (startPos + deltaMs).coerceIn(0L, dur)
                                        val sec = deltaMs / 1000
                                        gestureHint = GestureHint(
                                            text = formatTime(target) + "   (" + (if (sec >= 0) "+" else "−") + abs(sec) + "s)",
                                            icon = if (sec >= 0) Icons.Rounded.FastForward else Icons.Rounded.FastRewind
                                        )
                                    }
                                    2 -> {
                                        level = (level - amount.y / size.height * 1.3f).coerceIn(0f, 1f)
                                        if (onLeft) {
                                            applyBrightness(level)
                                            gestureHint = GestureHint(
                                                "${(level * 100).roundToInt()}٪", Icons.Rounded.BrightnessMedium,
                                                HintSide.Left, level
                                            )
                                        } else {
                                            applyVolume(level)
                                            gestureHint = GestureHint(
                                                "${(level * 100).roundToInt()}٪",
                                                if (level <= 0.001f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                                HintSide.Right, level
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player        = exoPlayer
                            useController = false   // ما کنترل سفارشی داریم
                            resizeMode    = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            subtitleView?.apply {
                                setApplyEmbeddedStyles(false)
                                setStyle(androidx.media3.ui.CaptionStyleCompat(
                                    android.graphics.Color.WHITE, 0x99000000.toInt(), android.graphics.Color.TRANSPARENT,
                                    androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE, android.graphics.Color.BLACK, null))
                                setFractionalTextSize(0.0533f)
                                setBottomPaddingFraction(0.12f)
                            }
                        }
                    },
                    update = { pv ->
                        pv.resizeMode = when (resizeIdx) {
                            1    -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            2    -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // ── Extracting (before a stream URL is found) ─────────────────────
        if (streamUrl == null && state !is PlayerState.Error) {
            CinemaBackdrop(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .displayCutoutPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "بازگشت", onBack)
                        Text(
                            title, color = CinemaText,
                            style    = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        GlassIconButton(Icons.Rounded.Refresh, "تلاش مجدد", { retryExtract() })
                        if (safeUrl != null) {
                            GlassIconButton(Icons.AutoMirrored.Rounded.OpenInNew, "باز کردن در مرورگر", {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                                }
                            })
                        }
                    }
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassPanel(
                            modifier = Modifier.padding(32.dp).widthIn(max = 360.dp),
                            level = GlassLevel.Elevated,
                            shape = CinemaShapes.xlarge
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                GlassLoading(label = "در حال یافتن لینک پخش…")
                                Text(
                                    "چند ثانیه صبر کنید؛ پخش به‌زودی شروع می‌شود.",
                                    color = CinemaMuted,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── Buffering ─────────────────────────────────────────────────────
        if (state is PlayerState.Buffering && streamUrl != null && !controlsVisible) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlassLoading(label = "در حال بارگذاری…")
            }
        }

        // ── Gesture feedback ──────────────────────────────────────────────
        gestureHint?.let { hint ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 56.dp)
                    .padding(top = if (hint.side == HintSide.Center) 72.dp else 0.dp),
                contentAlignment = when (hint.side) {
                    HintSide.Left   -> Alignment.CenterStart
                    HintSide.Right  -> Alignment.CenterEnd
                    HintSide.Center -> Alignment.TopCenter
                }
            ) {
                Column(
                    modifier = Modifier
                        .glassSurface(CinemaShapes.large, GlassLevel.OnImage)
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hint.icon != null) {
                        Icon(hint.icon, null, tint = CinemaText, modifier = Modifier.size(28.dp))
                    }
                    Text(hint.text, color = CinemaText, style = MaterialTheme.typography.titleMedium)
                    hint.progress?.let { pr ->
                        LinearProgressIndicator(
                            progress = { pr },
                            modifier = Modifier.width(96.dp).padding(top = 4.dp),
                            color = CinemaPrimaryLight, trackColor = Color(0x44FFFFFF)
                        )
                    }
                }
            }
        }

        // ── Speed menu ────────────────────────────────────────────────────
        if (showSpeedMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .pressable(role = null, pressedScale = 1f) { showSpeedMenu = false },
                contentAlignment = Alignment.Center
            ) {
                GlassPanel(
                    modifier = Modifier.padding(24.dp).widthIn(max = 360.dp),
                    level = GlassLevel.Overlay,
                    shape = CinemaShapes.xlarge
                ) {
                    Text(
                        "سرعت پخش", color = CinemaText,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    AppPrefs.playbackSpeeds.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowItems.forEach { sp ->
                                GlassChip(
                                    label    = sp.label,
                                    selected = currentSpeed == sp.value,
                                    onClick  = {
                                        currentSpeed = sp.value
                                        exoPlayer.setPlaybackParameters(PlaybackParameters(sp.value))
                                        showSpeedMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // ── Audio / subtitle menu (two tidy columns) ─────────────────────
        if (showTracksMenu) {
            val groups = remember(tracksTick, showTracksMenu) { exoPlayer.currentTracks.groups }
            fun label(f: Format, i: Int, prefix: String): String =
                f.label ?: f.language?.let { code -> Locale(code).displayLanguage.ifBlank { code } } ?: "$prefix ${i + 1}"
            val textOff = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
                groups.none { it.type == C.TRACK_TYPE_TEXT && it.isSelected }
            val audioTrackCount = groups.filter { it.type == C.TRACK_TYPE_AUDIO }.sumOf { it.length }
            val subtitleTrackCount = groups.filter { it.type == C.TRACK_TYPE_TEXT }.sumOf { it.length }
            val videoVariantCount = groups.filter { it.type == C.TRACK_TYPE_VIDEO }
                .sumOf { group -> (0 until group.length).count { group.getTrackFormat(it).height > 0 } }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .pressable(role = null, pressedScale = 1f) { showTracksMenu = false },
                contentAlignment = Alignment.Center
            ) {
                GlassPanel(
                    modifier = Modifier
                        .systemBarsPadding()
                        .displayCutoutPadding()
                        .padding(16.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.84f),
                    level = GlassLevel.Overlay,
                    shape = CinemaShapes.xlarge
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "تنظیمات پخش",
                                color = CinemaText,
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = { showTracksMenu = false }) {
                                Text("بستن", color = CinemaPrimaryLight)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GlassChip("کیفیت · $videoVariantCount", tracksTab == 0, { tracksTab = 0 })
                            GlassChip("صدا · $audioTrackCount", tracksTab == 1, { tracksTab = 1 })
                            GlassChip("زیرنویس · $subtitleTrackCount", tracksTab == 2, { tracksTab = 2 })
                        }
                        // Quality: the variants of an adaptive (HLS) stream
                        if (tracksTab == 0) Column(Modifier.fillMaxWidth()) {
                            Text("کیفیت", color = CinemaText, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 8.dp))
                            Column(
                                modifier = Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val pinned = exoPlayer.trackSelectionParameters.overrides.keys
                                    .any { it.type == C.TRACK_TYPE_VIDEO }
                                GlassOptionRow(
                                    label = "خودکار",
                                    selected = !pinned,
                                    onClick = {
                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO).build()
                                        reloadForQuality()
                                        gestureHint = GestureHint("کیفیت: خودکار", Icons.Rounded.Speed)
                                        showTracksMenu = false
                                    }
                                )
                                val variants = buildList {
                                    groups.forEach { g ->
                                        if (g.type == C.TRACK_TYPE_VIDEO) {
                                            for (i in 0 until g.length) {
                                                val h = g.getTrackFormat(i).height
                                                if (h > 0) add(Triple(g, i, h))
                                            }
                                        }
                                    }
                                }.sortedByDescending { it.third }.distinctBy { it.third }
                                variants.forEach { (g, i, h) ->
                                    GlassOptionRow(
                                        label = "${h}p",
                                        selected = pinned && g.isTrackSelected(i),
                                        onClick = {
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                                .build()
                                            reloadForQuality()
                                            gestureHint = GestureHint("کیفیت: ${h}p", Icons.Rounded.Speed)
                                            showTracksMenu = false
                                        }
                                    )
                                }
                                if (variants.isEmpty()) Text("کیفیت دیگری نیست", color = CinemaMuted,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        // Audio
                        if (tracksTab == 1) Column(Modifier.fillMaxWidth()) {
                            Text("صدا", color = CinemaText, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 8.dp))
                            Column(
                                modifier = Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                var n = 0
                                groups.forEach { g ->
                                    if (g.type == C.TRACK_TYPE_AUDIO) {
                                        for (i in 0 until g.length) {
                                            n++
                                            GlassOptionRow(
                                                label = label(g.getTrackFormat(i), n - 1, "Audio"),
                                                selected = g.isTrackSelected(i),
                                                onClick = {
                                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                        .buildUpon()
                                                        .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                                        .build()
                                                    showTracksMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                                if (n == 0) Text("ترک صدای دیگری نیست", color = CinemaMuted,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        // Subtitles
                        if (tracksTab == 2) Column(Modifier.fillMaxWidth()) {
                            Text("زیرنویس", color = CinemaText, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 8.dp))

                            Text("زبان ترجیحی", color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("fa" to "فارسی", "en" to "English", "" to "بدون ترجیح").forEach { (code, name) ->
                                    GlassChip(
                                        name,
                                        preferredSubtitleLanguage == code,
                                        {
                                            preferredSubtitleLanguage = code
                                            AppPrefs.setSubtitleLang(context, code, progressSource)
                                            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                .setPreferredTextLanguage(code.takeIf { it.isNotBlank() })
                                                .setSelectUndeterminedTextLanguage(code.isBlank())
                                                .build()
                                        }
                                    )
                                }
                            }
                            if (tmdbId.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    GlassChip(
                                        if (tsdbSubtitleLoading) "در حال جست‌وجو در TSDB…" else "جست‌وجوی زیرنویس",
                                        false,
                                        {
                                            if (!tsdbSubtitleLoading) scope.launch {
                                                tsdbSubtitleLoading = true
                                                tsdbSubtitleError = ""
                                                try {
                                                    val numericTmdbId = tmdbId.toIntOrNull() ?: 0
                                                    val subtitleVideoId = com.cinema.data.api.VideoId.Tmdb(
                                                        numericTmdbId, if (isTv) "tv" else "movie",
                                                        season.takeIf { isTv }, episode.takeIf { isTv }
                                                    )
                                                    val repository = com.cinema.data.api.SubtitleRepository(appContext = context.applicationContext)
                                                    val downloaded = if (numericTmdbId <= 0) emptyList() else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                        repository.searchAndDownload(
                                                            context,
                                                            subtitleVideoId,
                                                            preferredSubtitleLanguage.ifBlank { "fa" }
                                                        )
                                                    }
                                                    // searchAndDownload returns only this search batch; refresh the persisted
                                                    // index so older downloads remain visible after every new search.
                                                    tsdbSubtitleResults = if (numericTmdbId > 0) {
                                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                                            repository.saved(context, subtitleVideoId)
                                                        }
                                                    } else emptyList()
                                                    if (downloaded.isEmpty()) {
                                                        tsdbSubtitleError = if (tsdbSubtitleResults.isNotEmpty())
                                                            "زیرنویس جدیدی پیدا نشد؛ دانلودهای قبلی همچنان در کتابخانه هستند."
                                                        else "زیرنویسی پیدا نشد؛ اتصال اینترنت یا شناسه فیلم را بررسی کن."
                                                    }
                                                } catch (e: Exception) {
                                                    tsdbSubtitleError = "ارتباط با TSDB برقرار نشد. اتصال اینترنت را بررسی کن."
                                                } finally {
                                                    tsdbSubtitleLoading = false
                                                }
                                            }
                                        }
                                    )
                                    Text("ذخیره آفلاین", color = CinemaMuted, style = MaterialTheme.typography.labelSmall)
                                }
                                if (tsdbSubtitleError.isNotBlank()) {
                                    Text(tsdbSubtitleError, color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                                }
                                if (tsdbSubtitleResults.isNotEmpty()) {
                                    Text(
                                        "زیرنویس‌های ذخیره‌شده روی دستگاه · ${tsdbSubtitleResults.size}",
                                        color = CinemaPrimaryLight,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf("all" to "همه", "fa" to "فارسی", "en" to "English", "other" to "سایر زبان‌ها").forEach { (code, label) ->
                                            GlassChip(label, savedSubtitleFilter == code, { savedSubtitleFilter = code })
                                        }
                                    }
                                    val visibleSavedSubtitles = tsdbSubtitleResults.filter { item ->
                                        when (savedSubtitleFilter) {
                                            "fa" -> item.language.equals("fa", true) || item.language.equals("fas", true) || item.language.equals("per", true)
                                            "en" -> item.language.equals("en", true) || item.language.equals("eng", true)
                                            "other" -> !item.language.equals("fa", true) && !item.language.equals("fas", true) && !item.language.equals("per", true) && !item.language.equals("en", true) && !item.language.equals("eng", true)
                                            else -> true
                                        }
                                    }
                                    // Keep the persisted newest-first order for ties, while surfacing
                                    // the user's preferred language and ordinary subtitles first.
                                    val sortedSavedSubtitles = visibleSavedSubtitles.sortedWith(
                                        compareByDescending<com.cinema.data.api.SubtitleFile> {
                                            langKey(it.language) == langKey(preferredSubtitleLanguage)
                                        }.thenBy { it.hearingImpaired }
                                            .thenByDescending { it.releaseName.isNotBlank() }
                                    )
                                    Column(
                                        modifier = Modifier.heightIn(max = 125.dp).verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        sortedSavedSubtitles.forEach { item ->
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(Modifier.weight(1f)) {
                                                    GlassOptionRow(
                                                        label = buildString {
                                                            append(subtitleLanguageLabel(item.language))
                                                            append(" · ")
                                                            append(item.releaseName.ifBlank { "زیرنویس ذخیره‌شده" })
                                                            if (item.hearingImpaired) append(" · ناشنوایان (HI)")
                                                            append(" · TSDB")
                                                        },
                                                        selected = false,
                                                        onClick = {
                                                            val current = activeMediaItem
                                                            if (current != null) {
                                                                val config = ExoMediaItem.SubtitleConfiguration.Builder(Uri.parse(item.localUri))
                                                                    .setMimeType(MimeTypes.TEXT_VTT)
                                                                    .setLanguage(item.language.takeIf { it.isNotBlank() })
                                                                    .setLabel(buildString {
                                                                        append("دانلودشده · ")
                                                                        append(subtitleLanguageLabel(item.language))
                                                                        if (item.hearingImpaired) append(" · HI")
                                                                        if (item.releaseName.isNotBlank()) append(" · ${item.releaseName}")
                                                                    })
                                                                    .setSelectionFlags(if (item.language == preferredSubtitleLanguage) C.SELECTION_FLAG_DEFAULT else 0)
                                                                    .build()
                                                                val existing = current.localConfiguration?.subtitleConfigurations.orEmpty()
                                                                val updated = current.buildUpon()
                                                                    .setSubtitleConfigurations((existing + config).distinctBy { it.uri.toString() }.take(24))
                                                                    .build()
                                                                activeMediaItem = updated
                                                                val pos = exoPlayer.currentPosition
                                                                val play = exoPlayer.playWhenReady
                                                                reloadForQuality()
                                                                exoPlayer.seekTo(pos)
                                                                exoPlayer.playWhenReady = play
                                                                selectedSubtitleReportLabel = item.releaseName
                                                                gestureHint = GestureHint("زیرنویس ذخیره‌شده اضافه شد", Icons.Rounded.Subtitles)
                                                            }
                                                        }
                                                    )
                                                }
                                                GlassIconButton(Icons.Rounded.DeleteOutline, "حذف زیرنویس ذخیره‌شده", onClick = {
                                                    pendingSubtitleDelete = item
                                                })
                                            }
                                        }
                                        if (visibleSavedSubtitles.isEmpty()) {
                                            Text("برای این زبان زیرنویس ذخیره‌شده‌ای وجود ندارد.", color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "تأخیر زیرنویس فایل خارجی: ${if (externalSubtitleDelayMs > 0) "+" else ""}${externalSubtitleDelayMs} ms",
                                color = CinemaMuted,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(-5000, -2000, -500, 0, 500, 2000, 5000).forEach { offset ->
                                    GlassChip(
                                        when (offset) {
                                            -5000 -> "-5s"; -2000 -> "-2s"; -500 -> "-0.5s"
                                            0 -> "صفر"; 500 -> "+0.5s"; 2000 -> "+2s"; else -> "+5s"
                                        },
                                        externalSubtitleDelayMs == offset,
                                        {
                                            externalSubtitleDelayMs = offset
                                            AppPrefs.setSubtitleDelayMs(context, offset, progressSource)
                                        }
                                    )
                                }
                            }
                            Text(
                                "این تنظیم برای فایل‌های SRT/VTT/ASS خارجی و زیرنویس‌های همراه تورنت در بارگذاری بعدی اعمال می‌شود.",
                                color = CinemaMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Column(
                                modifier = Modifier.heightIn(max = 150.dp).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GlassOptionRow(
                                    label = "خاموش",
                                    selected = textOff,
                                    onClick = {
                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                                        showTracksMenu = false
                                    }
                                )
                                var n = 0
                                groups.forEach { g ->
                                    if (g.type == C.TRACK_TYPE_TEXT) {
                                        for (i in 0 until g.length) {
                                            n++
                                            GlassOptionRow(
                                                label = label(g.getTrackFormat(i), n - 1, "Subtitle"),
                                                selected = !textOff && g.isTrackSelected(i),
                                                onClick = {
                                                    selectedSubtitleReportLabel = label(g.getTrackFormat(i), n - 1, "Subtitle")
                                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                        .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, i))
                                                        .build()
                                                    showTracksMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                                if (n == 0) Text("زیرنویسی در این ویدیو پیدا نشد", color = CinemaMuted,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                onClick = { showSubtitleReportDialog = true },
                                enabled = selectedSubtitleReportLabel.isNotBlank()
                            ) {
                                Text("گزارش زیرنویس نامناسب", color = if (selectedSubtitleReportLabel.isNotBlank()) CinemaPrimaryLight else CinemaMuted)
                            }
                        }
                    }
                }
            }
        }

        pendingSubtitleDelete?.let { subtitle ->
            AlertDialog(
                onDismissRequest = { pendingSubtitleDelete = null },
                title = { Text("حذف زیرنویس", color = CinemaText) },
                text = { Text("فایل «${subtitle.releaseName}» از کتابخانه زیرنویس‌های ذخیره‌شده این فیلم حذف شود؟", color = CinemaMuted) },
                confirmButton = {
                    TextButton(onClick = {
                        val numericId = tmdbId.toIntOrNull() ?: 0
                        val videoId = com.cinema.data.api.VideoId.Tmdb(
                            numericId, if (isTv) "tv" else "movie", season.takeIf { isTv }, episode.takeIf { isTv }
                        )
                        val removed = com.cinema.data.api.SubtitleRepository().removeSaved(context, videoId, subtitle)
                        if (removed) {
                            tsdbSubtitleResults = tsdbSubtitleResults.filterNot { it.localPath == subtitle.localPath }
                            tsdbSubtitleError = "زیرنویس از کتابخانه حذف شد."
                        } else {
                            tsdbSubtitleError = "حذف فایل زیرنویس انجام نشد."
                        }
                        pendingSubtitleDelete = null
                    }) { Text("حذف", color = CinemaPrimaryLight) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingSubtitleDelete = null }) { Text("انصراف", color = CinemaMuted) }
                },
                containerColor = Color(0xFF1B1B26)
            )
        }

        if (showSubtitleReportDialog) {
            AlertDialog(
                onDismissRequest = { showSubtitleReportDialog = false },
                title = { Text("گزارش مشکل زیرنویس", color = CinemaText) },
                text = { Text("مشکل زیرنویس «$selectedSubtitleReportLabel» چیست؟ گزارش فقط پس از انتخاب برنامه ارسال و توسط خودت تأیید می‌شود.", color = CinemaMuted) },
                confirmButton = {
                    Column {
                        listOf(
                            "زبان زیرنویس اشتباه است",
                            "زیرنویس با فیلم هماهنگ نیست",
                            "زیرنویس مربوط به فیلم یا قسمت دیگری است",
                            "زیرنویس ناقص یا خراب است"
                        ).forEach { reason ->
                            TextButton(onClick = {
                                val report = "گزارش زیرنویس در Cinema\nعنوان محتوا: $title\nزیرنویس: $selectedSubtitleReportLabel\nمشکل: $reason"
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "گزارش زیرنویس Cinema")
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                runCatching { context.startActivity(Intent.createChooser(send, "ارسال گزارش زیرنویس")) }
                                showSubtitleReportDialog = false
                            }) { Text(reason, color = CinemaPrimaryLight) }
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showSubtitleReportDialog = false }) { Text("انصراف") }
                },
                containerColor = Color(0xFF1B1B26)
            )
        }

        // ── Error ─────────────────────────────────────────────────────────
        (state as? PlayerState.Error)?.let { err ->
            CinemaBackdrop(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .displayCutoutPadding()
                ) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "بازگشت", onBack)
                    }
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        GlassErrorPanel(
                            message = err.msg,
                            title   = "پخش انجام نشد",
                            onRetry = { retryExtract() },
                            modifier = Modifier.widthIn(max = 400.dp)
                        )
                        if (safeUrl != null) {
                            Spacer(Modifier.height(12.dp))
                            GlassButton(
                                text = "پخش در حالت سازگار",
                                icon = Icons.Rounded.PlayArrow,
                                height = 52.dp,
                                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                                onClick = {
                                    exoPlayer.pause()
                                    webMode = true
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                            GlassButton(
                                text = "باز کردن در مرورگر",
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                style = GlassButtonStyle.Glass,
                                height = 48.dp,
                                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        // ── Compatibility mode: the embed page itself (works like the browser) ──
        if (webMode && safeUrl != null) {
            CompatWebPlayer(
                url = safeUrl,
                interactive = interactive,
                allowExternalUrl = allowExternalUrl,
                onSubtitle = { u -> if (!subs.contains(u)) subs.add(u) },
                onProgress = { positionMs, durationMs ->
                    com.cinema.data.WatchProgress.save(context, url, positionMs, durationMs, progressSource)
                },
                onUseStream = { u ->
                    webMode = false
                    autoFallbackDone = true
                    startPlayback(u)
                },
                onBack = { if (interactive) onBack() else webMode = false }
            )
        }

        if (streamUrl != null && state !is PlayerState.Error) {
            val hasTracks = remember(tracksTick) {
                val g = exoPlayer.currentTracks.groups
                g.count { it.type == C.TRACK_TYPE_AUDIO } > 1 || g.any { it.type == C.TRACK_TYPE_TEXT } ||
                    g.any { it.type == C.TRACK_TYPE_VIDEO && it.length > 1 }
            }
            val playing = state is PlayerState.Playing || state is PlayerState.Buffering
            val info = remember(tracksTick, duration, streamUrl, state) {
                playbackInfo(context, exoPlayer, duration, streamUrl)
            }
            val cornerPadding = Modifier
                .let { if (!isFullscreen) it.systemBarsPadding() else it }
                .displayCutoutPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp)

            AnimatedVisibility(
                visible  = controlsVisible && !isLocked,
                enter    = fadeIn(),
                exit     = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0xCC000000),
                                0.28f to Color.Transparent,
                                0.62f to Color.Transparent,
                                1.0f to Color(0xE6000000)
                            )
                        )
                ) {
                    // Top-left: [lock slot] [menu button], and the actions under them when opened
                    Column(modifier = Modifier.align(Alignment.TopStart).then(cornerPadding)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(52.dp))   // the lock icon is drawn here, see below
                            HamburgerToggle(
                                expanded = menuOpen,
                                onClick = { menuOpen = !menuOpen; showControls() }
                            )
                        }
                        AnimatedVisibility(visible = menuOpen) {
                            Row(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .widthIn(max = 420.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassIconButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "بازگشت",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    onClick = { if (isFullscreen) isFullscreen = false else onBack() }
                                )
                                // Keep this entry available even when the stream has no embedded tracks:
                                // the subtitle panel can still search and add an external subtitle.
                                GlassIconButton(
                                    icon = Icons.Rounded.Subtitles,
                                    contentDescription = "صدا و زیرنویس",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    onClick = { showTracksMenu = true; menuOpen = false }
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Speed,
                                    contentDescription = "سرعت پخش",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    selected = currentSpeed != 1.0f,
                                    onClick = { showSpeedMenu = true; menuOpen = false }
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.AspectRatio,
                                    contentDescription = "اندازه تصویر",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    onClick = {
                                        resizeIdx = (resizeIdx + 1) % 3
                                        gestureHint = GestureHint(
                                            listOf("متناسب", "پر کردن", "بزرگنمایی")[resizeIdx], Icons.Rounded.AspectRatio
                                        )
                                        showControls()
                                    }
                                )
                                GlassIconButton(
                                    icon = if (repeatOn) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = "تکرار",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    selected = repeatOn,
                                    onClick = {
                                        repeatOn = !repeatOn
                                        exoPlayer.repeatMode = if (repeatOn) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                        gestureHint = GestureHint(
                                            if (repeatOn) "تکرار روشن" else "تکرار خاموش",
                                            if (repeatOn) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                                        )
                                        showControls()
                                    }
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Bedtime,
                                    contentDescription = "تایمر خواب",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    selected = sleepMinutes > 0,
                                    onClick = {
                                        sleepMinutes = when (sleepMinutes) { 0 -> 15; 15 -> 30; 30 -> 60; else -> 0 }
                                        gestureHint = GestureHint(
                                            if (sleepMinutes > 0) "خاموشی بعد از $sleepMinutes دقیقه" else "تایمر خواب خاموش",
                                            Icons.Rounded.Bedtime
                                        )
                                        showControls()
                                    }
                                )
                                GlassIconButton(
                                    icon = Icons.Rounded.Schedule,
                                    contentDescription = "رفتن به زمان دلخواه",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    onClick = { showGoTo = true; menuOpen = false }
                                )
                                GlassIconButton(
                                    icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = if (isFullscreen) "عمودی" else "افقی",
                                    visualSize = 34.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    onClick = { isFullscreen = !isFullscreen }
                                )
                            }
                        }
                    }

                    // Top-right: title, then quality and file size
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .then(cornerPadding)
                            .widthIn(max = 240.dp)
                            .glassSurface(CinemaShapes.large, GlassLevel.OnImage)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            title, color = CinemaText,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (info.isNotBlank()) {
                            Text(info, color = CinemaMuted, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                        Row(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .glassSurface(CinemaShapes.pill, GlassLevel.Subtle)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .background(CinemaPrimaryLight, CircleShape)
                            )
                            Text(
                                if (progressSource == "internal") "سرور داخلی" else "سرور گلوبال",
                                color = CinemaPrimaryLight,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }

                    // Center: rewind / play-pause / forward
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(36.dp),
                        verticalAlignment     = Alignment.CenterVertically
                    ) {
                        GlassIconButton(
                            icon = Icons.Rounded.FastRewind,
                            contentDescription = "عقب",
                            visualSize = 38.dp, iconSize = 20.dp,
                            level = GlassLevel.Subtle,
                            modifier = Modifier.alpha(0.85f),
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition - seekSec * 1000L).coerceAtLeast(0))
                                gestureHint = GestureHint("−${seekSec}s", Icons.Rounded.FastRewind, HintSide.Left)
                                showControls()
                            }
                        )
                        if (state is PlayerState.Buffering) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .glassSurface(CircleShape, GlassLevel.Normal),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = CinemaPrimaryLight
                                )
                            }
                        } else {
                            GlassIconButton(
                                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "پخش یا توقف",
                                visualSize = 54.dp, iconSize = 28.dp,
                                level = GlassLevel.Normal,
                                modifier = Modifier.alpha(0.9f),
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    showControls()
                                }
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.FastForward,
                            contentDescription = "جلو",
                            visualSize = 38.dp, iconSize = 20.dp,
                            level = GlassLevel.Subtle,
                            modifier = Modifier.alpha(0.85f),
                            onClick = {
                                exoPlayer.seekTo((exoPlayer.currentPosition + seekSec * 1000L).coerceAtMost(duration))
                                gestureHint = GestureHint("+${seekSec}s", Icons.Rounded.FastForward, HintSide.Right)
                                showControls()
                            }
                        )
                    }

                    // Bottom: elapsed / total on the left, the small seek ring on the right
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .let { if (!isFullscreen) it.systemBarsPadding() else it }
                            .displayCutoutPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            formatTime(if (isSeeking) (seekPosition * duration).toLong() else position) +
                                " / " + formatTime(duration),
                            color = CinemaText, style = MaterialTheme.typography.labelMedium
                        )
                        Spacer(Modifier.weight(1f))
                        if (duration > 0) {
                            val shownPos = if (isSeeking) (seekPosition * duration).toLong() else position
                            CircularSeek(
                                progress = if (isSeeking) seekPosition else (position.toFloat() / duration).coerceIn(0f, 1f),
                                centerText = "-" + formatTime((duration - shownPos).coerceAtLeast(0L)),
                                onChange = { f ->
                                    isSeeking = true
                                    seekPosition = f
                                    controlsVisible = true
                                },
                                onFinish = {
                                    if (isSeeking) exoPlayer.seekTo((seekPosition * duration).toLong())
                                    isSeeking = false
                                    showControls()
                                }
                            )
                        } else {
                            CircularSeek(
                                progress = bufferPct, centerText = "…",
                                onChange = {}, onFinish = {}, enabled = false
                            )
                        }
                    }
                }
            }

            // The lock: the only control that is always on screen (dimmer while the rest is hidden).
            Box(modifier = Modifier.align(Alignment.TopStart).then(cornerPadding)) {
                GlassIconButton(
                    icon = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = if (isLocked) "باز کردن قفل" else "قفل کنترل‌ها",
                    visualSize = 34.dp, iconSize = 18.dp,
                    level = GlassLevel.Subtle,
                    modifier = Modifier.alpha(if (controlsVisible || isLocked) 0.9f else 0.35f),
                    selected = isLocked,
                    onClick = {
                        isLocked = !isLocked
                        menuOpen = false
                        gestureHint = GestureHint(
                            if (isLocked) "قفل شد" else "باز شد",
                            if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen
                        )
                        showControls()
                    }
                )
            }
        }

        // ── Go to a chosen time ───────────────────────────────────────────
        if (showGoTo) {
            var text by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showGoTo = false },
                containerColor = Color(0xFF1B1B26),
                title = { Text("رفتن به زمان دلخواه", color = CinemaText) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = text, onValueChange = { text = it }, singleLine = true,
                            textStyle = TextStyle(color = CinemaText),
                            placeholder = { Text("1:25:30  یا  45:10", color = CinemaMuted) }
                        )
                        Text("عدد تنها یعنی دقیقه", color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val ms = parseTimeInput(text)
                        if (ms != null) {
                            exoPlayer.seekTo(if (duration > 0) ms.coerceAtMost(duration) else ms)
                            showGoTo = false
                            showControls()
                        }
                    }) { Text("برو") }
                },
                dismissButton = { TextButton(onClick = { showGoTo = false }) { Text("لغو") } }
            )
        }
    }
}

@Composable
private fun PlayerPill(icon: ImageVector, label: String, onClick: () -> Unit, highlighted: Boolean = false) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .pressable(pressedScale = 0.95f, haptic = true, onClick = onClick)
            .glassSurface(CinemaShapes.pill, GlassLevel.OnImage, selected = highlighted)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, null, tint = CinemaText, modifier = Modifier.size(16.dp))
        Text(label, color = CinemaText, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/**
 * Fallback for streams ExoPlayer cannot play: shows the embed page in a WebView, the same way a browser would.
 * Fullscreen requests from the page's own player are supported.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CompatWebPlayer(
    url: String,
    interactive: Boolean,
    allowExternalUrl: Boolean,
    onSubtitle: (String) -> Unit,
    onProgress: (Long, Long) -> Unit,
    onUseStream: (String) -> Unit,
    onBack: () -> Unit
) {
    var customView by remember { mutableStateOf<View?>(null) }
    var customCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var foundStream by remember { mutableStateOf<String?>(null) }
    val web = remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        if (customView != null) {
            customCallback?.onCustomViewHidden()
            customView = null
        } else onBack()
    }
    DisposableEffect(Unit) {
        onDispose {
            web.value?.let { it.stopLoading(); it.loadUrl("about:blank"); it.destroy() }
            web.value = null
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).also { wv ->
                    wv.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(false)
                        setSupportZoom(false)
                        builtInZoomControls = false
                        userAgentString = WebSettings.getDefaultUserAgent(ctx)
                            .replace("; wv", "").replace(" Version/4.0", "")
                    }
                    // The captcha of server 2 lives in a cross-site iframe and keeps its session in a cookie:
                    // without third-party cookies it never shows up / never accepts the answer.
                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(wv, true)
                    }
                    wv.setBackgroundColor(android.graphics.Color.BLACK)
                    if (interactive) {
                        val progressBridge = object {
                            @JavascriptInterface
                            fun onVidLinkProgress(positionSeconds: Double, durationSeconds: Double) =
                                reportProgress(positionSeconds, durationSeconds)

                            @JavascriptInterface
                            fun onVidSrcProgress(positionSeconds: Double, durationSeconds: Double) =
                                reportProgress(positionSeconds, durationSeconds)

                            private fun reportProgress(positionSeconds: Double, durationSeconds: Double) {
                                if (!positionSeconds.isFinite() || !durationSeconds.isFinite()) return
                                val positionMs = (positionSeconds * 1000.0).toLong().coerceAtLeast(0L)
                                val durationMs = (durationSeconds * 1000.0).toLong().coerceAtLeast(0L)
                                if (durationMs > 0L) onProgress(positionMs, durationMs)
                            }
                        }
                        wv.addJavascriptInterface(progressBridge, "CinemaVidLink")
                        wv.addJavascriptInterface(progressBridge, "CinemaVidSrc")
                    }
                    wv.webChromeClient = object : WebChromeClient() {
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            customView = view
                            customCallback = callback
                        }
                        override fun onHideCustomView() {
                            customView = null
                            customCallback = null
                        }
                    }
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, pageUrl: String?) {
                            super.onPageFinished(view, pageUrl)
                            if (interactive) {
                                view?.evaluateJavascript("""(function(){
                                    if (window.__cinemaVidLinkListener) return;
                                    window.__cinemaVidLinkListener = true;
                                    window.addEventListener('message', function(event) {
                                        if (event.origin !== 'https://vidlink.pro') return;
                                        var data = event.data;
                                        if (!data || typeof data !== 'object') return;
                                        if (data.type !== 'PLAYER_EVENT' && data.type !== 'MEDIA_DATA') return;
                                        var p = data.data || {};
                                        var pos = Number(p.currentTime || (p.progress && p.progress.watched) || 0);
                                        var dur = Number(p.duration || (p.progress && p.progress.duration) || 0);
                                        if (isFinite(pos) && isFinite(dur) && dur > 0 && window.CinemaVidLink) {
                                            window.CinemaVidLink.onVidLinkProgress(pos, dur);
                                        }
                                    });
                                })();""".trimIndent(), null)
                            }
                        }
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val req = request ?: return true
                            if (!req.isForMainFrame) return false          // never block iframes (captcha / player)
                            val u = req.url
                            if (u.scheme != "http" && u.scheme != "https") return true   // intent:, market: …
                            // Server 2 hops across several hosts: only block unknown hosts on the normal path.
                            if (interactive) return !Server2.isAllowedUrl(u.toString(), context)
                            return !(Server2.isAllowedUrl(u.toString(), context) || (allowExternalUrl && u.scheme in setOf("https", "http") && !u.host.isNullOrBlank()))
                        }

                        // Passive look at the page's requests (no script injection, so the captcha is untouched).
                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                            val u = request?.url?.toString() ?: return null
                            if (isSubtitleUrl(u)) view?.post { onSubtitle(u) }
                            val isMaster = TOKEN_PLAYLIST.containsMatchIn(u) && !u.contains("/content/") &&
                                !Regex("/pl/[^/?]+/[^/?]+").containsMatchIn(u)
                            if ((isMaster || u.contains(".m3u8")) && foundStream == null) view?.post { foundStream = u }
                            return null
                        }
                    }
                    web.value = wv
                    if (Server2.isVidSrc(url)) {
                        // VidSrc reports PLAYER_EVENT to the parent window. Host it in a same-origin
                        // wrapper iframe so Android WebView can safely receive progress events.
                        val resumeSource = if (allowExternalUrl) "internal" else "global"
                        val resumeMs = com.cinema.data.WatchProgress.resumePosition(ctx, url, resumeSource) ?: 0L
                        val embedUrl = if (resumeMs >= 30_000L) {
                            Uri.parse(url).buildUpon().appendQueryParameter("startAt", (resumeMs / 1000L).toString()).build().toString()
                        } else url
                        val iframeUrl = embedUrl.replace("&", "&amp;").replace("\"", "&quot;")
                        val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1"><style>html,body{margin:0;width:100%;height:100%;background:#000;overflow:hidden}iframe{border:0;width:100%;height:100%;}</style></head><body><iframe id="vidsrc-player" src="$iframeUrl" allow="autoplay; fullscreen; picture-in-picture; encrypted-media" allowfullscreen referrerpolicy="origin"></iframe><script>(function(){var f=document.getElementById('vidsrc-player');window.addEventListener('message',function(e){if(e.origin!=='https://vidsrc.sh'||e.source!==f.contentWindow)return;var m=e.data;if(!m||m.type!=='PLAYER_EVENT'||!m.data)return;var p=m.data.player_progress,d=m.data.player_duration;if(typeof p==='number'&&typeof d==='number'&&isFinite(p)&&isFinite(d)&&d>0&&window.CinemaVidSrc){window.CinemaVidSrc.onVidSrcProgress(p,d);}});})();</script></body></html>"""
                        wv.loadDataWithBaseURL("https://vidsrc.sh/", html, "text/html", "UTF-8", null)
                    } else {
                        wv.loadUrl(url)
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        customView?.let { v ->
            AndroidView(factory = { v }, modifier = Modifier.fillMaxSize().background(Color.Black))
        }
        if (customView == null) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "بازگشت",
                level = GlassLevel.OnImage,
                onClick = onBack,
                modifier = Modifier.align(Alignment.TopStart).systemBarsPadding().padding(8.dp)
            )
            foundStream?.let { stream ->
                GlassButton(
                    text = "پخش با پلیر برنامه",
                    icon = Icons.Rounded.PlayArrow,
                    height = 44.dp,
                    onClick = { onUseStream(stream) },
                    modifier = Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(8.dp)
                )
            }
        }
    }
}


private fun formatSize(bytes: Long): String {
    if (bytes <= 0) return ""
    val gb = bytes / 1_073_741_824.0
    return if (gb >= 1) "%.2f GB".format(gb) else "%.0f MB".format(bytes / 1_048_576.0)
}

private fun localFileSize(context: Context, url: String): Long = runCatching {
    when {
        url.startsWith("file://") -> File(Uri.parse(url).path.orEmpty()).length()
        url.startsWith("content://") -> context.contentResolver
            .query(Uri.parse(url), arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getLong(0) else 0L } ?: 0L
        else -> 0L
    }
}.getOrDefault(0L)

/** "1080p · ~1.42 GB": the real height of the playing video and its size (exact for local files, estimated otherwise). */
@OptIn(UnstableApi::class)
private fun playbackInfo(context: Context, player: ExoPlayer, durationMs: Long, url: String?): String {
    val vf = player.videoFormat
    val h = vf?.height?.takeIf { it > 0 } ?: player.videoSize.height.takeIf { it > 0 }
    val parts = mutableListOf<String>()
    h?.let { parts += "${it}p" }
    val exact = if (url != null) localFileSize(context, url) else 0L
    if (exact > 0) parts += formatSize(exact)
    else {
        val bitrate = vf?.bitrate?.takeIf { it > 0 }
        if (bitrate != null && durationMs > 0) parts += "~" + formatSize((bitrate / 8.0 * durationMs / 1000.0).toLong())
    }
    return parts.joinToString(" · ")
}
