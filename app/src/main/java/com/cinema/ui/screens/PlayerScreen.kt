package com.cinema.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Environment
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.cinema.data.api.Server2
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaElevated
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.delay

// ── External players ──────────────────────────────────────────────────────────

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
            addRequestHeader(
                "User-Agent", "Mozilla/5.0 (Linux; Android 14) Cinema/1.0"
            )
        }
    )
}

private fun isDirectVideo(url: String): Boolean {
    val l = url.lowercase()
    return l.contains(".m3u8") || l.contains(".mp4") ||
        l.contains(".mkv")  || l.contains(".ts?")  ||
        l.contains("/manifest") || l.contains("/playlist")
}

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

// ── PlayerScreen ──────────────────────────────────────────────────────────────

@SuppressLint("SetJavaScriptEnabled")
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

    var loading             by remember { mutableStateOf(safeUrl != null) }
    var error               by remember { mutableStateOf<String?>(null) }
    var status              by remember { mutableStateOf("در حال شروع…") }
    var slow                by remember { mutableStateOf(false) }
    val problems            = remember { mutableStateListOf<String>() }
    var interceptedVideoUrl by remember { mutableStateOf<String?>(null) }
    var fullscreenView      by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback  by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // WebView instance kept outside AndroidView for lifecycle control
    val webView = remember {
        mutableStateOf<WebView?>(null)
    }

    fun reload() {
        error = null; loading = true; slow = false
        problems.clear(); interceptedVideoUrl = null
        status = "در حال بارگذاری مجدد…"
        webView.value?.loadUrl(safeUrl ?: return)
    }

    fun tryExt(videoUrl: String) {
        val pkg = extPlayer?.pkg
        val ok = if (pkg != null) context.openInExtPlayer(videoUrl, title, pkg)
                 else context.openWithChooser(videoUrl)
        if (!ok) status = "پلیر خارجی پیدا نشد."
    }

    LaunchedEffect(safeUrl) {
        if (safeUrl == null) { loading = false; error = "آدرس پلیر معتبر نیست." }
        else { delay(18_000); if (loading) slow = true }
    }

    BackHandler(enabled = fullscreenView != null) {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null; fullscreenView = null
    }

    // Lifecycle pause/resume
    DisposableEffect(Unit) {
        val owner = activity as? LifecycleOwner
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE  -> webView.value?.onPause()
                Lifecycle.Event.ON_RESUME -> webView.value?.onResume()
                else -> Unit
            }
        }
        owner?.lifecycle?.addObserver(obs)
        onDispose {
            owner?.lifecycle?.removeObserver(obs)
            webView.value?.let {
                it.stopLoading()
                it.loadUrl("about:blank")
                it.destroy()
            }
            webView.value = null
        }
    }

    // Fullscreen orientation
    val isFs = fullscreenView != null
    DisposableEffect(isFs) {
        val act = activity
        if (isFs && act != null) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            WindowCompat.getInsetsController(act.window, act.window.decorView).apply {
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (isFs && act != null) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {

            // ── Top bar ───────────────────────────────────────────────────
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
                            letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold))
                    Text(title, color = CinemaText,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BarBtn(onClick = { reload() }) {
                    Icon(Icons.Default.Refresh, "بارگذاری مجدد",
                        tint = CinemaText, modifier = Modifier.size(20.dp))
                }
                BarBtn(onClick = {
                    safeUrl?.let {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(it))
                            )
                        }
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, "مرورگر",
                        tint = CinemaText, modifier = Modifier.size(20.dp))
                }
            }

            // ── Status ────────────────────────────────────────────────────
            if (slow && loading) {
                Text(
                    "بارگذاری طولانی است — ممکن است به VPN نیاز باشد.",
                    color = CinemaHint,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            } else {
                Text(
                    status,
                    color = CinemaHint,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }

            problems.forEach { line ->
                Text(line, color = CinemaRed,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp))
            }

            // ── Action bar (intercepted video OR always-visible buttons) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CinemaElevated)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                // External player button
                if (extPlayer != null && safeUrl != null) {
                    ActionBtn(
                        icon  = Icons.Default.PlayArrow,
                        label = extPlayer.label
                    ) {
                        val vid = interceptedVideoUrl ?: safeUrl
                        context.openInExtPlayer(vid, title, extPlayer.pkg)
                    }
                }

                // Download button — only when we have a direct video link
                interceptedVideoUrl?.let { vid ->
                    ActionBtn(
                        icon  = Icons.Default.Download,
                        label = "دانلود"
                    ) {
                        context.enqueueDownload(vid, title)
                        status = "دانلود شروع شد."
                    }
                }

                Spacer(Modifier.weight(1f))

                // Browser shortcut
                if (safeUrl != null) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null,
                            tint = CinemaHint, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مرورگر", color = CinemaHint,
                            style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // ── WebView ───────────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (safeUrl != null) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).also { wv ->

                                // ★ Hardware acceleration — مهم‌ترین تنظیم برای ویدیو
                                wv.setLayerType(View.LAYER_TYPE_HARDWARE, null)

                                wv.setBackgroundColor(0xFF000000.toInt())

                                wv.settings.apply {
                                    javaScriptEnabled                = true
                                    domStorageEnabled                = true
                                    mediaPlaybackRequiresUserGesture = false
                                    allowFileAccess                  = false
                                    allowContentAccess               = false
                                    mixedContentMode =
                                        WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    javaScriptCanOpenWindowsAutomatically = false
                                    setSupportMultipleWindows(true)
                                    databaseEnabled      = true
                                    useWideViewPort      = true
                                    loadWithOverviewMode = true
                                    // ★ Cache برای سرعت بیشتر
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                }

                                wv.makeBrowserLike()

                                if (WebViewFeature.isFeatureSupported(
                                        WebViewFeature.DOCUMENT_START_SCRIPT)) {
                                    WebViewCompat.addDocumentStartJavaScript(
                                        wv, QUIET_JS, setOf("*"))
                                }

                                CookieManager.getInstance().apply {
                                    setAcceptCookie(true)
                                    setAcceptThirdPartyCookies(wv, true)
                                }

                                wv.webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(
                                        view: WebView?, p: Int) {
                                        if (error == null) status = "بارگذاری $p%"
                                        if (p >= 90) loading = false
                                    }

                                    override fun onShowCustomView(
                                        view: View?,
                                        cb: WebChromeClient.CustomViewCallback?) {
                                        if (view == null) { cb?.onCustomViewHidden(); return }
                                        fullscreenCallback = cb
                                        fullscreenView     = view
                                    }

                                    override fun onHideCustomView() {
                                        fullscreenCallback = null
                                        fullscreenView     = null
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?, isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?): Boolean = false
                                }

                                wv.webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView?, u: String?, fav: Bitmap?) {
                                        loading = true; error = null
                                        problems.clear()
                                        status = "در حال باز کردن پخش کننده…"
                                    }

                                    override fun onPageFinished(
                                        view: WebView?, u: String?) {
                                        loading = false
                                        CookieManager.getInstance().flush()
                                        if (error == null) status = "پخش کننده آماده است"
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        err: WebResourceError?) {
                                        if (request?.isForMainFrame == true) {
                                            loading = false
                                            error  = "بارگذاری پخش کننده ممکن نشد."
                                            status = "خطا: ${err?.description}"
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        resp: WebResourceResponse?) {
                                        // فقط main-frame خطا نشون بده
                                        if (request?.isForMainFrame != true) return
                                        val code = resp?.statusCode ?: return
                                        val msg = "HTTP $code از ${request.url?.host}"
                                        if (msg !in problems) problems.add(msg)
                                    }

                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: SslErrorHandler?,
                                        e: SslError?) {
                                        // SSL خطا — cancel کن
                                        handler?.cancel()
                                        if (e?.url?.contains(Server2.HOST) == true) {
                                            loading = false
                                            error = "خطای SSL در اتصال به پخش کننده."
                                        }
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?): Boolean {
                                        val reqUrl = request?.url?.toString() ?: return true
                                        val scheme = request.url?.scheme

                                        if (isDirectVideo(reqUrl)) {
                                            interceptedVideoUrl = reqUrl
                                            status = "لینک ویدیو یافت شد"
                                            return true
                                        }

                                        return when (scheme) {
                                            "https", "http",
                                            "about", "blob", "data" -> false
                                            else -> {
                                                status = "ریدایرکت مسدود شد"
                                                true
                                            }
                                        }
                                    }
                                }

                                webView.value = wv
                                wv.loadUrl(safeUrl)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Loading overlay
                if (loading && error == null) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = CinemaPrimary)
                        Text("در حال آماده‌سازی…", color = CinemaMuted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }

                // Error overlay
                error?.let { msg ->
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(msg, color = CinemaRed, textAlign = TextAlign.Center)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { reload() },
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
            }
        }

        // Fullscreen overlay
        fullscreenView?.let { fsView ->
            key(fsView) {
                AndroidView(
                    factory = {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        fsView
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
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

// ── WebView helpers ───────────────────────────────────────────────────────────

private fun WebView.makeBrowserLike() {
    settings.userAgentString = WebSettings.getDefaultUserAgent(context)
        .replace("; wv", "")
        .replace(" Version/4.0", "")
        .replace(Regex(" Build/[^;)]+"), "")
    if (WebViewFeature.isFeatureSupported(
            WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
        WebSettingsCompat.setRequestedWithHeaderOriginAllowList(
            settings, emptySet())
    }
}

private const val QUIET_JS =
    "(function(){try{var n=function(){};" +
    "['log','info','warn','error','debug'].forEach(function(k){" +
    "try{console[k]=n}catch(e){}});}" +
    "catch(e){}})();"
