package com.cinema.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cinema.data.DownloadProgress
import com.cinema.data.ExtractResult
import com.cinema.data.HlsDownloader
import com.cinema.data.StreamExtractor
import com.cinema.data.StreamInfo
import com.cinema.data.TorrentStreamer
import com.cinema.data.saveSubtitle
import com.cinema.data.api.ArchiveApi
import com.cinema.data.api.ArchiveDetail
import com.cinema.data.api.ArchiveResult
import com.cinema.data.api.ArchiveVideo
import com.cinema.data.api.Server2
import com.cinema.data.api.TorrentApi
import com.cinema.data.api.TorrentOption
import com.cinema.ui.screens.INTERCEPT_JS
import com.cinema.ui.screens.JsBridge
import com.cinema.ui.screens.SUB_URL_REGEX
import com.cinema.ui.screens.isStreamUrl
import com.cinema.data.enqueueFileDownload
import com.cinema.ui.components.GlassBottomSheet
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLoading
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassSearchBar
import com.cinema.ui.components.GlassSegmentedControl
import com.cinema.ui.theme.CinemaGreen
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * "Download link" sheet with three sources:
 *  0. Main server  – the real video link of the server that plays the film (extracted on demand),
 *  1. Internet Archive – public-domain films, direct files,
 *  2. Torrent – magnet links (movies).
 */
@Composable
fun DownloadSheet(
    title: String,
    year: String,
    isTv: Boolean,
    isAnime: Boolean = false,
    imdbId: String?,
    lookupDone: Boolean,
    watchUrl: String?,
    watchUrl2: String? = null,
    playTitle: String,
    onPlay: (url: String, title: String) -> Unit,
    onDismiss: () -> Unit,
    showTorrent: Boolean = true,
    initialTab: Int = 0,
    season: Int? = null,
    episode: Int? = null
) {
    val ctx        = LocalContext.current
    val hasServer2 = watchUrl2 != null
    val tabs = buildList {
        add("سرور ۱")
        if (hasServer2) add("سرور ۲")
        add("آرشیو")
        if (showTorrent) add("تورنت")
        if (isAnime)     add("انیمه")  // NYAA tab — فقط برای انیمه
    }
    val mappedInitial = when {
        initialTab == 1 && hasServer2  -> 1
        initialTab == 2                -> if (hasServer2) 2 else 1
        initialTab == 3                -> tabs.indexOfFirst { it == "تورنت" }.coerceAtLeast(0)
        initialTab == 4 && isAnime     -> tabs.indexOfFirst { it == "انیمه" }.coerceAtLeast(0)
        else -> 0
    }.coerceIn(0, tabs.lastIndex)

    var tab by remember { mutableStateOf(mappedInitial) }

    val dismissByUser = {
        val phase = TorrentStreamer.state.value.phase
        if (phase != TorrentStreamer.Phase.Ready) TorrentStreamer.stop()
        onDismiss()
    }

    val sheetTitle = when (tabs.getOrNull(tab)) {
        "تورنت", "انیمه" -> "پخش و دانلود تورنت"
        else             -> "لینک دانلود"
    }

    GlassBottomSheet(onDismiss = dismissByUser, title = sheetTitle) {
        GlassSegmentedControl(
            options = tabs,
            selectedIndex = tab,
            onSelect = { tab = it },
            modifier = Modifier.padding(bottom = 8.dp)
        )
        when (tabs.getOrNull(tab)) {
            "سرور ۱" -> MainServerTab(ctx, watchUrl, playTitle, onPlay = { u, t -> onDismiss(); onPlay(u, t) })
            "سرور ۲" -> Server2Tab(ctx, watchUrl2!!, playTitle, onPlay = { u, t -> onDismiss(); onPlay(u, t) })
            "آرشیو"  -> ArchiveTab(ctx, title, year, onPlay = { u, t -> onDismiss(); onPlay(u, t) })
            "انیمه"  -> AnimeTab(ctx, title, episode, onPlayLocal = { u, t -> onDismiss(); onPlay(u, t) })
            else     -> TorrentTab(
                ctx, title, isTv, imdbId, lookupDone, season, episode,
                onPlayLocal = { u, t -> onDismiss(); onPlay(u, t) }
            )
        }
    }
}

// ── Tab 0: main server ────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MainServerTab(ctx: Context, watchUrl: String?, title: String, onPlay: (String, String) -> Unit) {
    var extracted by remember(watchUrl) { mutableStateOf<ExtractResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    var info by remember(extracted) { mutableStateOf<StreamInfo?>(null) }
    var infoBusy by remember(extracted) { mutableStateOf(false) }
    var selected by remember(info) { mutableStateOf(0) }
    val progress by HlsDownloader.state.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(watchUrl, attempt) {
        if (watchUrl == null || extracted != null) return@LaunchedEffect
        busy = true
        failed = false
        try {
            extracted = StreamExtractor.extract(ctx, watchUrl)
            failed = extracted == null
        } finally {
            busy = false
        }
    }
    LaunchedEffect(extracted) {
        val e = extracted ?: return@LaunchedEffect
        infoBusy = true
        try { info = HlsDownloader.inspect(e.streamUrl, e.subtitleUrls) } finally { infoBusy = false }
    }

    when {
        watchUrl == null -> Note("این عنوان در سرور اصلی موجود نیست.")
        busy -> {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                GlassLoading(label = "در حال یافتن لینک از سرور…")
            }
            Note("حدود ۱۰ تا ۳۰ ثانیه طول می‌کشد.")
        }
        failed -> {
            Note("لینک پیدا نشد. ممکن است این عنوان فعلاً روی سرور نباشد.")
            GlassButton("تلاش مجدد", { attempt++ }, icon = Icons.Rounded.Refresh,
                style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.fillMaxWidth())
        }
        extracted != null -> {
            val url = extracted?.streamUrl.orEmpty()
            val inf = info
            val isHls = url.contains(".m3u8")

            // Quality / size / duration
            GlassPanel {
                Text(
                    if (isHls) "استریم HLS" else "فایل مستقیم",
                    color = CinemaText, style = MaterialTheme.typography.titleSmall
                )
                when {
                    infoBusy -> Text("در حال بررسی کیفیت و حجم…", color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp))
                    inf == null -> Text("اطلاعات کیفیت خوانده نشد؛ دانلود ممکن است باز هم کار کند.",
                        color = CinemaHint, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    else -> {
                        if (inf.durationSec > 0) Text("مدت: ${durationText(inf.durationSec)}", color = CinemaMuted,
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        if (!inf.isHls && inf.directBytes > 0) Text("حجم: ${sizeText(inf.directBytes)}", color = CinemaMuted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (inf != null && inf.variants.isNotEmpty()) {
                    Text("کیفیت", color = CinemaMuted, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        inf.variants.forEachIndexed { i, v ->
                            val size = if (v.estBytes > 0) "  ·  ~" + sizeText(v.estBytes) else ""
                            GlassChip("${v.label}$size", selected == i, { selected = i })
                        }
                    }
                }
            }

            // Download
            val variant = inf?.variants?.getOrNull(selected)
            val running = progress?.let { !it.finished && it.error == null } == true
            if (isHls) {
                GlassButton(
                    text = if (variant != null) "دانلود ${variant.label}" + (if (variant.estBytes > 0) " (~${sizeText(variant.estBytes)})" else "")
                           else "دانلود",
                    icon = Icons.Rounded.Download,
                    enabled = variant != null && !running,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { variant?.let { HlsDownloader.start(ctx, it, title) } }
                )
            } else {
                GlassButton(
                    text = "دانلود",
                    icon = Icons.Rounded.Download,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val ok = enqueueFileDownload(ctx, url, title, "https://${Server2.HOST}")
                        toast(ctx, if (ok) "دانلود شروع شد (پیشرفت در اعلان)" else "دانلود شروع نشد")
                    }
                )
            }
            progress?.let { DownloadStatus(it, onPlay) }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton("کپی لینک", { copy(ctx, "stream", url) }, icon = Icons.Rounded.ContentCopy,
                    style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.weight(1f))
                GlassButton("باز کردن با…", {
                    runCatching {
                        ctx.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*"), "باز کردن با"
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { toast(ctx, "برنامه‌ای برای باز کردن پیدا نشد") }
                }, icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.weight(1f))
            }

            // Subtitles found on the server
            GlassPanel {
                val subs = inf?.subtitles.orEmpty()
                Text(
                    if (infoBusy) "زیرنویس: در حال بررسی…"
                    else if (subs.isEmpty()) "زیرنویس: روی این سرور پیدا نشد"
                    else "زیرنویس: ${subs.size} مورد روی سرور هست",
                    color = if (subs.isEmpty()) CinemaHint else CinemaGreen,
                    style = MaterialTheme.typography.titleSmall
                )
                subs.forEach { t ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            t.name, color = CinemaMuted,
                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                        )
                        GlassIconButton(Icons.Rounded.Download, "دانلود زیرنویس", {
                            scope.launch {
                                val ok = saveSubtitle(ctx, t.name, t.url)
                                toast(ctx, if (ok) "زیرنویس ذخیره شد (Download/Cinema)" else "زیرنویس ذخیره نشد")
                            }
                        })
                        GlassIconButton(Icons.Rounded.ContentCopy, "کپی لینک زیرنویس", { copy(ctx, "subtitle", t.url) })
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadStatus(p: DownloadProgress, onPlay: (String, String) -> Unit) {
    GlassPanel {
        when {
            p.error != null -> {
                Text(p.error, color = CinemaRed, style = MaterialTheme.typography.bodyMedium)
                GlassButton("بستن", { HlsDownloader.clear() }, style = GlassButtonStyle.Glass,
                    height = 44.dp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            p.finished -> {
                Text("دانلود تمام شد (۱۰۰٪)", color = CinemaGreen, style = MaterialTheme.typography.titleSmall)
                Text(
                    "ذخیره شد: ${p.savedAs.orEmpty()}", color = CinemaMuted,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr)
                )
                val uri = p.playUri
                if (uri != null) {
                    GlassButton(
                        "پخش در پلیر داخلی", { onPlay(uri, p.title) }, icon = Icons.Rounded.PlayArrow,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
                GlassButton("بستن", { HlsDownloader.clear() }, style = GlassButtonStyle.Glass,
                    height = 44.dp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            p.merging -> {
                Text("در حال ترکیب صدا و تصویر…", color = CinemaText, style = MaterialTheme.typography.titleSmall)
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    color = CinemaPrimary, trackColor = Color(0x33FFFFFF)
                )
            }
            else -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("در حال دانلود…", color = CinemaText, style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f))
                    Text("${p.percent}٪", color = CinemaPrimaryLight, style = MaterialTheme.typography.titleMedium)
                }
                LinearProgressIndicator(
                    progress = { p.percent / 100f },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    color = CinemaPrimary, trackColor = Color(0x33FFFFFF)
                )
                Text("${p.done} از ${p.total} قطعه", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                GlassButton("لغو", { HlsDownloader.cancel() }, style = GlassButtonStyle.Glass,
                    height = 44.dp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        }
    }
}

// ── Tab: Server 2 (captcha WebView → stream extraction) ──────────────────────

@Composable
private fun Server2Tab(ctx: Context, watchUrl2: String, title: String, onPlay: (String, String) -> Unit) {
    // وقتی stream URL پیدا شد اینجا نگه میداریم
    var streamUrl by remember(watchUrl2) { mutableStateOf<String?>(null) }
    var extracted by remember(streamUrl) { mutableStateOf<ExtractResult?>(null) }
    var infoBusy by remember(extracted) { mutableStateOf(false) }
    var info by remember(extracted) { mutableStateOf<StreamInfo?>(null) }
    var selected by remember(info) { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val progress by HlsDownloader.state.collectAsState()

    LaunchedEffect(extracted) {
        val e = extracted ?: return@LaunchedEffect
        infoBusy = true
        try { info = HlsDownloader.inspect(e.streamUrl, e.subtitleUrls) } finally { infoBusy = false }
    }

    if (streamUrl == null) {
        // ── WebView کپچا را نشان میدهد و بعد از حل، stream URL را پیدا میکنه ──
        Note("کپچا را حل کنید تا لینک دانلود آماده شود.")
        Box(
            Modifier
                .fillMaxWidth()
                .height(360.dp)
        ) {
            val webRef = remember { mutableStateOf<WebView?>(null) }
            DisposableEffect(Unit) {
                onDispose {
                    webRef.value?.let { it.stopLoading(); it.loadUrl("about:blank"); it.destroy() }
                }
            }
            AndroidView(
                factory = { c ->
                    WebView(c).also { wv ->
                        wv.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            mediaPlaybackRequiresUserGesture = false
                            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            userAgentString = WebSettings.getDefaultUserAgent(c)
                                .replace("; wv", "").replace(" Version/4.0", "")
                        }
                        wv.setBackgroundColor(android.graphics.Color.BLACK)
                        wv.addJavascriptInterface(JsBridge { foundUrl ->
                            if (!SUB_URL_REGEX.containsMatchIn(foundUrl) && isStreamUrl(foundUrl)) {
                                wv.post { streamUrl = foundUrl }
                            }
                        }, "Cinema")
                        wv.webChromeClient = object : WebChromeClient() {
                            override fun onPermissionRequest(request: PermissionRequest?) {
                                request?.grant(request.resources)
                            }
                        }
                        wv.webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val u = request?.url?.toString() ?: return true
                                return !Server2.isAllowedUrl(u)
                            }
                            override fun onPageFinished(view: WebView?, u: String?) {
                                view?.evaluateJavascript(INTERCEPT_JS, null)
                            }
                        }
                        webRef.value = wv
                        wv.loadUrl(watchUrl2)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    // ── stream URL پیدا شد، همان UI سرور ۱ ──
    val url = streamUrl!!
    val isHls = url.contains(".m3u8")
    val inf = info

    GlassPanel {
        Text(
            if (isHls) "استریم HLS (سرور ۲)" else "فایل مستقیم (سرور ۲)",
            color = CinemaText, style = MaterialTheme.typography.titleSmall
        )
        when {
            infoBusy -> Text("در حال بررسی کیفیت و حجم…", color = CinemaHint,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            inf == null -> Text("اطلاعات کیفیت خوانده نشد؛ دانلود ممکن است باز هم کار کند.",
                color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp))
            else -> {
                if (inf.durationSec > 0) Text("مدت: ${durationText(inf.durationSec)}", color = CinemaMuted,
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                if (!inf.isHls && inf.directBytes > 0) Text("حجم: ${sizeText(inf.directBytes)}",
                    color = CinemaMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (inf != null && inf.variants.isNotEmpty()) {
            Text("کیفیت", color = CinemaMuted, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                inf.variants.forEachIndexed { i, v ->
                    val size = if (v.estBytes > 0) "  ·  ~" + sizeText(v.estBytes) else ""
                    GlassChip("${v.label}$size", selected == i, { selected = i })
                }
            }
        }
    }

    val variant = inf?.variants?.getOrNull(selected)
    val running = progress?.let { !it.finished && it.error == null } == true
    if (isHls) {
        GlassButton(
            text = if (variant != null) "دانلود ${variant.label}" +
                (if (variant.estBytes > 0) " (~${sizeText(variant.estBytes)})" else "")
            else "دانلود",
            icon = Icons.Rounded.Download,
            enabled = variant != null && !running,
            modifier = Modifier.fillMaxWidth(),
            onClick = { variant?.let { HlsDownloader.start(ctx, it, title) } }
        )
    } else {
        GlassButton(
            text = "دانلود",
            icon = Icons.Rounded.Download,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val ok = enqueueFileDownload(ctx, url, title, "https://${Server2.HOST2}")
                toast(ctx, if (ok) "دانلود شروع شد (پیشرفت در اعلان)" else "دانلود شروع نشد")
            }
        )
    }
    progress?.let { DownloadStatus(it, onPlay) }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassButton("کپی لینک", { copy(ctx, "stream2", url) }, icon = Icons.Rounded.ContentCopy,
            style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.weight(1f))
        GlassButton("باز کردن با…", {
            runCatching {
                ctx.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*"), "باز کردن با"
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure { toast(ctx, "برنامه‌ای برای باز کردن پیدا نشد") }
        }, icon = Icons.AutoMirrored.Rounded.OpenInNew,
            style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.weight(1f))
    }

    // زیرنویس
    GlassPanel {
        val subs = inf?.subtitles.orEmpty()
        Text(
            if (infoBusy) "زیرنویس: در حال بررسی…"
            else if (subs.isEmpty()) "زیرنویس: روی این سرور پیدا نشد"
            else "زیرنویس: ${subs.size} مورد روی سرور هست",
            color = if (subs.isEmpty()) CinemaHint else CinemaGreen,
            style = MaterialTheme.typography.titleSmall
        )
        subs.forEach { t ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(t.name, color = CinemaMuted,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                GlassIconButton(Icons.Rounded.Download, "دانلود زیرنویس", {
                    scope.launch {
                        val ok = saveSubtitle(ctx, t.name, t.url)
                        toast(ctx, if (ok) "زیرنویس ذخیره شد (Download/Cinema)" else "زیرنویس ذخیره نشد")
                    }
                })
                GlassIconButton(Icons.Rounded.ContentCopy, "کپی لینک زیرنویس", { copy(ctx, "subtitle2", t.url) })
            }
        }
    }
}

// ── Tab: Anime (NYAA) ─────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnimeTab(ctx: Context, title: String, episode: Int?, onPlayLocal: (String, String) -> Unit) {
    var list     by remember(title, episode) { mutableStateOf<List<TorrentOption>?>(null) }
    var busy     by remember { mutableStateOf(true) }
    var attempt  by remember { mutableStateOf(0) }
    var trusted  by remember { mutableStateOf(true) }
    val progress by TorrentStreamer.state.collectAsState()
    val streaming = progress.phase != TorrentStreamer.Phase.Idle && progress.phase != TorrentStreamer.Phase.Error
    val scope    = rememberCoroutineScope()

    fun play(magnet: String) { TorrentStreamer.start(ctx, magnet, title) }

    LaunchedEffect(title, episode, trusted, attempt) {
        busy = true; list = null
        try { list = TorrentApi.forAnime(title, episode, trusted) }
        finally { busy = false }
    }

    // ── فیلتر trusted ────────────────────────────────────────────────────────
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("منبع: NYAA.si", color = CinemaHint, style = MaterialTheme.typography.labelMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("فقط تأییدشده", color = CinemaHint, style = MaterialTheme.typography.labelSmall)
            androidx.compose.material3.Switch(
                checked  = trusted,
                onCheckedChange = { trusted = it; attempt++ },
                modifier = Modifier.height(24.dp)
            )
        }
    }

    when {
        busy -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            GlassLoading(label = "جستجو در NYAA…")
        }
        list == null -> {
            Note("اتصال به NYAA برقرار نشد.")
            GlassButton("تلاش مجدد", { attempt++ }, icon = Icons.Rounded.Refresh,
                style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.fillMaxWidth())
        }
        list.orEmpty().isEmpty() -> {
            Note("نتیجه‌ای در NYAA پیدا نشد.")
            if (trusted) {
                GlassButton("جستجو بدون فیلتر", { trusted = false }, icon = Icons.Rounded.Search,
                    style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.fillMaxWidth())
            }
        }
        else -> list.orEmpty().forEach { opt ->
            GlassPanel(contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${opt.quality}  ·  ${opt.type}", color = CinemaText,
                            style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Ltr))
                        Text(
                            buildString {
                                if (opt.size.isNotBlank()) append("${opt.size}  ·  ")
                                append("${opt.seeds} سید")
                            },
                            color = CinemaHint, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    GlassIconButton(Icons.Rounded.PlayArrow, "پخش", { play(opt.magnet) },
                        selected = true, enabled = !streaming)
                    GlassIconButton(Icons.Rounded.Download, "دانلود با کلاینت تورنت", {
                        val ok = runCatching {
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(opt.magnet))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            ); true
                        }.getOrDefault(false)
                        if (!ok) toast(ctx, "کلاینت تورنت پیدا نشد")
                    })
                    GlassIconButton(Icons.Rounded.ContentCopy, "کپی مگنت", { copy(ctx, "nyaa_magnet", opt.magnet) })
                }
            }
        }
    }

    progress.let { DownloadStatus(it, onPlayLocal) }

    if (progress.phase == TorrentStreamer.Phase.Error) {
        GlassButton("پاک کردن خطا", { TorrentStreamer.clearError() },
            style = GlassButtonStyle.Glass, height = 44.dp, modifier = Modifier.fillMaxWidth())
    }
}

// ── Tab 1: Internet Archive ───────────────────────────────────────────────────

@Composable
private fun ArchiveTab(ctx: Context, title: String, year: String, onPlay: (String, String) -> Unit) {
    var query by remember { mutableStateOf(title) }
    var results by remember { mutableStateOf<List<ArchiveResult>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<ArchiveResult?>(null) }
    var detail by remember { mutableStateOf<ArchiveDetail?>(null) }
    var detailBusy by remember { mutableStateOf(false) }

    LaunchedEffect(query, attempt) {
        if (selected != null) return@LaunchedEffect
        delay(500)
        busy = true
        try {
            val r = ArchiveApi.search(query, year)
            results = r
            failed = r == null
        } finally {
            busy = false
        }
    }
    LaunchedEffect(selected) {
        val s = selected ?: return@LaunchedEffect
        detail = null
        detailBusy = true
        try { detail = ArchiveApi.details(s.id) } finally { detailBusy = false }
    }

    val sel = selected
    if (sel == null) {
        GlassSearchBar(query, { query = it }, "جستجو در Internet Archive", loading = busy)
        val list = results
        when {
            failed -> {
                Note("اتصال به آرشیو برقرار نشد.")
                GlassButton("تلاش مجدد", { attempt++ }, icon = Icons.Rounded.Refresh,
                    style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.fillMaxWidth())
            }
            !busy && list != null && list.isEmpty() ->
                Note("چیزی در آرشیو پیدا نشد. آرشیو بیشتر فیلم‌های قدیمی و دامنه‌ی عمومی را دارد؛ عبارت دیگری امتحان کنید.")
            else -> list.orEmpty().forEach { r ->
                GlassPanel(
                    onClick = { selected = r },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        r.title, color = CinemaText,
                        style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content),
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    if (r.year.isNotBlank()) Text(r.year, color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip("بازگشت", false, { selected = null; detail = null })
            Text(sel.title, color = CinemaText, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        val d = detail
        when {
            detailBusy -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { GlassLoading() }
            d == null -> Note("فهرست فایل‌ها بارگذاری نشد.")
            d.videos.isEmpty() -> Note("فایل ویدیویی قابل پخش پیدا نشد.")
            else -> {
                d.videos.forEach { v -> FileRow(ctx, v, play = { onPlay(v.url, sel.title) }) }
                if (d.subtitles.isNotEmpty()) {
                    Text("زیرنویس‌ها", color = CinemaMuted, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(top = 6.dp))
                    d.subtitles.forEach { s -> FileRow(ctx, s, play = null) }
                }
            }
        }
    }
}

@Composable
private fun FileRow(ctx: Context, v: ArchiveVideo, play: (() -> Unit)?) {
    GlassPanel(contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(Modifier.weight(1f)) {
                Text(
                    v.name.substringAfterLast('/'), color = CinemaText,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(sizeText(v.size), color = CinemaHint, style = MaterialTheme.typography.bodySmall)
            }
            if (play != null) {
                GlassIconButton(Icons.Rounded.PlayArrow, "پخش", play, selected = true)
            }
            GlassIconButton(Icons.Rounded.Download, "دانلود", {
                val ok = enqueueFileDownload(ctx, v.url, v.name.substringAfterLast('/').substringBeforeLast('.'))
                toast(ctx, if (ok) "دانلود شروع شد" else "دانلود شروع نشد")
            })
            GlassIconButton(Icons.Rounded.ContentCopy, "کپی لینک", { copy(ctx, "archive", v.url) })
        }
    }
}

// ── Tab 2: torrent (stream / magnet) ──────────────────────────────────────────

@Composable
private fun TorrentTab(
    ctx: Context,
    title: String,
    isTv: Boolean,
    imdbId: String?,
    lookupDone: Boolean,
    season: Int?,
    episode: Int?,
    onPlayLocal: (String, String) -> Unit
) {
    var list by remember { mutableStateOf<List<TorrentOption>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    var magnetText by remember { mutableStateOf("") }
    val stream by TorrentStreamer.state.collectAsState()

    LaunchedEffect(imdbId, season, episode, attempt) {
        val id = imdbId
        busy = true
        list = null
        try {
            list = when {
                isTv && id != null && season != null && episode != null ->
                    TorrentApi.forTv(id, title, season, episode)
                isTv ->
                    TorrentApi.forTv("", title, season ?: 1, episode ?: 1)
                id != null ->
                    TorrentApi.forMovie(id, title)
                else ->
                    null
            }
        } finally { busy = false }
    }

    // As soon as enough is buffered, open the in-app player.
    var launched by remember { mutableStateOf(false) }
    LaunchedEffect(stream.phase) {
        if (stream.phase == TorrentStreamer.Phase.Ready && !launched) {
            launched = true
            stream.url?.let { onPlayLocal(it, title) }
        }
    }

    fun play(magnet: String) {
        launched = false
        TorrentStreamer.start(ctx, magnet, title, season, episode)
    }

    // ── Streaming status ────────────────────────────────────────────────────
    if (stream.phase != TorrentStreamer.Phase.Idle) {
        GlassPanel {
            when (stream.phase) {
                TorrentStreamer.Phase.Metadata -> {
                    Text("در حال دریافت اطلاعات تورنت…", color = CinemaText, style = MaterialTheme.typography.titleSmall)
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        color = CinemaPrimary, trackColor = Color(0x33FFFFFF)
                    )
                    Text("اگر سید فعال نباشد تا یک دقیقه طول می‌کشد.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                }
                TorrentStreamer.Phase.Buffering, TorrentStreamer.Phase.Ready -> {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("در حال آماده‌سازی پخش…", color = CinemaText, style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f))
                        Text("${stream.bufferPercent}٪", color = CinemaPrimaryLight, style = MaterialTheme.typography.titleMedium)
                    }
                    LinearProgressIndicator(
                        progress = { stream.bufferPercent / 100f },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        color = CinemaPrimary, trackColor = Color(0x33FFFFFF)
                    )
                    Text(
                        "${stream.peers} همتا  ·  ${stream.speedKb} KB/s  ·  ${stream.name}",
                        color = CinemaHint,
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                TorrentStreamer.Phase.Error -> {
                    Text(stream.error.orEmpty(), color = CinemaRed, style = MaterialTheme.typography.bodyMedium)
                }
                else -> Unit
            }
            GlassButton(
                text = if (stream.phase == TorrentStreamer.Phase.Error) "بستن" else "لغو",
                onClick = { TorrentStreamer.stop() },
                style = GlassButtonStyle.Glass, height = 44.dp,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
            )
        }
    }

    val streaming = stream.phase == TorrentStreamer.Phase.Metadata ||
        stream.phase == TorrentStreamer.Phase.Buffering

    // ── نتایج تورنت (فیلم و سریال) ───────────────────────────────────────────
    when {
        busy -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            GlassLoading(label = "جستجو در YTS، Seedmivo و 1337x…")
        }
        list == null -> {
            Note("اتصال به منابع تورنت برقرار نشد.")
            GlassButton("تلاش مجدد", { attempt++ }, icon = Icons.Rounded.Refresh,
                style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.fillMaxWidth())
        }
        list.orEmpty().isEmpty() -> Note("تورنتی برای این عنوان پیدا نشد.")
        else -> list.orEmpty().forEach { opt ->
            GlassPanel(contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${opt.quality}  ·  ${opt.type}", color = CinemaText,
                            style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Ltr))
                        Text(
                            buildString {
                                if (opt.size.isNotBlank()) append("${opt.size}  ·  ")
                                append("${opt.seeds} سید  ·  ${opt.source}")
                            },
                            color = CinemaHint, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    GlassIconButton(Icons.Rounded.PlayArrow, "پخش ${opt.quality}", { play(opt.magnet) },
                        selected = true, enabled = !streaming)
                    GlassIconButton(Icons.Rounded.Download, "دانلود با برنامه‌ی تورنت", {
                        val ok = runCatching {
                            ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(opt.magnet)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.isSuccess
                            if (!ok) toast(ctx, "برنامه‌ی تورنت نصب نیست. لینک را کپی کنید.")
                        })
                        GlassIconButton(Icons.Rounded.ContentCopy, "کپی لینک", { copy(ctx, "magnet", opt.magnet) })
                    }
                }
            }
        }
    }

    // ── هر magnet link دستی ───────────────────────────────────────────────────
    GlassSearchBar(
        query = magnetText,
        onQueryChange = { magnetText = it.trim() },
        placeholder = "چسباندن لینک magnet:?xt=…"
    )
    val validMagnet = magnetText.startsWith("magnet:?")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassButton(
            "پخش", { play(magnetText) }, icon = Icons.Rounded.PlayArrow,
            enabled = validMagnet && !streaming, height = 48.dp, modifier = Modifier.weight(1f)
        )
        GlassButton(
            "دانلود", {
                val ok = runCatching {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(magnetText)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
                if (!ok) toast(ctx, "برنامه‌ی تورنت نصب نیست.")
            },
            icon = Icons.Rounded.Download, style = GlassButtonStyle.Glass,
            enabled = validMagnet, height = 48.dp, modifier = Modifier.weight(1f)
        )
    }
    Note("پخش تورنت هم‌زمان با دانلود انجام می‌شود و بعد از بستن پلیر پاک می‌شود. صدای DTS روی بیشتر گوشی‌ها پخش نمی‌شود.")
}

// ── helpers ───────────────────────────────────────────────────────────────────

@Composable
private fun Note(text: String) {
    Text(
        text, color = CinemaMuted, style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp)
    )
}

private fun toast(ctx: Context, text: String) = Toast.makeText(ctx, text, Toast.LENGTH_SHORT).show()

private fun copy(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    toast(ctx, "لینک کپی شد")
}

private fun sizeText(bytes: Long): String = when {
    bytes <= 0 -> ""
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    else -> "${bytes / (1L shl 20)} MB"
}

private fun durationText(sec: Long): String {
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return if (h > 0) "${h} ساعت و ${m} دقیقه" else "${m} دقیقه"
}
