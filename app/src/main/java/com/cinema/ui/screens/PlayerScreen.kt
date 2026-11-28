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
import android.webkit.ConsoleMessage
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.cinema.data.makeBrowserLike
import com.cinema.data.api.EmbedProviders
import com.cinema.data.api.VidApiPlayer
import com.cinema.ui.theme.CinemaHint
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

    val safeUrl = remember(url) { url.takeIf { isAllowedPlayerUrl(it) } }

    var loading by remember { mutableStateOf(safeUrl != null) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf("Starting…") }
    var slow by remember { mutableStateOf(false) }
    var consoleLine by remember { mutableStateOf("") }

    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Plain holder (not state): only used from callbacks.
    val webViewHolder = remember { arrayOfNulls<WebView>(1) }

    fun exitFullscreen() {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenCallback = null
        fullscreenView = null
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

    // Pause the page (and its audio) when the app goes to background.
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

    // Landscape + hidden system bars while the page is in fullscreen.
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
            .background(Color.Black)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = CinemaText
                    )
                }
                Text(
                    text = title,
                    color = CinemaText,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        error = null
                        loading = true
                        slow = false
                        status = "Reloading…"
                        webViewHolder[0]?.reload()
                    }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = CinemaText)
                }
                IconButton(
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
                    Icon(
                        Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open in browser",
                        tint = CinemaText
                    )
                }
            }

            // Diagnostics line: tells us WHY a black screen happens.
            Text(
                text = if (slow && loading) {
                    "Still loading… the player site may be unreachable from this network. $status"
                } else {
                    status
                },
                color = CinemaHint,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
            if (consoleLine.isNotEmpty()) {
                Text(
                    text = consoleLine,
                    color = CinemaHint,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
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
                                    // true so that onCreateWindow is called and we can block ad popups
                                    // (with false, a popup would replace the player page itself).
                                    setSupportMultipleWindows(true)
                                    databaseEnabled = true
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                }

                                // Clean Chrome UA + no X-Requested-With header (needed for captchas).
                                makeBrowserLike()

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
                                        if (view == null) {
                                            callback?.onCustomViewHidden()
                                            return
                                        }
                                        fullscreenCallback = callback
                                        fullscreenView = view
                                    }

                                    override fun onHideCustomView() {
                                        fullscreenCallback = null
                                        fullscreenView = null
                                    }

                                    // Block popup ads without letting them replace the player page.
                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?
                                    ): Boolean {
                                        status = "Popup blocked"
                                        return false
                                    }

                                    override fun onConsoleMessage(message: ConsoleMessage?): Boolean {
                                        val m = message ?: return true
                                        if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                            consoleLine = "JS: ${m.message()}"
                                        }
                                        return true
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView?,
                                        pageUrl: String?,
                                        favicon: Bitmap?
                                    ) {
                                        loading = true
                                        error = null
                                        status = "Opening ${Uri.parse(pageUrl ?: "").host.orEmpty()}…"
                                    }

                                    override fun onPageFinished(view: WebView?, pageUrl: String?) {
                                        loading = false
                                        CookieManager.getInstance().flush()
                                        if (error == null) {
                                            status = "Loaded ${Uri.parse(pageUrl ?: "").host.orEmpty()}"
                                        }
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
                                            status = "Resource error $detail (${request?.url?.host})"
                                        }
                                    }

                                    override fun onReceivedHttpError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        errorResponse: WebResourceResponse?
                                    ) {
                                        val code = errorResponse?.statusCode ?: return
                                        status = "HTTP $code from ${request?.url?.host}${request?.url?.path.orEmpty()}"
                                    }

                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: SslErrorHandler?,
                                        sslError: SslError?
                                    ) {
                                        handler?.cancel()
                                        loading = false
                                        error = "Secure connection failed (SSL ${sslError?.primaryError})."
                                        status = "SSL error ${sslError?.primaryError}"
                                    }

                                    // Only block exotic schemes (intent:, market:, ...). about:, blob:
                                    // and data: are used internally by captcha / player iframes.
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
                                loadUrl(safeUrl)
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
                    CircularProgressIndicator(
                        color = CinemaPrimary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                error?.let { message ->
                    Text(
                        text = message,
                        color = CinemaRed,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    )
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

/**
 * Only ever load https pages whose host is a known player: the fixed VidAPI
 * host, or one of the tmdb-embed-providers hosts.
 */
private fun isAllowedPlayerUrl(url: String): Boolean {
    val uri = Uri.parse(url)
    if (uri.scheme != "https") return false
    val host = uri.host ?: return false
    return host == VidApiPlayer.HOST || host in EmbedProviders.allHosts
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
