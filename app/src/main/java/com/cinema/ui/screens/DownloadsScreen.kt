package com.cinema.ui.screens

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
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Downloaded movies: the running download on top, then the finished files (tap to play, bin to delete). */
@Composable
fun DownloadsScreen(onPlay: (uri: String, title: String) -> Unit) {
    val context = LocalContext.current
    val progress by HlsDownloader.state.collectAsState()
    val queuedTitles by HlsDownloader.queueTitles.collectAsState()
    var refresh by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf<List<DownloadedFile>?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    var confirmOne by remember { mutableStateOf<DownloadedFile?>(null) }

    // Reload the list when something changed, and again when the running download finishes.
    LaunchedEffect(refresh, progress?.finished) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("دانلودها", color = CinemaText, style = MaterialTheme.typography.headlineSmall)
                        if (!list.isNullOrEmpty()) {
                            Text(
                                "${list.size} فایل · ${DownloadsStorage.formatSize(list.sumOf { it.sizeBytes })}",
                                color = CinemaHint, style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (!list.isNullOrEmpty()) GlassChip("پاک کردن همه", false, { confirmAll = true })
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

            if (queuedTitles.isNotEmpty()) {
                item(key = "queue_header") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("صف دانلود", color = CinemaText, style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f))
                        GlassChip("خالی کردن صف", false, { HlsDownloader.clearQueue() })
                    }
                }
                items(queuedTitles.size, key = { "queued_$it" }) { index ->
                    GlassPanel(level = GlassLevel.Subtle) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(queuedTitles[index], color = CinemaText, style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text("در انتظار دانلود", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
                            }
                            GlassIconButton(
                                icon = Icons.Rounded.Close, contentDescription = "حذف از صف",
                                visualSize = 34.dp, iconSize = 17.dp, level = GlassLevel.Subtle,
                                onClick = { HlsDownloader.removeQueued(index) }
                            )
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
                        Text("هنوز چیزی دانلود نکرده‌اید", color = CinemaMuted, style = MaterialTheme.typography.titleMedium)
                        Text("از صفحه‌ی هر فیلم می‌توانید آن را دانلود کنید.", color = CinemaHint, style = MaterialTheme.typography.bodySmall)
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
