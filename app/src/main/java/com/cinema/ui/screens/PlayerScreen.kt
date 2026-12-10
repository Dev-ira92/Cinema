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
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Lock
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
    return TOKEN_PLAYLIST.containsMatchIn(l) || l.contains(".m3u8") || l.contains(".mp4") ||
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
    onBack: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        PlayerContent(url, title, onBack)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(UnstableApi::class)
@Composable
private fun PlayerContent(
    url   : String,
    title : String,
    onBack: () -> Unit
) {
    val context   = LocalContext.current
    val activity  = remember(context) { context.findActivity() }
    val safeUrl   = remember(url) { url.takeIf { Server2.isAllowedUrl(it) } }
    val direct    = remember(url) {
        url.startsWith("content://") ||
            url.startsWith("file://") || url.startsWith("http://127.0.0.1")
    }
    val interactive = remember(url) { Server2.isInteractive(url) }
    val scope     = rememberCoroutineScope()

    // Settings
    val gestureSeek   = remember { AppPrefs.gestureSeek(context) }
    val seekSec       = remember { AppPrefs.seekSeconds(context) }
    val showRemaining = remember { AppPrefs.showRemaining(context) }
    val defaultSpeed  = remember { AppPrefs.playbackSpeed(context) }

    // Player state
    var state       by remember { mutableStateOf<PlayerState>(PlayerState.Extracting) }
    var streamUrl   by remember { mutableStateOf<String?>(null) }
    var extractTry  by remember { mutableIntStateOf(0) }
    var bufferPct   by remember { mutableFloatStateOf(0f) }

    // Playback tracking
    var position    by remember { mutableLongStateOf(0L) }
    var duration    by remember { mutableLongStateOf(0L) }
    var isSeeking   by remember { mutableStateOf(false) }
    var seekPosition by remember { mutableFloatStateOf(0f) }

    // Controls visibility
    var controlsVisible by remember { mutableStateOf(true) }
    var isFullscreen    by remember { mutableStateOf(AppPrefs.autoFullscreen(context)) }
    var isLocked        by remember { mutableStateOf(false) }
    var showSpeedMenu   by remember { mutableStateOf(false) }
    var showTracksMenu  by remember { mutableStateOf(false) }
    var resizeIdx       by remember { mutableIntStateOf(0) }   // 0 fit, 1 fill, 2 zoom
    var tracksTick      by remember { mutableIntStateOf(0) }
    var currentSpeed    by remember { mutableFloatStateOf(defaultSpeed) }

    // Gesture feedback
    var gestureHint by remember { mutableStateOf<GestureHint?>(null) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = AppPrefs.autoPlay(context)
            setPlaybackParameters(PlaybackParameters(defaultSpeed))
            AppPrefs.subtitleLang(context).takeIf { it.isNotBlank() }?.let { lang ->
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setPreferredTextLanguage(lang)
                    .build()
            }
        }
    }

    val webView = remember { mutableStateOf<WebView?>(null) }
    var webMode by remember { mutableStateOf(interactive) }   // compatibility mode: show the embed page itself
    var autoFallbackDone by remember { mutableStateOf(false) }
    // Rebuilds the media source (same item, same headers). Needed to apply a new video quality right away.
    val sourceBuilder = remember { arrayOfNulls<() -> androidx.media3.exoplayer.source.MediaSource>(1) }
    val subs = remember { java.util.Collections.synchronizedList(mutableListOf<String>()) }

    // Auto-hide controls: one timer (a new interaction restarts it), never hides while seeking or in a menu.
    val hideJob = remember { arrayOfNulls<Job>(1) }
    fun resetHideTimer() {
        hideJob[0]?.cancel()
        hideJob[0] = scope.launch {
            delay(5000)
            while (isSeeking || showSpeedMenu || showTracksMenu) delay(500)
            controlsVisible = false
        }
    }

    fun showControls() {
        controlsVisible = true
        if (state is PlayerState.Playing) resetHideTimer()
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
        while (true) {
            delay(500)
            if (state is PlayerState.Playing || state is PlayerState.Buffering) {
                position = exoPlayer.currentPosition
                duration = exoPlayer.duration.coerceAtLeast(0)
                bufferPct = exoPlayer.bufferedPercentage / 100f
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
            val referer = Server2.refererFor(url)
            val dataSourceFactory = OkHttpDataSource.Factory(
                OkHttpClient.Builder().addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("Referer", referer)
                            .header("Origin",  referer.trimEnd('/'))
                            .header("User-Agent",
                                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
                            .build()
                    )
                }.build()
            )

            // Extra subtitles by title id (user language first, then English).
            val wyzie = withTimeoutOrNull(4_000) {
                val m = Regex("/(movie|tv)/(\\d+)(?:/(\\d+)/(\\d+))?").find(url)
                if (m == null || direct) emptyList()
                else {
                    val id = m.groupValues[2]
                    val se = m.groupValues[3].toIntOrNull()
                    val ep = m.groupValues[4].toIntOrNull()
                    listOf(AppPrefs.subtitleLang(context), "en").filter { it.isNotBlank() }.distinct()
                        .flatMap { l -> com.cinema.data.api.WyzieApi.search(id, se, ep, l).take(2) }
                }
            } ?: emptyList()

            val prefLang = langKey(AppPrefs.subtitleLang(context))
            val subConfigs = subs.toList().distinct().take(8).mapIndexed { i, u ->
                val clean = u.substringBefore('?')
                val mime = when (clean.substringAfterLast('.').lowercase()) {
                    "srt" -> MimeTypes.APPLICATION_SUBRIP
                    "ass", "ssa" -> MimeTypes.TEXT_SSA
                    else -> MimeTypes.TEXT_VTT
                }
                val name = clean.substringAfterLast('/').substringBeforeLast('.')
                val lang = guessSubLang(name)
                ExoMediaItem.SubtitleConfiguration.Builder(Uri.parse(u))
                    .setMimeType(mime)
                    .setLanguage(lang)
                    .setLabel(name.ifBlank { "Subtitle ${i + 1}" })
                    .setSelectionFlags(if (lang != null && lang == prefLang) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }

            val wyzieConfigs = wyzie.map { f ->
                val lang = langKey(f.lang).ifBlank { null }
                ExoMediaItem.SubtitleConfiguration.Builder(Uri.parse(f.url))
                    .setMimeType(if (f.format == "vtt") MimeTypes.TEXT_VTT else MimeTypes.APPLICATION_SUBRIP)
                    .setLanguage(lang)
                    .setLabel(f.label)
                    .setSelectionFlags(if (lang != null && lang == prefLang) C.SELECTION_FLAG_DEFAULT else 0)
                    .build()
            }

            val mediaItem = ExoMediaItem.Builder()
                .setUri(Uri.parse(sUrl))
                .apply { if (sUrl.contains(".m3u8") || TOKEN_PLAYLIST.containsMatchIn(sUrl)) setMimeType(MimeTypes.APPLICATION_M3U8) }
                .setSubtitleConfigurations((subConfigs + wyzieConfigs).distinctBy { it.uri.toString() }.take(10))
                .build()

            try {
                val build = {
                    DefaultMediaSourceFactory(DefaultDataSource.Factory(context, dataSourceFactory))
                        .createMediaSource(mediaItem)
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
                    val pref = langKey(AppPrefs.subtitleLang(context))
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

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .pressable(role = null, pressedScale = 1f) { showTracksMenu = false },
                contentAlignment = Alignment.Center
            ) {
                GlassPanel(
                    modifier = Modifier.padding(20.dp).widthIn(max = 840.dp),
                    level = GlassLevel.Overlay,
                    shape = CinemaShapes.xlarge
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Quality: the variants of an adaptive (HLS) stream
                        Column(Modifier.weight(1f)) {
                            Text("کیفیت", color = CinemaText, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 8.dp))
                            Column(
                                modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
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
                        Column(Modifier.weight(1f)) {
                            Text("صدا", color = CinemaText, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 8.dp))
                            Column(
                                modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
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
                        Column(Modifier.weight(1f)) {
                            Text("زیرنویس", color = CinemaText, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 8.dp))
                            Column(
                                modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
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
                        }
                    }
                }
            }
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
                onSubtitle = { u -> if (!subs.contains(u)) subs.add(u) },
                onUseStream = { u ->
                    webMode = false
                    autoFallbackDone = true
                    startPlayback(u)
                },
                onBack = { if (interactive) onBack() else webMode = false }
            )
        }

        // ── Controls overlay (modern, MX-style layout) ────────────────────
        if (streamUrl != null && state !is PlayerState.Error) {
            val hasTracks = remember(tracksTick) {
                val g = exoPlayer.currentTracks.groups
                g.count { it.type == C.TRACK_TYPE_AUDIO } > 1 || g.any { it.type == C.TRACK_TYPE_TEXT } ||
                    g.any { it.type == C.TRACK_TYPE_VIDEO && it.length > 1 }
            }
            val playing = state is PlayerState.Playing || state is PlayerState.Buffering
            AnimatedVisibility(
                visible  = controlsVisible,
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
                    // Top bar: back, title, tracks, lock
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
                            .let { if (!isFullscreen) it.systemBarsPadding() else it }
                            .displayCutoutPadding()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "بازگشت",
                            visualSize = 34.dp, iconSize = 18.dp,
                            level = GlassLevel.Subtle,
                            modifier = Modifier.alpha(0.85f),
                            onClick = { if (isFullscreen) isFullscreen = false else onBack() }
                        )
                        Text(
                            title, color = CinemaText,
                            style    = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                        if (hasTracks) {
                            GlassIconButton(
                                icon = Icons.Rounded.Subtitles,
                                contentDescription = "صدا و زیرنویس",
                                visualSize = 34.dp, iconSize = 18.dp,
                                level = GlassLevel.Subtle,
                                modifier = Modifier.alpha(0.85f),
                                onClick = { showTracksMenu = true }
                            )
                        }
                        GlassIconButton(
                            icon = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (isLocked) "باز کردن قفل" else "قفل کنترل‌ها",
                            visualSize = 34.dp, iconSize = 18.dp,
                            level = GlassLevel.Subtle,
                            modifier = Modifier.alpha(0.85f),
                            selected = isLocked,
                            onClick = {
                                isLocked = !isLocked
                                gestureHint = GestureHint(
                                    if (isLocked) "قفل شد" else "باز شد",
                                    if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen
                                )
                            }
                        )
                    }

                    // Center: rewind / play-pause / forward
                    if (!isLocked) {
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
                    }

                    // Bottom: time + seek bar, then quick actions
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .let { if (!isFullscreen) it.systemBarsPadding() else it }
                            .displayCutoutPadding()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                formatTime(if (isSeeking) (seekPosition * duration).toLong() else position),
                                color = CinemaText, style = MaterialTheme.typography.labelMedium
                            )
                            if (duration > 0) {
                                Slider(
                                    value = if (isSeeking) seekPosition
                                            else (position.toFloat() / duration).coerceIn(0f, 1f),
                                    onValueChange = { v ->
                                        isSeeking    = true
                                        seekPosition = v
                                        controlsVisible = true
                                    },
                                    onValueChangeFinished = {
                                        exoPlayer.seekTo((seekPosition * duration).toLong())
                                        isSeeking = false
                                        showControls()
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor         = Color.White,
                                        activeTrackColor   = CinemaPrimaryLight,
                                        inactiveTrackColor = Color(0x44FFFFFF),
                                        activeTickColor    = Color.Transparent,
                                        inactiveTickColor  = Color.Transparent
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress   = { bufferPct },
                                    modifier   = Modifier.weight(1f).height(4.dp),
                                    color      = CinemaPrimary,
                                    trackColor = Color(0x44FFFFFF)
                                )
                            }
                            Text(
                                if (showRemaining) "-" + formatTime((duration - position).coerceAtLeast(0L))
                                else formatTime(duration),
                                color = CinemaMuted, style = MaterialTheme.typography.labelMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayerPill(
                                icon = Icons.Rounded.AspectRatio,
                                label = listOf("متناسب", "پر کردن", "بزرگنمایی")[resizeIdx],
                                onClick = {
                                    resizeIdx = (resizeIdx + 1) % 3
                                    gestureHint = GestureHint(
                                        listOf("متناسب", "پر کردن", "بزرگنمایی")[resizeIdx], Icons.Rounded.AspectRatio
                                    )
                                    showControls()
                                }
                            )
                            Spacer(Modifier.weight(1f))
                            PlayerPill(
                                icon = Icons.Rounded.Speed,
                                label = "${currentSpeed}×",
                                highlighted = currentSpeed != 1.0f,
                                onClick = { showSpeedMenu = true }
                            )
                            PlayerPill(
                                icon = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                label = if (isFullscreen) "عمودی" else "افقی",
                                onClick = { isFullscreen = !isFullscreen }
                            )
                        }
                    }
                }
            }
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
    onSubtitle: (String) -> Unit,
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
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val req = request ?: return true
                            if (!req.isForMainFrame) return false          // never block iframes (captcha / player)
                            val u = req.url
                            if (u.scheme != "http" && u.scheme != "https") return true   // intent:, market: …
                            // Server 2 hops across several hosts: only block unknown hosts on the normal path.
                            return if (interactive) false else !Server2.isAllowedUrl(u.toString())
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
                    wv.loadUrl(url)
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
