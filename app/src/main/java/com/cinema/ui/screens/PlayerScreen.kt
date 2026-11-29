package com.cinema.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    url: String,
    title: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val safeUrl = remember(url) { url.takeIf { Server2.isAllowedUrl(it) } }

    var loading by remember { mutableStateOf(safeUrl != null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Starting…") }
    var slow by remember { mutableStateOf(false) }
    val problems = remember { mutableStateListOf<String>() }
    var dnsFailures by remember { mutableStateOf(0) }
    var relaxedSsl by remember { mutableStateOf(false) }

    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val webViewHolder = remember { arrayOfNulls<WebView>(1) }

    fun exitFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
    }

    // Load directly — cinezo's embed page handles its own auth internally
    fun loadPlayer(wv: WebView) {
        val u = safeUrl ?: return
        wv.loadUrl(u)
    }

    fun addProblem(text: String) {
        if (text !in problems) {
            problems.add(text)
            if (problems.size > 4) problems.removeAt(0)
        }
    }

    fun reload() {
        error = null
        loading = true
        slow = false
        status = "Reloading…"
        problems.clear()
        dnsFailures = 0
        webViewHolder[0]?.let { loadPlayer(it) }
    }

    LaunchedEffect(safeUrl) {
        if (safeUrl == null) {
            loading = false
            error = "Invalid player URL."
        } else {
            delay(20_000)
            if (loading) slow = true
        }
    }

    BackHandler(enabled = fullscreenView != null) { exitFullscreen() }

    DisposableEffect(activity) {
        val owner = activity as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewHolder[0]?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewHolder[0]?.onResume()
                else -> Unit
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }

    val isFullscreen = fullscreenView != null
    DisposableEffect(isFullscreen) {
        val act = activity
        if (isFullscreen && act != null) {
            act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (isFullscreen && act != null) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BarButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = CinemaText,
                        modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NOW PLAYING",
                        color = CinemaPrimary,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = title,
                        color = CinemaText,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BarButton(onClick = { reload() }) {
                    Icon(Icons.Default.Refresh, "Reload", tint = CinemaText,
                        modifier = Modifier.size(20.dp))
                }
                BarButton(
                    onClick = {
                        if (safeUrl != null) {
                            try {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
                                )
                            } catch (_: ActivityNotFoundException) {
                                status = "No browser app found."
                            }
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, "Open in browser", tint = CinemaText,
                        modifier = Modifier.size(20.dp))
                }
            }

            Text(
                text = if (slow && loading)
                    "Still loading… the player may be unreachable from this network. $status"
                else
                    status,
                color = CinemaHint,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
            problems.forEach { line ->
                Text(
                    text = line,
                    color = CinemaRed,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp)
                )
            }
            if (dnsFailures > 0) {
                Text(
                    text = "$dnsFailures hosts could not be resolved (usually ad domains)",
                    color = CinemaHint,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp)
                )
            }
            if (!relaxedSsl && problems.any { it.startsWith("SSL") }) {
                TextButton(
                    onClick = { relaxedSsl = true; reload() },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text("Retry with relaxed SSL for third-party hosts", color = CinemaPrimary)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (safeUrl != null) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                setBackgroundColor(0xFF000000.toInt())

                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    mediaPlaybackRequiresUserGesture = false
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    javaScriptCanOpenWindowsAutomatically = false
                                    setSupportMultipleWindows(true)
                                    databaseEnabled = true
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                }

                                makeBrowserLike()

                                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                                    WebViewCompat.addDocumentStartJavaScript(
                                        this, QUIET_CONSOLE_JS, setOf("*")
                                    )
                                }

                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        if (error == null) status = "Loading $newProgress%"
                                        if (newProgress >= 90) loading = false
                                    }

                                    override fun onShowCustomView(
                                        view: View?,
                                        callback: WebChromeClient.CustomViewCallback?
                                    ) {
                                        if (view == null) { callback?.onCustomViewHidden(); return }
                                        fullscreenCallback = callback
                                        fullscreenView = view
                                    }

                                    override fun onHideCustomView() {
                                        fullscreenCallback = null
                                        fullscreenView = null
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?
                                    ): Boolean {
                                        status = "Popup blocked"
                                        return false
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView?, pageUrl: String?, favicon: Bitmap?
                                    ) {
                                        loading = true
                                        error = null
                                        status = "Opening player…"
                                        problems.clear()
                                        dnsFailures = 0
                                    }

                                    override fun onPageFinished(view: WebView?, pageUrl: String?) {
                                        loading = false
                                        CookieManager.getInstance().flush()
                                        if (error == null) status = "Player ready"
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        err: WebResourceError?
                                    ) {
                                        val detail = "${err?.errorCode}: ${err?.description}"
                                        if (request?.isForMainFrame == true) {
                                            loading = false
                                            error = "Unable to load the player ($detail)."
                                            status = "Error $detail"
                                        } else {
                                            if (err?.errorCode == WebViewClient.ERROR_HOST_LOOKUP) {
                                                dnsFailures++
                                            } else {
                                                addProblem("Resource error $detail (${request?.url?.host})")
                                            }
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?
                                    ) {
                                        // Only surface main-frame HTTP errors — sub-resource
                                        // failures (Cinezo's internal source probes) are
                                        // expected and not actionable by the user.
                                        if (request?.isForMainFrame != true) return
                                        val code = errorResponse?.statusCode ?: return
                                        addProblem("HTTP $code from ${request.url?.host}")
                                    }

                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: SslErrorHandler?,
                                        sslError: SslError?
                                    ) {
                                        val host = runCatching {
                                            Uri.parse(sslError?.url.orEmpty()).host
                                        }.getOrNull().orEmpty()
                                        val kind = sslErrorName(sslError?.primaryError)
                                        val issuer = sslError?.certificate?.issuedBy?.cName.orEmpty()

                                        if (host == Server2.HOST) {
                                            handler?.cancel()
                                            loading = false
                                            error = "Secure connection to the player failed ($kind)."
                                            status = "SSL error: $kind"
                                            addProblem("SSL $kind for $host (issuer: $issuer)")
                                        } else if (relaxedSsl) {
                                            addProblem("SSL $kind for $host (allowed, issuer: $issuer)")
                                            handler?.proceed()
                                        } else {
                                            handler?.cancel()
                                            addProblem("SSL $kind for $host (issuer: $issuer)")
                                        }
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val scheme = request?.url?.scheme
                                        val ok = scheme == "https" || scheme == "http" ||
                                            scheme == "about" || scheme == "blob" || scheme == "data"
                                        if (!ok) status = "Blocked redirect: ${request?.url}"
                                        return !ok
                                    }
                                }

                                webViewHolder[0] = this
                                loadPlayer(this)
                            }
                        },
                        onRelease = { webView ->
                            webViewHolder[0] = null
                            webView.stopLoading()
                            webView.loadUrl("about:blank")
                            webView.destroy()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (loading && error == null) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = CinemaPrimary)
                        Text("Preparing your movie…", color = CinemaMuted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }

                error?.let { message ->
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(message, color = CinemaRed, textAlign = TextAlign.Center)
                        Button(
                            onClick = { reload() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaPrimary,
                                contentColor = CinemaOnPrimary
                            )
                        ) { Text("Try again", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }

        fullscreenView?.let { view ->
            key(view) {
                AndroidView(
                    factory = {
                        (view.parent as? ViewGroup)?.removeView(view)
                        view
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
            }
        }
    }
}

private fun sslErrorName(code: Int?): String = when (code) {
    SslError.SSL_NOTYETVALID  -> "NOT_YET_VALID"
    SslError.SSL_EXPIRED      -> "EXPIRED"
    SslError.SSL_IDMISMATCH   -> "HOST_MISMATCH"
    SslError.SSL_UNTRUSTED    -> "UNTRUSTED"
    SslError.SSL_DATE_INVALID -> "DATE_INVALID"
    SslError.SSL_INVALID      -> "INVALID"
    else                      -> "UNKNOWN($code)"
}

private const val QUIET_CONSOLE_JS =
    "(function(){try{var n=function(){};" +
    "['log','info','warn','error','debug','table','dir','dirxml','trace','clear'," +
    "'group','groupEnd','groupCollapsed','count','time','timeEnd'].forEach(function(k){" +
    "try{console[k]=n}catch(e){}});}catch(e){}})();"

@Composable
private fun BarButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(CinemaCard)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

private fun WebView.makeBrowserLike() {
    settings.userAgentString = WebSettings.getDefaultUserAgent(context)
        .replace("; wv", "")
        .replace(" Version/4.0", "")
        .replace(Regex(" Build/[^;)]+"), "")
    if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
        WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
