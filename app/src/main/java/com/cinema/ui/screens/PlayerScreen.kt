package com.cinema.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import com.cinema.data.api.Server2
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient

// ── State machine ─────────────────────────────────────────────────────────────

private sealed interface PlayerState {
    data object Extracting  : PlayerState   // WebView داره URL رو پیدا می‌کنه
    data object Buffering   : PlayerState   // ExoPlayer داره buffer می‌کنه
    data object Playing     : PlayerState   // در حال پخش
    data class  Error(val msg: String) : PlayerState
}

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

// ── JS Bridge — WebView → Compose ────────────────────────────────────────────

private class JsBridge(private val onUrl: (String) -> Unit) {
    @JavascriptInterface
    fun postUrl(url: String) { onUrl(url) }
}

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

    var state       by remember { mutableStateOf<PlayerState>(PlayerState.Extracting) }
    var streamUrl   by remember { mutableStateOf<String?>(null) }
    var referer     by remember { mutableStateOf("https://${Server2.HOST}") }
    var extractTry  by remember { mutableStateOf(0) }
    var bufferPct   by remember { mutableFloatStateOf(0f) }

    // ExoPlayer
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    // Hidden WebView for URL extraction
    val webView = remember { mutableStateOf<WebView?>(null) }

    // ── Stream URL received → start ExoPlayer ────────────────────────────
    fun startPlayback(sUrl: String, ref: String) {
        streamUrl = sUrl
        referer   = ref
        state     = PlayerState.Buffering

        val dataSourceFactory = OkHttpDataSource.Factory(
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    chain.proceed(
                        chain.request().newBuilder()
                            .header("Referer", ref)
                            .header("Origin", "https://${Server2.HOST}")
                            .header("User-Agent",
                                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Safari/537.36")
                            .build()
                    )
                }.build()
        )

        val mediaItem = ExoMediaItem.Builder()
            .setUri(Uri.parse(sUrl))
            .apply {
                if (sUrl.contains(".m3u8")) {
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                }
            }
            .build()

        if (sUrl.contains(".m3u8")) {
            val hlsSource = HlsMediaSource.Factory(
                DefaultDataSource.Factory(context, dataSourceFactory)
            ).createMediaSource(mediaItem)
            exoPlayer.setMediaSource(hlsSource)
        } else {
            exoPlayer.setMediaItem(mediaItem)
        }

        exoPlayer.prepare()
    }

    // ── Retry extraction ──────────────────────────────────────────────────
    fun retryExtract() {
        streamUrl = null
        state     = PlayerState.Extracting
        extractTry++
        webView.value?.loadUrl(safeUrl ?: return)
    }

    // ── ExoPlayer listener ────────────────────────────────────────────────
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(s: Int) {
                when (s) {
                    Player.STATE_BUFFERING -> {
                        state = PlayerState.Buffering
                        bufferPct = exoPlayer.bufferedPercentage / 100f
                    }
                    Player.STATE_READY    -> state = PlayerState.Playing
                    Player.STATE_ENDED    -> { /* میتونی onBack() بزنی */ }
                    else -> Unit
                }
            }
            override fun onIsLoadingChanged(isLoading: Boolean) {
                if (isLoading && state == PlayerState.Buffering)
                    bufferPct = exoPlayer.bufferedPercentage / 100f
            }
            override fun onPlayerError(e: PlaybackException) {
                state = PlayerState.Error(
                    "پخش ممکن نشد: ${e.message ?: "خطای ناشناخته"}"
                )
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // ── Fullscreen ────────────────────────────────────────────────────────
    var isFullscreen by remember { mutableStateOf(false) }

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

    // ── Timeout for extraction ────────────────────────────────────────────
    LaunchedEffect(extractTry) {
        if (safeUrl == null) {
            state = PlayerState.Error("آدرس پلیر معتبر نیست.")
            return@LaunchedEffect
        }
        delay(25_000)
        if (state == PlayerState.Extracting) {
            state = PlayerState.Error(
                "لینک ویدیو پیدا نشد.\n" +
                "سرورهای Cinezo ممکن است برای این محتوا در دسترس نباشند."
            )
        }
    }

    // ── UI ────────────────────────────────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {

        // ── Hidden WebView (URL extractor) ────────────────────────────────
        if (safeUrl != null && streamUrl == null) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).also { wv ->
                        wv.visibility = View.GONE
                        wv.setLayerType(View.LAYER_TYPE_SOFTWARE, null)

                        val bridge = JsBridge { foundUrl ->
                            if (isStreamUrl(foundUrl) && streamUrl == null) {
                                wv.post {
                                    startPlayback(foundUrl,
                                        "https://${Server2.HOST}")
                                }
                            }
                        }

                        wv.settings.apply {
                            javaScriptEnabled                = true
                            domStorageEnabled                = true
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode =
                                WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            userAgentString = WebSettings.getDefaultUserAgent(ctx)
                                .replace("; wv", "")
                                .replace(" Version/4.0", "")
                        }

                        wv.addJavascriptInterface(bridge, "Cinema")

                        wv.webChromeClient = object : WebChromeClient() {}

                        // JS injection — بعد از لود صفحه، video src رو پیدا می‌کنه
                        val interceptJs = """
                            (function() {
                                // روش ۱: XMLHttpRequest intercept
                                var origOpen = XMLHttpRequest.prototype.open;
                                XMLHttpRequest.prototype.open = function(m, url) {
                                    if (url && typeof url === 'string') {
                                        try { window.Cinema.postUrl(url); } catch(e) {}
                                    }
                                    return origOpen.apply(this, arguments);
                                };
                                // روش ۲: fetch intercept
                                var origFetch = window.fetch;
                                window.fetch = function(input) {
                                    var url = (typeof input === 'string') ? input
                                        : (input && input.url) ? input.url : '';
                                    if (url) {
                                        try { window.Cinema.postUrl(url); } catch(e) {}
                                    }
                                    return origFetch.apply(this, arguments);
                                };
                                // روش ۳: video element watch
                                function checkVideo() {
                                    var vids = document.querySelectorAll('video, source');
                                    vids.forEach(function(v) {
                                        var s = v.src || v.currentSrc || '';
                                        if (s && s.startsWith('http')) {
                                            try { window.Cinema.postUrl(s); } catch(e) {}
                                        }
                                    });
                                }
                                setInterval(checkVideo, 800);
                                // روش ۴: MutationObserver
                                var obs = new MutationObserver(function(muts) {
                                    muts.forEach(function(m) {
                                        m.addedNodes.forEach(function(n) {
                                            if (n.nodeName === 'VIDEO' || n.nodeName === 'SOURCE') {
                                                var s = n.src || n.currentSrc || '';
                                                if (s) {
                                                    try { window.Cinema.postUrl(s); } catch(e) {}
                                                }
                                            }
                                        });
                                    });
                                });
                                obs.observe(document.body || document.documentElement,
                                    { childList: true, subtree: true });
                            })();
                        """.trimIndent()

                        wv.webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, u: String?) {
                                view?.evaluateJavascript(interceptJs, null)
                            }
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val u = request?.url?.toString() ?: return false
                                if (isStreamUrl(u)) {
                                    if (streamUrl == null) startPlayback(u,
                                        "https://${Server2.HOST}")
                                    return true
                                }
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
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player             = exoPlayer
                        useController      = true
                        resizeMode         = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        setFullscreenButtonClickListener { isFullscreen = !isFullscreen }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // ── Top bar (همیشه نشون داده میشه) ───────────────────────────────
        if (!isFullscreen) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (streamUrl != null) Color(0xCC000000)
                        else CinemaBackground
                    )
                    .systemBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BarBtn(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "برگشت",
                            tint = CinemaText, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("در حال پخش", color = CinemaPrimary,
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.6.sp,
                                fontWeight    = FontWeight.Bold))
                        Text(title, color = CinemaText,
                            style    = MaterialTheme.typography.titleMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BarBtn(onClick = { retryExtract() }) {
                        Icon(Icons.Default.Refresh, "تلاش مجدد",
                            tint = CinemaText, modifier = Modifier.size(20.dp))
                    }
                    if (safeUrl != null) {
                        BarBtn(onClick = {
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

                // action bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    // دانلود — وقتی streamUrl داریم
                    streamUrl?.let { sUrl ->
                        ActionBtn(Icons.Default.Download, "دانلود") {
                            context.enqueueDownload(sUrl, title)
                        }
                    }

                    // پلیر خارجی
                    if (extPlayer != null) {
                        ActionBtn(Icons.Default.PlayArrow, extPlayer.label) {
                            val vid = streamUrl ?: safeUrl ?: return@ActionBtn
                            val ok = context.openInExtPlayer(vid, title, extPlayer.pkg)
                            if (!ok) context.openWithChooser(vid)
                        }
                    }

                    // کپی لینک مستقیم
                    streamUrl?.let { sUrl ->
                        TextButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                            cm.setPrimaryClip(
                                android.content.ClipData.newPlainText("stream", sUrl)
                            )
                        }) {
                            Text("کپی لینک", color = CinemaHint,
                                style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // ── Status / progress bar ─────────────────────────────────
                when (val s = state) {
                    is PlayerState.Extracting -> {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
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
                    is PlayerState.Buffering -> {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("در حال بارگذاری… ${(bufferPct * 100).toInt()}%",
                                color = CinemaHint,
                                style = MaterialTheme.typography.labelSmall)
                            LinearProgressIndicator(
                                progress    = { bufferPct },
                                modifier    = Modifier.fillMaxWidth(),
                                color       = CinemaPrimary,
                                trackColor  = CinemaCard
                            )
                        }
                    }
                    is PlayerState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(s.msg, color = CinemaRed, textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { retryExtract() },
                                    colors  = ButtonDefaults.buttonColors(
                                        containerColor = CinemaPrimary,
                                        contentColor   = CinemaOnPrimary)
                                ) { Text("تلاش مجدد", fontWeight = FontWeight.Bold) }

                                if (safeUrl != null) {
                                    Button(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW,
                                                        Uri.parse(safeUrl))
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CinemaCard,
                                            contentColor   = CinemaText)
                                    ) { Text("مرورگر", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                    is PlayerState.Playing -> { /* هیچی نشون نده */ }
                }
            }
        }

        // ── Loading overlay (وسط صفحه) ────────────────────────────────────
        if (state is PlayerState.Extracting || state is PlayerState.Buffering) {
            if (streamUrl == null) {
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
                        Text(
                            if (state is PlayerState.Extracting)
                                "در حال پیدا کردن لینک ویدیو…"
                            else "در حال بارگذاری…",
                            color = CinemaMuted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

// ── UI helpers ────────────────────────────────────────────────────────────────

@Composable
private fun BarBtn(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(CinemaCard)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun ActionBtn(icon: ImageVector, label: String, onClick: () -> Unit) {
    Button(
        onClick  = onClick,
        shape    = RoundedCornerShape(20.dp),
        colors   = ButtonDefaults.buttonColors(
            containerColor = CinemaPrimary,
            contentColor   = CinemaOnPrimary),
        modifier = Modifier.height(34.dp)
    ) {
        Icon(icon, null, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold)
    }
}
