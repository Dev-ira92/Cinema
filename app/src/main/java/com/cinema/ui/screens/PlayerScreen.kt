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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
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

private data class GestureHint(
    val text: String,
    val icon: ImageVector? = null
)

// ── Helpers ───────────────────────────────────────────────────────────────────

private data class ExtPlayer(val pkg: String, val label: String)

private val EXT_PLAYERS = listOf(
    ExtPlayer("com.mxtech.videoplayer.ad",  "MX Player"),
    ExtPlayer("com.mxtech.videoplayer.pro", "MX Player Pro"),
    ExtPlayer("org.videolan.vlc",           "VLC"),
    ExtPlayer("com.kmplayer",               "KMPlayer"),
    ExtPlayer("com.kmplayer.pro",           "KMPlayer Pro"),
)

private fun Context.installedExtPlayer(): ExtPlayer? =
    EXT_PLAYERS.firstOrNull { p ->
        runCatching { packageManager.getPackageInfo(p.pkg, 0); true }.getOrElse { false }
    }

private fun Context.openInExtPlayer(url: String, title: String, pkg: String): Boolean =
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(url), "video/*")
            setPackage(pkg)
            putExtra("title", title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        true
    }.getOrElse { false }

private fun Context.openWithChooser(url: String): Boolean =
    runCatching {
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse(url), "video/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }, "باز کردن با"
            )
        )
        true
    }.getOrElse { false }

private fun Context.enqueueDownload(url: String, fileName: String) {
    val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    dm.enqueue(
        DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(fileName)
            setDescription("در حال دانلود…")
            setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )
            setDestinationInExternalPublicDir(
                Environment.DIRECTORY_MOVIES, "$fileName.mp4"
            )
            addRequestHeader("User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
        }
    )
}

private fun isStreamUrl(url: String): Boolean {
    val l = url.lowercase()
    return l.contains(".m3u8") || l.contains(".mp4") ||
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

private class JsBridge(private val onUrl: (String) -> Unit) {
    @JavascriptInterface
    fun postUrl(url: String) { onUrl(url) }
}

private val INTERCEPT_JS = """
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

@SuppressLint("SetJavaScriptEnabled")
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    url   : String,
    title : String,
    onBack: () -> Unit
) {
    val context   = LocalContext.current
    val activity  = remember(context) { context.findActivity() }
    val safeUrl   = remember(url) { url.takeIf { Server2.isAllowedUrl(it) } }
    val extPlayer = remember { context.installedExtPlayer() }
    val scope     = rememberCoroutineScope()

    // Settings
    val gestureSeek   = remember { AppPrefs.gestureSeek(context) }
    val seekSec       = remember { AppPrefs.seekSeconds(context) }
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
    var isFullscreen    by remember { mutableStateOf(false) }
    var isLocked        by remember { mutableStateOf(false) }
    var showSpeedMenu   by remember { mutableStateOf(false) }
    var currentSpeed    by remember { mutableFloatStateOf(defaultSpeed) }

    // Gesture feedback
    var gestureHint by remember { mutableStateOf<GestureHint?>(null) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
            setPlaybackParameters(PlaybackParameters(defaultSpeed))
        }
    }

    val webView = remember { mutableStateOf<WebView?>(null) }

    // Auto-hide controls
    fun resetHideTimer() {
        scope.launch {
            delay(3500)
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
    fun startPlayback(sUrl: String) {
        if (streamUrl != null) return
        streamUrl = sUrl
        state     = PlayerState.Buffering

        val dataSourceFactory = OkHttpDataSource.Factory(
            OkHttpClient.Builder().addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("Referer", "https://${Server2.HOST}")
                        .header("Origin",  "https://${Server2.HOST}")
                        .header("User-Agent",
                            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
                        .build()
                )
            }.build()
        )

        val mediaItem = ExoMediaItem.Builder()
            .setUri(Uri.parse(sUrl))
            .apply { if (sUrl.contains(".m3u8")) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .build()

        if (sUrl.contains(".m3u8")) {
            exoPlayer.setMediaSource(
                HlsMediaSource.Factory(
                    DefaultDataSource.Factory(context, dataSourceFactory)
                ).createMediaSource(mediaItem)
            )
        } else {
            exoPlayer.setMediaItem(mediaItem)
        }
        exoPlayer.prepare()
        showControls()
    }

    fun retryExtract() {
        streamUrl  = null
        state      = PlayerState.Extracting
        extractTry++
        webView.value?.loadUrl(safeUrl ?: return)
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
                state = PlayerState.Error("پخش ممکن نشد: ${e.message ?: "خطا"}")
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
        if (safeUrl == null) { state = PlayerState.Error("آدرس پلیر معتبر نیست."); return@LaunchedEffect }
        delay(25_000)
        if (state == PlayerState.Extracting)
            state = PlayerState.Error("لینک ویدیو پیدا نشد.\nممکن است Cinezo این محتوا را پشتیبانی نکند.")
    }

    // ── Root ──────────────────────────────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {

        // ── Hidden WebView ────────────────────────────────────────────────
        if (safeUrl != null && streamUrl == null) {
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
                                        "−${seekSec}s", Icons.Default.FastRewind)
                                } else {
                                    exoPlayer.seekTo(
                                        (exoPlayer.currentPosition + seekSec * 1000L)
                                            .coerceAtMost(exoPlayer.duration.coerceAtLeast(0))
                                    )
                                    gestureHint = GestureHint(
                                        "+${seekSec}s", Icons.Default.FastForward)
                                }
                                showControls()
                            },
                            onTap = { showControls() }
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
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // ── Loading overlay ───────────────────────────────────────────────
        if (streamUrl == null && state !is PlayerState.Error) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CinemaBackground),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(color = CinemaPrimary)
                    Text("در حال پیدا کردن لینک ویدیو…",
                        color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // ── Buffering spinner روی ویدیو ───────────────────────────────────
        if (state is PlayerState.Buffering && streamUrl != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CinemaPrimary, strokeWidth = 3.dp)
            }
        }

        // ── Gesture hint ──────────────────────────────────────────────────
        gestureHint?.let { hint ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xBB000000))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hint.icon != null) {
                        Icon(hint.icon, null, tint = CinemaText,
                            modifier = Modifier.size(28.dp))
                    }
                    Text(hint.text, color = CinemaText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold)
                }
            }
        }

        // ── Speed menu ────────────────────────────────────────────────────
        if (showSpeedMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable { showSpeedMenu = false },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(CinemaCard)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("سرعت پخش", color = CinemaText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp))
                    AppPrefs.playbackSpeeds.forEach { sp ->
                        val selected = currentSpeed == sp.value
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) CinemaPrimary.copy(alpha = 0.15f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    currentSpeed = sp.value
                                    exoPlayer.setPlaybackParameters(
                                        PlaybackParameters(sp.value))
                                    showSpeedMenu = false
                                }
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                sp.label,
                                color = if (selected) CinemaPrimary else CinemaMuted,
                                fontWeight = if (selected) FontWeight.Bold
                                             else FontWeight.Normal,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }

        // ── Error overlay ─────────────────────────────────────────────────
        (state as? PlayerState.Error)?.let { err ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CinemaBackground.copy(alpha = 0.95f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier            = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(err.msg, color = CinemaText,
                        textAlign = TextAlign.Center,
                        style     = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerActionButton("تلاش مجدد", CinemaPrimary, CinemaOnPrimary) {
                            retryExtract()
                        }
                        if (safeUrl != null) {
                            PlayerActionButton("مرورگر", CinemaCard, CinemaText) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Custom controls overlay ───────────────────────────────────────
        if (streamUrl != null && state !is PlayerState.Error) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter   = fadeIn(),
                exit    = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0xCC000000),
                                0.3f to Color.Transparent,
                                0.7f to Color.Transparent,
                                1.0f to Color(0xCC000000)
                            )
                        )
                ) {
                    // ── Top bar ───────────────────────────────────────────
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
                            .let { if (!isFullscreen) it.systemBarsPadding() else it }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ControlBtn(onClick = {
                            if (isFullscreen) isFullscreen = false else onBack()
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگشت",
                                tint = CinemaText, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            title, color = CinemaText,
                            style    = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        // Lock
                        ControlBtn(onClick = {
                            isLocked = !isLocked
                            gestureHint = GestureHint(
                                if (isLocked) "قفل شد" else "باز شد",
                                if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen
                            )
                        }) {
                            Icon(
                                if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                "قفل", tint = CinemaText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        // Speed
                        ControlBtn(onClick = { showSpeedMenu = true }) {
                            Icon(Icons.Default.Speed, "سرعت",
                                tint = CinemaText, modifier = Modifier.size(20.dp))
                        }
                        // Fullscreen
                        ControlBtn(onClick = { isFullscreen = !isFullscreen }) {
                            Icon(
                                if (isFullscreen) Icons.Default.FullscreenExit
                                else Icons.Default.Fullscreen,
                                "تمام صفحه", tint = CinemaText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // ── Center play/pause + seek ──────────────────────────
                    if (!isLocked) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(32.dp),
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            ControlBtn(size = 52.dp, onClick = {
                                exoPlayer.seekTo(
                                    (exoPlayer.currentPosition - seekSec * 1000L)
                                        .coerceAtLeast(0)
                                )
                                gestureHint = GestureHint("−${seekSec}s",
                                    Icons.Default.FastRewind)
                            }) {
                                Icon(Icons.Default.FastRewind, "عقب",
                                    tint = CinemaText, modifier = Modifier.size(28.dp))
                            }

                            ControlBtn(size = 64.dp, onClick = {
                                if (exoPlayer.isPlaying) exoPlayer.pause()
                                else exoPlayer.play()
                            }) {
                                Icon(
                                    if (state is PlayerState.Playing || state is PlayerState.Buffering)
                                        Icons.Default.Pause else Icons.Default.PlayArrow,
                                    "پخش/توقف",
                                    tint = CinemaText, modifier = Modifier.size(36.dp)
                                )
                            }

                            ControlBtn(size = 52.dp, onClick = {
                                exoPlayer.seekTo(
                                    (exoPlayer.currentPosition + seekSec * 1000L)
                                        .coerceAtMost(duration)
                                )
                                gestureHint = GestureHint("+${seekSec}s",
                                    Icons.Default.FastForward)
                            }) {
                                Icon(Icons.Default.FastForward, "جلو",
                                    tint = CinemaText, modifier = Modifier.size(28.dp))
                            }
                        }
                    }

                    // ── Bottom bar ────────────────────────────────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .let { if (!isFullscreen) it.systemBarsPadding() else it }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Time + speed label
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${formatTime(position)} / ${formatTime(duration)}",
                                color = CinemaText,
                                style = MaterialTheme.typography.labelSmall
                            )
                            if (currentSpeed != 1.0f) {
                                Text(
                                    "${currentSpeed}×",
                                    color = CinemaPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Seek bar
                        if (duration > 0) {
                            Slider(
                                value = if (isSeeking) seekPosition
                                        else (position.toFloat() / duration).coerceIn(0f, 1f),
                                onValueChange = { v ->
                                    isSeeking    = true
                                    seekPosition = v
                                },
                                onValueChangeFinished = {
                                    exoPlayer.seekTo((seekPosition * duration).toLong())
                                    isSeeking = false
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor            = CinemaPrimary,
                                    activeTrackColor      = CinemaPrimary,
                                    inactiveTrackColor    = CinemaCard,
                                    activeTickColor       = Color.Transparent,
                                    inactiveTickColor     = Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(
                                progress   = { bufferPct },
                                modifier   = Modifier.fillMaxWidth().height(4.dp),
                                color      = CinemaPrimary,
                                trackColor = CinemaCard
                            )
                        }

                        // Action buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            streamUrl?.let { sUrl ->
                                SmallCtrlBtn(Icons.Default.Download, "دانلود") {
                                    context.enqueueDownload(sUrl, title)
                                }
                                SmallCtrlBtn(Icons.Default.ContentCopy, "کپی لینک") {
                                    val cm = context.getSystemService(
                                        Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(
                                        ClipData.newPlainText("stream_url", sUrl))
                                }
                            }
                            if (extPlayer != null) {
                                SmallCtrlBtn(Icons.Default.PlayArrow, extPlayer.label) {
                                    val vid = streamUrl ?: safeUrl ?: return@SmallCtrlBtn
                                    if (!context.openInExtPlayer(vid, title, extPlayer.pkg))
                                        context.openWithChooser(vid)
                                }
                            }
                            if (safeUrl != null) {
                                SmallCtrlBtn(Icons.AutoMirrored.Filled.OpenInNew, "مرورگر") {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Extracting top bar (قبل از پیدا شدن stream) ──────────────────
        if (streamUrl == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CinemaBackground)
                    .systemBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ControlBtn(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگشت",
                            tint = CinemaText, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("در حال پخش", color = CinemaPrimary,
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold))
                        Text(title, color = CinemaText,
                            style    = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    ControlBtn(onClick = { retryExtract() }) {
                        Icon(Icons.Default.Refresh, "تلاش مجدد",
                            tint = CinemaText, modifier = Modifier.size(20.dp))
                    }
                    if (safeUrl != null) {
                        ControlBtn(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                                )
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, "مرورگر",
                                tint = CinemaText, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                if (state is PlayerState.Extracting) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier    = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color       = CinemaPrimary
                        )
                        Text("در حال استخراج لینک ویدیو…", color = CinemaHint,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

// ── UI helpers ────────────────────────────────────────────────────────────────

@Composable
private fun ControlBtn(
    size   : androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0x66000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun SmallCtrlBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x88000000))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, null, tint = CinemaText, modifier = Modifier.size(14.dp))
        Text(label, color = CinemaText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PlayerActionButton(
    label          : String,
    containerColor : Color,
    contentColor   : Color,
    onClick        : () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = contentColor,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium)
    }
}
