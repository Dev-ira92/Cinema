package com.cinema.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cinema.data.AppPrefs
import com.cinema.data.DownloadProgress
import com.cinema.data.ExtractResult
import com.cinema.data.HlsDownloader
import com.cinema.data.StreamExtractor
import com.cinema.data.StreamInfo
import com.cinema.data.TorrentStreamer
import com.cinema.data.ai.CinemaOfflineIntelligence
import com.cinema.data.enqueueFileDownload
import com.cinema.data.saveSubtitle
import com.cinema.data.api.NaturalLanguageTorrentQuery
import com.cinema.data.api.Server2
import com.cinema.data.api.TorrentApi
import com.cinema.data.api.TorrentOption
import com.cinema.data.api.TorrentSearchResponse
import com.cinema.ui.components.GlassBottomSheet
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassDialog
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLoading
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.GlassSearchBar
import com.cinema.ui.components.GlassSegmentedControl
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaBorder
import com.cinema.ui.theme.CinemaGreen
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.launch

/**
 * "Download link" sheet with two sources:
 *  0. Main server  – the real video link of the server that plays the film (extracted on demand),
 *  1. Torrent      – play (in-app) or download (external torrent app) through one quality popup.
 */
@Composable
fun DownloadSheet(
    title: String,
    year: String,
    isTv: Boolean,
    imdbId: String?,
    lookupDone: Boolean,
    serverUrls: List<String?>,
    initialServer: Int,
    playTitle: String,
    onPlay: (url: String, title: String) -> Unit,
    onDismiss: () -> Unit,
    initialTab: Int = 0,
    season: Int? = null,
    episode: Int? = null
) {
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(initialTab.coerceIn(0, 1)) }

    // Closing the sheet by hand cancels a torrent that is still connecting / buffering.
    val dismissByUser = {
        val phase = TorrentStreamer.state.value.phase
        if (phase != TorrentStreamer.Phase.Ready) TorrentStreamer.stop()
        onDismiss()
    }

    GlassBottomSheet(onDismiss = dismissByUser, title = if (tab == 1) "پخش و دانلود تورنت" else "لینک دانلود") {
        GlassSegmentedControl(
            options = listOf("سرور اصلی", "تورنت"),
            selectedIndex = tab,
            onSelect = { tab = it },
            modifier = Modifier.padding(bottom = 8.dp)
        )
        when (tab) {
            0 -> ServersTab(ctx, serverUrls, initialServer, playTitle, onPlay = { u, t -> onDismiss(); onPlay(u, t) })
            else -> TorrentTab(
                ctx, title, year, isTv, imdbId, season, episode,
                onPlayLocal = { u, t -> onDismiss(); onPlay(u, t) }
            )
        }
    }
}

// ── Tab 0: servers ────────────────────────────────────────────────────────────

/** What we learned about one server for the current title. */
private class ServerProbe {
    var phase by mutableStateOf(0)            // 0 idle, 1 searching, 2 ready, 3 failed
    var extracted by mutableStateOf<ExtractResult?>(null)
    var info by mutableStateOf<StreamInfo?>(null)
    var infoBusy by mutableStateOf(false)
}

@Composable
private fun ServersTab(
    ctx: Context,
    urls: List<String?>,
    startIndex: Int,
    title: String,
    onPlay: (String, String) -> Unit
) {
    if (urls.isEmpty()) return
    var server by remember { mutableStateOf(startIndex.coerceIn(0, urls.size - 1)) }
    var attempt by remember { mutableStateOf(0) }
    val probes = remember(urls) { List(urls.size) { ServerProbe() } }
    val progress by HlsDownloader.state.collectAsState()
    val scope = rememberCoroutineScope()
    val probe = probes[server]
    val pageUrl = urls[server]

    // Find the video link, then read qualities / sizes / subtitles from it.
    LaunchedEffect(server, pageUrl, attempt) {
        if (pageUrl == null || probe.phase != 0) return@LaunchedEffect
        probe.phase = 1
        HlsDownloader.referer = Server2.refererFor(pageUrl)
        try {
            val r = StreamExtractor.extract(ctx, pageUrl)
            probe.extracted = r
            if (r == null) {
                probe.phase = 3
            } else {
                probe.phase = 2
                probe.infoBusy = true
                probe.info = HlsDownloader.inspect(r.streamUrl, r.subtitleUrls)
            }
        } finally {
            probe.infoBusy = false
            if (probe.phase == 1) probe.phase = 0   // cancelled (another server was picked)
        }
    }

    // Server picker
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(urls) { i, _ ->
            GlassChip("سرور ${i + 1}", server == i, { server = i })
        }
    }

    when {
        pageUrl == null -> Note("این عنوان روی این سرور موجود نیست.")
        probe.phase == 1 || (probe.phase == 0) -> {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                GlassLoading(label = "در حال یافتن لینک از سرور…")
            }
            Note("حدود ۱۰ تا ۳۰ ثانیه طول می‌کشد.")
        }
        probe.phase == 3 -> {
            Note("لینک پیدا نشد. ممکن است این عنوان روی این سرور نباشد؛ سرور دیگری را امتحان کنید.")
            GlassButton("تلاش مجدد", { probe.phase = 0; attempt++ }, icon = Icons.Rounded.Refresh,
                style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.fillMaxWidth())
        }
        else -> {
            val url = probe.extracted?.streamUrl.orEmpty()
            val inf = probe.info
            val isHls = url.contains(".m3u8") || url.contains("/pl/")
            val running = progress?.let { !it.finished && it.error == null } == true

            // Summary
            GlassPanel {
                Text(if (isHls) "استریم HLS (چند کیفیت)" else "فایل مستقیم", color = CinemaText,
                    style = MaterialTheme.typography.titleSmall)
                when {
                    probe.infoBusy -> Text("در حال بررسی کیفیت و حجم…", color = CinemaHint,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    inf == null -> Text("اطلاعات کیفیت خوانده نشد؛ دانلود ممکن است باز هم کار کند.", color = CinemaHint,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    inf.durationSec > 0 -> Text("مدت: ${durationText(inf.durationSec)}", color = CinemaMuted,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                }
            }

            // One row per quality: label, estimated size, download button
            if (isHls && inf != null && inf.variants.isNotEmpty()) {
                inf.variants.forEach { v ->
                    GlassPanel(contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(v.label, color = CinemaText, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (v.estBytes > 0) "حجم تقریبی: ${sizeText(v.estBytes)}" else "حجم نامشخص",
                                    color = CinemaHint, style = MaterialTheme.typography.bodySmall
                                )
                            }
                            GlassIconButton(Icons.Rounded.Download, "دانلود ${v.label}", {
                                HlsDownloader.start(ctx, v, "$title ${v.label}")
                            }, selected = true, enabled = !running)
                        }
                    }
                }
            } else if (!isHls) {
                GlassPanel(contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("فایل کامل", color = CinemaText, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if ((inf?.directBytes ?: 0L) > 0) "حجم: ${sizeText(inf!!.directBytes)}" else "حجم نامشخص",
                                color = CinemaHint, style = MaterialTheme.typography.bodySmall
                            )
                        }
                        GlassIconButton(Icons.Rounded.Download, "دانلود", {
                            val ok = enqueueFileDownload(ctx, url, title, Server2.refererFor(pageUrl))
                            toast(ctx, if (ok) "دانلود شروع شد (پیشرفت در اعلان)" else "دانلود شروع نشد")
                        }, selected = true)
                    }
                }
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

            // Subtitles found on this server
            GlassPanel {
                val subs = inf?.subtitles.orEmpty()
                Text(
                    if (probe.infoBusy) "زیرنویس: در حال بررسی…"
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    GlassButton("تلاش مجدد", { HlsDownloader.retry() }, style = GlassButtonStyle.Glass,
                        height = 44.dp, modifier = Modifier.weight(1f))
                    GlassButton("بستن", { HlsDownloader.clear() }, style = GlassButtonStyle.Glass,
                        height = 44.dp, modifier = Modifier.weight(1f))
                }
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
                    color = CinemaPrimary, trackColor = CinemaBorder
                )
            }
            else -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("در حال دانلود ${p.title}", color = CinemaText, style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("${p.percent}٪", color = CinemaPrimaryLight, style = MaterialTheme.typography.titleMedium)
                }
                LinearProgressIndicator(
                    progress = { p.percent / 100f },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    color = CinemaPrimary, trackColor = CinemaBorder
                )
                Text("${p.done} از ${p.total} قطعه · ${com.cinema.data.DownloadsStorage.formatSize(p.bytesDone)} دریافت‌شده",
                    color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                if (p.speedBytesPerSec > 0) Text(
                    "سرعت: ${com.cinema.data.DownloadsStorage.formatSize(p.speedBytesPerSec)}/ثانیه",
                    color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                if (p.queued > 0) Text("در صف: ${p.queued}", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    GlassButton(if (p.paused) "ادامه" else "توقف موقت",
                        { if (p.paused) HlsDownloader.resume() else HlsDownloader.pause() },
                        style = GlassButtonStyle.Glass, height = 44.dp, modifier = Modifier.weight(1f))
                    GlassButton("لغو", { HlsDownloader.cancel() }, style = GlassButtonStyle.Glass,
                        height = 44.dp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// ── Tab 1: torrent (play / download through one quality popup) ───────────────

/** What the quality popup does with the option the person picks. */
private enum class TorrentAction { Play, Download }

private val QUALITY_ORDER = listOf("2160p", "1440p", "1080p", "720p", "480p", "360p", "پایین", "نامشخص")

/** Options grouped by quality, best quality first. */
private fun qualityGroups(options: List<TorrentOption>): List<Pair<String, List<TorrentOption>>> {
    val grouped = options.groupBy { o ->
        if (o.resolution in QUALITY_ORDER && o.resolution != "نامشخص") o.resolution else "نامشخص"
    }
    return QUALITY_ORDER.mapNotNull { q -> grouped[q]?.let { q to it } }
}

private fun qualityHeading(quality: String, count: Int): String = when (quality) {
    "2160p" -> "4K UHD · $count نتیجه"
    "1440p" -> "QHD 1440p · $count نتیجه"
    "1080p" -> "Full HD 1080p · $count نتیجه"
    "720p" -> "HD 720p · $count نتیجه"
    "480p" -> "SD 480p · $count نتیجه"
    "360p", "پایین" -> "کیفیت پایین · $count نتیجه"
    else -> "کیفیت نامشخص · $count نتیجه"
}

@Composable
private fun TorrentTab(
    ctx: Context,
    title: String,
    year: String,
    isTv: Boolean,
    imdbId: String?,
    season: Int?,
    episode: Int?,
    onPlayLocal: (String, String) -> Unit
) {
    var searchResult by remember { mutableStateOf<TorrentSearchResponse?>(null) }
    var busy by remember { mutableStateOf(true) }
    var attempt by remember { mutableStateOf(0) }
    var magnetText by remember { mutableStateOf("") }
    var naturalQueryInput by remember { mutableStateOf("") }
    var naturalQuery by remember { mutableStateOf("") }
    var selectedTorrentFacet by remember { mutableStateOf("همه") }
    // Which action the quality popup is opened for (null = popup closed).
    var picker by remember { mutableStateOf<TorrentAction?>(null) }
    val stream by TorrentStreamer.state.collectAsState()

    LaunchedEffect(title, year, isTv, imdbId, season, episode, attempt, naturalQuery) {
        busy = true
        searchResult = null
        try {
            val parsed = NaturalLanguageTorrentQuery.parse(naturalQuery, title, year, AppPrefs.pickRules(ctx))
            searchResult = TorrentApi.search(
                parsed.title, parsed.year, isTv, imdbId, season, episode,
                AppPrefs.unit3dUrl(ctx), AppPrefs.unit3dToken(ctx),
                AppPrefs.enabledTorrentProviders(ctx), AppPrefs.torrentProviderOrder(ctx),
                AppPrefs.jackettUrl(ctx), AppPrefs.jackettApiKey(ctx),
                AppPrefs.prowlarrUrl(ctx), AppPrefs.prowlarrApiKey(ctx),
                parsed.rules
            )
        } finally {
            busy = false
        }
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

    fun download(magnet: String) {
        val ok = runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(magnet)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
        if (!ok) toast(ctx, "برنامه‌ی تورنت نصب نیست. لینک را کپی کنید.")
    }

    // ── Streaming status ────────────────────────────────────────────────────
    if (stream.phase != TorrentStreamer.Phase.Idle) {
        GlassPanel {
            when (stream.phase) {
                TorrentStreamer.Phase.Metadata -> {
                    Text("در حال دریافت اطلاعات تورنت…", color = CinemaText, style = MaterialTheme.typography.titleSmall)
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        color = CinemaPrimary, trackColor = CinemaBorder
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
                        color = CinemaPrimary, trackColor = CinemaBorder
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
    val options = searchResult?.options.orEmpty()
    val offlineAdvice = remember(options) { CinemaOfflineIntelligence.analyze(options) }
    val visibleOptions = remember(offlineAdvice.ranked, selectedTorrentFacet) {
        offlineAdvice.ranked.filter { CinemaOfflineIntelligence.matchesFacet(it, selectedTorrentFacet) }
    }

    // Natural-language search: title plus optional year, resolution and HDR/Dolby Vision.
    GlassSearchBar(
        query = naturalQueryInput,
        onQueryChange = { naturalQueryInput = it },
        placeholder = "مثلاً: Dune 2021 4K Dolby Vision"
    )
    if (naturalQuery.isNotBlank()) {
        val parsedPreview = NaturalLanguageTorrentQuery.parse(naturalQueryInput, title, year, AppPrefs.pickRules(ctx))
        if (parsedPreview.detected.isNotEmpty()) {
            Text("تشخیص داده‌شده: ${parsedPreview.detected.joinToString(" · ")}", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
        }
        GlassButton("جست‌وجو با توضیحات", { if (naturalQuery == naturalQueryInput) attempt++ else naturalQuery = naturalQueryInput }, style = GlassButtonStyle.Glass, height = 44.dp, modifier = Modifier.fillMaxWidth())
    }

    // ── Multi-source search results (movies and TV episodes) ──────────────────
    when {
        busy -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            GlassLoading(label = "جست‌وجو در چند منبع تورنت…")
        }
        searchResult == null -> {
            Note("هیچ‌کدام از منابع تورنت پاسخ ندادند. اتصال اینترنت را بررسی و دوباره تلاش کنید.")
            GlassButton("جست‌وجوی مجدد", { attempt++ }, icon = Icons.Rounded.Refresh,
                style = GlassButtonStyle.Glass, height = 48.dp, modifier = Modifier.fillMaxWidth())
        }
        else -> {
            val result = searchResult!!
            val responding = result.sources.filter { it.succeeded }
            val failed = result.sources.filterNot { it.succeeded }
            GlassPanel {
                Text("نتایج جست‌وجوی چندمنبعی", color = CinemaText, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${options.size} نتیجه از ${responding.size} منبع پاسخ‌گو",
                    color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 3.dp)
                )
                if (responding.isNotEmpty()) {
                    Text(
                        "زمان پاسخ منابع: ${responding.joinToString(" · ") { "${it.source} ${it.durationMs}ms" }}",
                        color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                if (failed.isNotEmpty()) {
                    Text(
                        "گزارش خطای منابع:",
                        color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                    failed.forEach { source ->
                        Text(
                            "• ${source.source}: ${source.error ?: "خطای نامشخص"} (${source.durationMs}ms)",
                            color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            if (options.isEmpty()) {
                Note("در منابع پاسخ‌گو نتیجه‌ای برای این عنوان پیدا نشد. می‌توانی لینک Magnet را دستی وارد کنی.")
            } else {
                // Local-only intelligence: all analysis runs on this device, without API calls.
                GlassPanel {
                    Text("Cinema AI · آفلاین", color = CinemaPrimaryLight, style = MaterialTheme.typography.titleSmall)
                    Text(offlineAdvice.explanation, color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                    offlineAdvice.recommended?.let { best ->
                        Text("پیشنهاد اول: ${best.title.ifBlank { best.quality }} · ${best.size} · ${best.seeds} سید",
                            color = CinemaText, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 5.dp))
                        GlassButton("پخش نسخه پیشنهادی", { play(best.magnet) }, icon = Icons.Rounded.PlayArrow,
                            enabled = !streaming, height = 42.dp, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    itemsIndexed(listOf("همه", "4K", "1080p", "720p", "HDR", "HEVC", "SD")) { _, facet ->
                        GlassChip(label = facet, selected = selectedTorrentFacet == facet,
                            onClick = { selectedTorrentFacet = facet })
                    }
                }

                // The one place for play and download: the popup lists qualities and asks for the action.
                if (visibleOptions.isEmpty()) {
                    Note("در این فیلتر نتیجه‌ای پیدا نشد. فیلتر دیگری را انتخاب کنید.")
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassButton(
                            "پخش", { picker = TorrentAction.Play }, icon = Icons.Rounded.PlayArrow,
                            enabled = !streaming, height = 52.dp, modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            "دانلود", { picker = TorrentAction.Download }, icon = Icons.Rounded.Download,
                            style = GlassButtonStyle.Glass, height = 52.dp, modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    "کیفیت مورد نظر را از پنجره‌ی باز‌شده انتخاب کنید.",
                    color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )

                // Summary of the qualities that were found (tap a row to pick it).
                qualityGroups(visibleOptions).forEach { (quality, list) ->
                    Text(
                        text = qualityHeading(quality, list.size),
                        color = CinemaPrimaryLight,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                    list.forEach { opt ->
                        GlassPanel(
                            onClick = { picker = TorrentAction.Play },
                            contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 9.dp, bottom = 9.dp)
                        ) {
                            Text(
                                opt.title.ifBlank { "${opt.quality} · ${opt.source}" },
                                color = CinemaText, style = MaterialTheme.typography.titleSmall,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${opt.resolution}  ·  ${opt.codec}" +
                                    (if (opt.hdr.isNotBlank()) "  ·  ${opt.hdr}" else "") +
                                    "  ·  ${opt.size}  ·  ${opt.seeds} سید",
                                color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // The quality popup: pick a quality and the action (play or download) happens there.
                picker?.let { action ->
                    QualityPickerDialog(
                        initialAction = action,
                        options = visibleOptions,
                        streaming = streaming,
                        onDismiss = { picker = null },
                        onPick = { chosenAction, opt ->
                            picker = null
                            when (chosenAction) {
                                TorrentAction.Play -> play(opt.magnet)
                                TorrentAction.Download -> download(opt.magnet)
                            }
                        },
                        onCopy = { opt -> copy(ctx, "magnet", opt.magnet) }
                    )
                }
            }
            GlassButton("جست‌وجوی دوباره", { attempt++ }, icon = Icons.Rounded.Refresh,
                style = GlassButtonStyle.Glass, height = 44.dp, modifier = Modifier.fillMaxWidth())
        }
    }

    // ── Any magnet link (series, other films) ────────────────────────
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
            "دانلود", { download(magnetText) },
            icon = Icons.Rounded.Download, style = GlassButtonStyle.Glass,
            enabled = validMagnet, height = 48.dp, modifier = Modifier.weight(1f)
        )
    }
    Note("پخش تورنت هم‌زمان با دانلود انجام می‌شود و بعد از بستن پلیر پاک می‌شود. صدای DTS روی بیشتر گوشی‌ها پخش نمی‌شود.")
}

/**
 * Quality popup for torrents. The segmented control at the top switches between
 * play and download, so both actions live in the same place.
 */
@Composable
private fun QualityPickerDialog(
    initialAction: TorrentAction,
    options: List<TorrentOption>,
    streaming: Boolean,
    onDismiss: () -> Unit,
    onPick: (TorrentAction, TorrentOption) -> Unit,
    onCopy: (TorrentOption) -> Unit
) {
    var action by remember { mutableStateOf(initialAction) }
    GlassDialog(onDismiss = onDismiss, title = "انتخاب کیفیت", dismissLabel = "انصراف") {
        GlassSegmentedControl(
            options = listOf("پخش", "دانلود"),
            selectedIndex = if (action == TorrentAction.Play) 0 else 1,
            onSelect = { action = if (it == 0) TorrentAction.Play else TorrentAction.Download },
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            qualityGroups(options).forEach { (quality, list) ->
                Text(
                    qualityHeading(quality, list.size),
                    color = CinemaPrimaryLight, style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(top = 4.dp)
                )
                list.forEach { opt ->
                    GlassPanel(
                        onClick = { if (!(action == TorrentAction.Play && streaming)) onPick(action, opt) },
                        contentPadding = PaddingValues(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    opt.title.ifBlank { "${opt.quality} · ${opt.source}" },
                                    color = CinemaText, style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${opt.codec}" + (if (opt.hdr.isNotBlank()) " · ${opt.hdr}" else "") +
                                        " · ${opt.size} · ${opt.seeds} سید · امتیاز ${opt.score}",
                                    color = CinemaHint, style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            GlassIconButton(
                                icon = if (action == TorrentAction.Play) Icons.Rounded.PlayArrow else Icons.Rounded.Download,
                                contentDescription = if (action == TorrentAction.Play) "پخش" else "دانلود",
                                onClick = { onPick(action, opt) },
                                selected = true,
                                enabled = !(action == TorrentAction.Play && streaming)
                            )
                            GlassIconButton(Icons.Rounded.ContentCopy, "کپی لینک", { onCopy(opt) })
                        }
                    }
                }
            }
        }
    }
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
