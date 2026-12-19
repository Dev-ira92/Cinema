package com.cinema.ui.screens

import android.app.DownloadManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cinema.data.DownloadedFile
import com.cinema.data.DownloadsStorage
import com.cinema.data.HlsDownloader
import com.cinema.data.TorrentDownloadManager
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassDialog
import com.cinema.ui.components.GlassIconButton
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SystemDownloadTask(
    val id: Long,
    val title: String,
    val statusLabel: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val complete: Boolean,
    val failed: Boolean
)

private fun querySystemDownloads(context: android.content.Context): List<SystemDownloadTask> {
    val manager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
    val result = mutableListOf<SystemDownloadTask>()
    val query = DownloadManager.Query().setFilterByStatus(
        DownloadManager.STATUS_PENDING or DownloadManager.STATUS_RUNNING or
            DownloadManager.STATUS_PAUSED or DownloadManager.STATUS_FAILED or
            DownloadManager.STATUS_SUCCESSFUL
    )
    runCatching {
        manager.query(query)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
            val titleCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)
            val statusCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
            val reasonCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)
            val downloadedCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            while (cursor.moveToNext()) {
                val status = cursor.getInt(statusCol)
                val reason = cursor.getInt(reasonCol)
                val label = when (status) {
                    DownloadManager.STATUS_PENDING -> "در صف دانلود"
                    DownloadManager.STATUS_RUNNING -> "در حال دانلود"
                    DownloadManager.STATUS_PAUSED -> "مکث‌شده توسط اندروید"
                    DownloadManager.STATUS_FAILED -> "دانلود ناموفق · کد $reason"
                    DownloadManager.STATUS_SUCCESSFUL -> "تکمیل‌شده"
                    else -> "نامشخص"
                }
                result += SystemDownloadTask(
                    id = cursor.getLong(idCol),
                    title = cursor.getString(titleCol).orEmpty().ifBlank { "فایل بدون نام" },
                    statusLabel = label,
                    downloadedBytes = cursor.getLong(downloadedCol).coerceAtLeast(0L),
                    totalBytes = cursor.getLong(totalCol).coerceAtLeast(0L),
                    complete = status == DownloadManager.STATUS_SUCCESSFUL,
                    failed = status == DownloadManager.STATUS_FAILED
                )
            }
        }
    }
    return result
}

private fun formatEta(seconds: Long): String = when {
    seconds < 60 -> "${seconds}ثانیه"
    seconds < 3600 -> "${seconds / 60}دقیقه"
    else -> "${seconds / 3600}ساعت و ${(seconds % 3600) / 60}دقیقه"
}

/** Downloaded movies: the running download on top, then the finished files (tap to play, bin to delete). */
@Composable
fun DownloadsScreen(onPlay: (uri: String, title: String) -> Unit) {
    val context = LocalContext.current
    val progress by HlsDownloader.state.collectAsState()
    val queuedItems by HlsDownloader.queueItems.collectAsState()
    val torrentDownload by TorrentDownloadManager.state.collectAsState()
    var selectedQueueIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var refresh by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf<List<DownloadedFile>?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    var confirmOne by remember { mutableStateOf<DownloadedFile?>(null) }
    var systemDownloads by remember { mutableStateOf<List<SystemDownloadTask>>(emptyList()) }
    var completedSystemIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    LaunchedEffect(queuedItems) {
        val currentIds = queuedItems.map { it.id }.toSet()
        selectedQueueIds = selectedQueueIds.intersect(currentIds)
    }

    // Android DownloadManager runs independently of the app; refresh its live status while this page is visible.
    LaunchedEffect(Unit) {
        while (true) {
            val tasks = withContext(Dispatchers.IO) { querySystemDownloads(context) }
            val newlyCompleted = tasks.filter { it.complete }.map { it.id }.toSet() - completedSystemIds
            if (newlyCompleted.isNotEmpty()) {
                completedSystemIds = completedSystemIds + newlyCompleted
                refresh++
            }
            systemDownloads = tasks.filterNot { it.complete }
            delay(1200)
        }
    }

    // Reload the list when something changed, and again when the running download finishes.
    LaunchedEffect(refresh, progress?.finished, torrentDownload.phase) {
        files = withContext(Dispatchers.IO) { DownloadsStorage.list(context) }
    }
    val list = files
    val date = remember { SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()) }

    CinemaBackdrop(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GlassPanel(level = GlassLevel.Normal) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("کتابخانه دانلودها", color = CinemaText, style = MaterialTheme.typography.headlineSmall)
                                Text("مدیریت دانلودها و فایل‌های ذخیره‌شده", color = CinemaHint,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            if (!list.isNullOrEmpty()) GlassChip("پاک کردن همه", false, { confirmAll = true })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${list?.size ?: 0}", color = CinemaPrimaryLight,
                                    style = MaterialTheme.typography.titleLarge)
                                Text("فایل ذخیره‌شده", color = CinemaHint, style = MaterialTheme.typography.labelSmall)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(DownloadsStorage.formatSize(list?.sumOf { it.sizeBytes } ?: 0L),
                                    color = CinemaPrimaryLight, style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("فضای اشغال‌شده", color = CinemaHint, style = MaterialTheme.typography.labelSmall)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                val runningCount = systemDownloads.size + queuedItems.size +
                                    (if (progress != null && progress?.finished == false) 1 else 0) +
                                    (if (torrentDownload.phase == TorrentDownloadManager.Phase.Downloading ||
                                        torrentDownload.phase == TorrentDownloadManager.Phase.Paused ||
                                        torrentDownload.phase == TorrentDownloadManager.Phase.Metadata) 1 else 0)
                                Text("$runningCount", color = CinemaPrimaryLight,
                                    style = MaterialTheme.typography.titleLarge)
                                Text("در حال انجام / صف", color = CinemaHint, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            if (torrentDownload.phase != TorrentDownloadManager.Phase.Idle) {
                item(key = "torrent_download") {
                    GlassPanel(level = GlassLevel.Normal) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(torrentDownload.title, color = CinemaText, style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(when (torrentDownload.phase) {
                                        TorrentDownloadManager.Phase.Metadata -> "در حال دریافت اطلاعات تورنت…"
                                        TorrentDownloadManager.Phase.Downloading -> "در حال دانلود کامل · ${torrentDownload.percent}٪ · ${torrentDownload.peers} همتا"
                                        TorrentDownloadManager.Phase.Paused -> "دانلود مکث شده · ${torrentDownload.percent}٪"
                                        TorrentDownloadManager.Phase.Complete -> "دانلود کامل شد"
                                        TorrentDownloadManager.Phase.Error -> "خطا: ${torrentDownload.error.orEmpty()}"
                                        else -> "آماده"
                                    }, color = if (torrentDownload.phase == TorrentDownloadManager.Phase.Error) CinemaRed else CinemaHint,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                GlassIconButton(icon = Icons.Rounded.Close, contentDescription = "حذف دانلود تورنت",
                                    visualSize = 36.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                    onClick = { TorrentDownloadManager.cancel(deleteFiles = torrentDownload.phase != TorrentDownloadManager.Phase.Complete) })
                            }
                            if (torrentDownload.phase != TorrentDownloadManager.Phase.Metadata && torrentDownload.totalBytes > 0L) {
                                LinearProgressIndicator(progress = { torrentDownload.percent / 100f },
                                    modifier = Modifier.fillMaxWidth(), color = CinemaPrimaryLight)
                                Text("${torrentDownload.percent}٪ · ${DownloadsStorage.formatSize(torrentDownload.downloadedBytes)} از ${DownloadsStorage.formatSize(torrentDownload.totalBytes)}",
                                    color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                                if (torrentDownload.speedBytesPerSec > 0L) Text(
                                    "سرعت ${DownloadsStorage.formatSize(torrentDownload.speedBytesPerSec)}/ثانیه" +
                                        (torrentDownload.etaSeconds?.let { " · زمان باقی‌مانده ${formatEta(it)}" } ?: ""),
                                    color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (torrentDownload.phase == TorrentDownloadManager.Phase.Downloading || torrentDownload.phase == TorrentDownloadManager.Phase.Paused) {
                                    GlassChip(if (torrentDownload.phase == TorrentDownloadManager.Phase.Paused) "ادامه" else "مکث", false,
                                        { if (torrentDownload.phase == TorrentDownloadManager.Phase.Paused) TorrentDownloadManager.resume() else TorrentDownloadManager.pause() })
                                }
                                if (torrentDownload.phase == TorrentDownloadManager.Phase.Complete) {
                                    GlassChip("پاک کردن از فهرست", false, { TorrentDownloadManager.cancel(deleteFiles = false) })
                                }
                            }
                        }
                    }
                }
            }

            progress?.let { p ->
                item(key = "active") {
                    GlassPanel(level = GlassLevel.Normal) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(p.title, color = CinemaText, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    when {
                                        p.error != null -> "ناموفق: ${p.error}"
                                        p.finished      -> "تمام شد"
                                        p.merging       -> "در حال ترکیب تصویر و صدا…"
                                        else            -> "در حال دانلود… ${p.percent}٪"
                                    },
                                    color = if (p.error != null) CinemaRed else CinemaMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!p.finished && p.error == null) {
                                    if (p.merging || p.total <= 0) LinearProgressIndicator(Modifier.fillMaxWidth(), color = CinemaPrimaryLight)
                                    else LinearProgressIndicator(progress = { p.percent / 100f }, modifier = Modifier.fillMaxWidth(), color = CinemaPrimaryLight)
                                    Text("${DownloadsStorage.formatSize(p.bytesDone)} دریافت‌شده" +
                                        if (p.speedBytesPerSec > 0) " · ${DownloadsStorage.formatSize(p.speedBytesPerSec)}/ثانیه" else "",
                                        color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                                    if (p.queued > 0) Text("${p.queued} دانلود در صف", color = CinemaHint,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            if (!p.finished && p.error == null) {
                                GlassChip(if (p.paused) "ادامه" else "مکث", false,
                                    { if (p.paused) HlsDownloader.resume() else HlsDownloader.pause() })
                            }
                            if (p.error != null) GlassChip("تلاش مجدد", false, { HlsDownloader.retry() })
                            GlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = if (p.finished || p.error != null) "بستن" else "لغو دانلود",
                                visualSize = 36.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                onClick = { if (p.finished || p.error != null) HlsDownloader.clear() else HlsDownloader.cancel() }
                            )
                        }
                    }
                }
            }

            if (systemDownloads.isNotEmpty()) {
                item(key = "system_downloads_header") {
                    Text("دانلودهای مستقیم اندروید", color = CinemaText, style = MaterialTheme.typography.titleMedium)
                }
                items(systemDownloads, key = { "system_${it.id}" }) { task ->
                    GlassPanel(level = GlassLevel.Subtle) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(task.title, color = CinemaText, style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(task.statusLabel, color = if (task.failed) CinemaRed else CinemaHint,
                                    style = MaterialTheme.typography.bodySmall)
                                if (task.totalBytes > 0L && !task.complete) {
                                    LinearProgressIndicator(
                                        progress = { (task.downloadedBytes.toFloat() / task.totalBytes).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth(), color = CinemaPrimaryLight
                                    )
                                    Text("${(task.downloadedBytes * 100 / task.totalBytes).coerceIn(0, 100)}٪ · " +
                                        "${DownloadsStorage.formatSize(task.downloadedBytes)} از ${DownloadsStorage.formatSize(task.totalBytes)}",
                                        color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                                } else if (task.totalBytes > 0L && task.complete) {
                                    Text(DownloadsStorage.formatSize(task.totalBytes), color = CinemaHint,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            GlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = if (task.complete || task.failed) "حذف از فهرست دانلود اندروید" else "لغو دانلود",
                                visualSize = 36.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                                onClick = {
                                    runCatching {
                                        (context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager).remove(task.id)
                                    }
                                    systemDownloads = systemDownloads.filterNot { it.id == task.id }
                                }
                            )
                        }
                    }
                }
            }

            if (queuedItems.isNotEmpty()) {
                item(key = "queue_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("صف دانلود داخل برنامه (HLS)", color = CinemaText, style = MaterialTheme.typography.titleMedium)
                                Text("ترتیب اجرا · هر بار یک دانلود فعال", color = CinemaHint,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            GlassChip("خالی کردن صف", false, {
                                HlsDownloader.clearQueue()
                                selectedQueueIds = emptySet()
                            })
                        }
                        if (selectedQueueIds.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${selectedQueueIds.size} مورد انتخاب شده", color = CinemaHint,
                                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                GlassChip("حذف انتخاب‌شده", false, {
                                    HlsDownloader.removeQueuedItems(selectedQueueIds)
                                    selectedQueueIds = emptySet()
                                })
                            }
                        }
                    }
                }
                items(queuedItems, key = { "queued_${it.id}" }) { item ->
                    val index = queuedItems.indexOfFirst { it.id == item.id }
                    val selected = item.id in selectedQueueIds
                    GlassPanel(level = if (selected) GlassLevel.Normal else GlassLevel.Subtle) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(item.title, color = CinemaText, style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("در انتظار · کیفیت ${item.quality}", color = CinemaHint,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                GlassChip("انتخاب", selected, {
                                    selectedQueueIds = if (selected) selectedQueueIds - item.id
                                        else selectedQueueIds + item.id
                                })
                                GlassIconButton(
                                    icon = Icons.Rounded.Close, contentDescription = "حذف از صف",
                                    visualSize = 34.dp, iconSize = 17.dp, level = GlassLevel.Subtle,
                                    onClick = {
                                        HlsDownloader.removeQueuedItems(setOf(item.id))
                                        selectedQueueIds = selectedQueueIds - item.id
                                    }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                GlassChip("اولویت بعدی", false, {
                                    HlsDownloader.prioritizeQueued(index)
                                }, enabled = index > 0)
                                GlassChip("↑", false, {
                                    HlsDownloader.moveQueued(index, -1)
                                }, enabled = index > 0)
                                GlassChip("↓", false, {
                                    HlsDownloader.moveQueued(index, 1)
                                }, enabled = index < queuedItems.lastIndex)
                            }
                        }
                    }
                }
            }

            if (list != null && list.isEmpty() && progress == null) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 80.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("کتابخانه شما خالی است", color = CinemaMuted, style = MaterialTheme.typography.titleMedium)
                        Text("پس از دانلود فیلم یا سریال، فایل‌های شما اینجا نمایش داده می‌شوند.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            items(list.orEmpty(), key = { it.uri.toString() }) { f ->
                GlassPanel(
                    level = GlassLevel.Subtle,
                    onClick = { onPlay(f.uri.toString(), f.name.substringBeforeLast('.')) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassIconButton(
                            icon = Icons.Rounded.PlayArrow, contentDescription = "پخش",
                            visualSize = 40.dp, iconSize = 22.dp, level = GlassLevel.Normal,
                            onClick = { onPlay(f.uri.toString(), f.name.substringBeforeLast('.')) }
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(f.name.substringBeforeLast('.'), color = CinemaText, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${DownloadsStorage.formatSize(f.sizeBytes)} · ${date.format(Date(f.dateMs))}",
                                color = CinemaHint, style = MaterialTheme.typography.bodySmall
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.Delete, contentDescription = "حذف",
                            visualSize = 36.dp, iconSize = 18.dp, level = GlassLevel.Subtle,
                            onClick = { confirmOne = f }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }

    confirmOne?.let { f ->
        GlassDialog(
            onDismiss = { confirmOne = null },
            title = "حذف فایل",
            dismissLabel = "انصراف",
            confirmLabel = "حذف",
            onConfirm = {
                DownloadsStorage.delete(context, f)
                confirmOne = null
                refresh++
            }
        ) {
            Text(f.name.substringBeforeLast('.'), color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (confirmAll) {
        GlassDialog(
            onDismiss = { confirmAll = false },
            title = "پاک کردن همه‌ی دانلودها",
            dismissLabel = "انصراف",
            confirmLabel = "پاک کن",
            onConfirm = {
                val n = DownloadsStorage.deleteAll(context)
                confirmAll = false
                refresh++
                Toast.makeText(context, "$n فایل پاک شد", Toast.LENGTH_SHORT).show()
            }
        ) {
            Text("همه‌ی فیلم‌های دانلودشده حذف می‌شوند و برگشت‌پذیر نیست.", color = CinemaMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
