package com.cinema.data

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.cinema.data.api.Server2
import com.cinema.ui.screens.INTERCEPT_JS
import com.cinema.ui.screens.JsBridge
import com.cinema.ui.screens.isStreamUrl
import com.cinema.ui.screens.isSubtitleUrl
import android.webkit.WebResourceResponse
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Finds the real video link of the main server without opening the player:
 * loads the embed page in an invisible WebView and waits for the first stream URL
 * (same detection the player uses).
 */
/** [subtitleUrls]: subtitle files (.vtt/.srt/.ass) the player requested while loading. */
data class ExtractResult(val streamUrl: String, val subtitleUrls: List<String>)

object StreamExtractor {

    @SuppressLint("SetJavaScriptEnabled")
    suspend fun extract(context: Context, pageUrl: String, timeoutMs: Long = 25_000): ExtractResult? =
        withContext(Dispatchers.Main) {
            if (!Server2.isAllowedUrl(pageUrl)) return@withContext null
            val found = CompletableDeferred<String>()
            val subs = java.util.Collections.synchronizedList(mutableListOf<String>())
            val wv = WebView(context.applicationContext)
            try {
                wv.visibility = View.GONE
                wv.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString = WebSettings.getDefaultUserAgent(context)
                        .replace("; wv", "").replace(" Version/4.0", "")
                }
                wv.addJavascriptInterface(JsBridge { u ->
                    if (isSubtitleUrl(u)) subs.add(u)
                    if (isStreamUrl(u)) found.complete(u)
                }, "Cinema")
                wv.webChromeClient = object : WebChromeClient() {}
                wv.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, u: String?) {
                        view?.evaluateJavascript(INTERCEPT_JS, null)
                    }
                    // Sees every request of the page (also web workers and iframes), not only script-made ones.
                    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                        val u = request?.url?.toString() ?: return null
                        if (isSubtitleUrl(u)) subs.add(u)
                        if (isStreamUrl(u)) found.complete(u)
                        return null
                    }
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val u = request?.url?.toString() ?: return false
                        if (isStreamUrl(u)) { found.complete(u); return true }
                        return false
                    }
                }
                wv.loadUrl(pageUrl)
                val url = withTimeoutOrNull(timeoutMs) { found.await() }
                if (url == null) null
                else {
                    delay(2500)   // subtitle files are usually requested a moment after the video starts
                    ExtractResult(url, subs.toList().distinct())
                }
            } finally {
                wv.stopLoading()
                wv.loadUrl("about:blank")
                wv.destroy()
            }
        }
}
