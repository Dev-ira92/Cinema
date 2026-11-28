package com.cinema.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

data class ExtractedStream(
    val url    : String,
    val quality: String,
    val headers: Map<String, String> = emptyMap()
)

/** UA واقعی Chrome موبایل */
const val CHROME_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
    "Chrome/124.0.0.0 Mobile Safari/537.36"

/** خودکار دکمه Play رو می‌زنه تا سایت لینک استریم رو بفرسته */
private const val AUTOCLICK_JS = """
(function(){
  try {
    var sel = ['.jw-icon-display','.vjs-big-play-button','.plyr__control--overlaid',
               '.play-button','.play-btn','#play-button','.fp-play','.jw-display-icon-container',
               '[aria-label="Play"]','[title="Play"]','.btn-play','#player','video'];
    sel.forEach(function(s){
      document.querySelectorAll(s).forEach(function(el){
        try { if (el.tagName === 'VIDEO') { el.muted = true; el.play(); } else { el.click(); } } catch(e){}
      });
    });
    document.querySelectorAll('iframe').forEach(function(f){
      try {
        var d = f.contentDocument; if(!d) return;
        sel.forEach(function(s){ d.querySelectorAll(s).forEach(function(el){
          try { if (el.tagName === 'VIDEO') { el.muted = true; el.play(); } else { el.click(); } } catch(e){}
        });});
      } catch(e){}
    });
  } catch(e){}
})();
"""

@SuppressLint("SetJavaScriptEnabled")
suspend fun extractStreamFromEmbed(
    context  : Context,
    embedUrl : String,
    onStatus : (String) -> Unit = {}
): ExtractedStream? = withTimeoutOrNull(45_000L) {

    suspendCancellableCoroutine { cont ->
        val main = Handler(Looper.getMainLooper())
        var webView: WebView? = null
        var done = false
        var clicker: Runnable? = null

        // متدهای WebView باید روی main thread صدا زده بشن
        fun finish(result: ExtractedStream?) {
            main.post {
                if (done) return@post
                done = true
                clicker?.let { main.removeCallbacks(it) }
                webView?.stopLoading()
                webView?.destroy()
                webView = null
                if (cont.isActive) cont.resume(result)
            }
        }

        main.post {
            onStatus("Loading player page...")

            val wv = WebView(context)
            webView = wv

            // WebView جداشده سایزش صفره؛ یک ابعاد واقعی بهش میدیم
            wv.layout(0, 0, 1280, 720)

            wv.settings.apply {
                javaScriptEnabled                = true
                domStorageEnabled                = true
                mixedContentMode                 = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                mediaPlaybackRequiresUserGesture = false
                javaScriptCanOpenWindowsAutomatically = false
                userAgentString                  = CHROME_MOBILE_UA
            }

            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)

            val ua = CHROME_MOBILE_UA
            var pageReferer = embedUrl

            wv.webViewClient = object : WebViewClient() {

                override fun shouldInterceptRequest(
                    view   : WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? {
                    val url    = request.url.toString()
                    val stream = detectStream(url) ?: return null
                    onStatus("Stream found!")
                    val quality = when {
                        "1080" in url  -> "1080p"
                        "720"  in url  -> "720p"
                        "480"  in url  -> "480p"
                        ".m3u8" in url -> "HLS"
                        else           -> "Auto"
                    }
                    val referer = request.requestHeaders["Referer"] ?: pageReferer
                    val origin  = request.requestHeaders["Origin"] ?: originOf(referer)
                    val headers = buildMap {
                        put("Referer", referer)
                        origin?.let { put("Origin", it) }
                        put("User-Agent", ua)
                    }
                    finish(ExtractedStream(stream, quality, headers))
                    return null
                }

                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                    onStatus("Opening player page...")
                    if (!url.isNullOrBlank() && url.startsWith("http")) pageReferer = url
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    onStatus("Waiting for stream...")
                    if (clicker == null) {
                        val r = object : Runnable {
                            override fun run() {
                                if (done) return
                                webView?.evaluateJavascript(AUTOCLICK_JS, null)
                                main.postDelayed(this, 1500)
                            }
                        }
                        clicker = r
                        main.postDelayed(r, 800)
                    }
                }

                override fun onReceivedError(
                    view   : WebView,
                    request: WebResourceRequest,
                    error  : WebResourceError
                ) {
                    if (request.isForMainFrame) {
                        onStatus("Page load error: ${error.description}")
                        finish(null)
                    }
                }
            }

            wv.loadUrl(embedUrl)
            cont.invokeOnCancellation { finish(null) }
        }
    }
}

private fun originOf(url: String): String? = runCatching {
    val u = Uri.parse(url)
    if (u.scheme.isNullOrBlank() || u.host.isNullOrBlank()) null else "${u.scheme}://${u.host}"
}.getOrNull()

private fun detectStream(url: String): String? {
    if (!url.startsWith("http")) return null
    val uri  = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val path = uri.path.orEmpty().lowercase()
    val host = uri.host.orEmpty().lowercase()

    val isMedia = path.endsWith(".m3u8") || path.endsWith(".mp4") ||
        path.endsWith(".mkv") || path.endsWith(".mpd")
    if (!isMedia) return null

    val badHost = listOf("doubleclick", "googlesyndication", "adservice", "analytics",
        "tracker", "pixel", "beacon", "popads", "adsterra")
    if (badHost.any { host.contains(it) }) return null

    val badPath = listOf("/thumb", "/sprite", "/preview", "/trailer", "/subtitle", "/sub/")
    if (badPath.any { path.contains(it) }) return null

    return url
}
