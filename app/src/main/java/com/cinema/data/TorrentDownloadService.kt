package com.cinema.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.cinema.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Keeps the local torrent engine alive while the app is in the background. */
class TorrentDownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observer: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, notification("آماده‌سازی دانلود تورنت", "Cinema"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val magnet = intent.getStringExtra(EXTRA_MAGNET).orEmpty()
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                if (magnet.isNotBlank()) runCatching { TorrentDownloadManager.start(this, magnet, title) }
            }
            ACTION_RESTORE -> TorrentDownloadManager.restore(this)
        }
        observeState()
        return START_NOT_STICKY
    }

    private fun observeState() {
        if (observer?.isActive == true) return
        observer = scope.launch {
            while (isActive) {
                val state = TorrentDownloadManager.state.value
                val line = when (state.phase) {
                    TorrentDownloadManager.Phase.Metadata -> "در حال دریافت اطلاعات تورنت"
                    TorrentDownloadManager.Phase.Downloading -> "${state.percent}٪ · ${formatBytes(state.speedBytesPerSec)}/ثانیه · ${state.peers} همتا"
                    TorrentDownloadManager.Phase.Paused -> "دانلود مکث شده · ${state.percent}٪"
                    TorrentDownloadManager.Phase.Complete -> "دانلود کامل شد"
                    TorrentDownloadManager.Phase.Error -> state.error ?: "دانلود ناموفق بود"
                    TorrentDownloadManager.Phase.Idle -> "دانلود فعالی وجود ندارد"
                }
                val title = state.title.ifBlank { "Cinema" }
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, notification(title, line))
                if (state.phase == TorrentDownloadManager.Phase.Complete ||
                    state.phase == TorrentDownloadManager.Phase.Error || state.phase == TorrentDownloadManager.Phase.Idle) {
                    delay(1800)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }
                delay(1000)
            }
        }
    }

    private fun notification(title: String, text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "دانلود تورنت Cinema", NotificationManager.IMPORTANCE_LOW)
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observer?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun formatBytes(value: Long): String = when {
        value >= 1_048_576 -> "%.1f MB".format(value / 1_048_576.0)
        value >= 1024 -> "%.0f KB".format(value / 1024.0)
        else -> "$value B"
    }

    companion object {
        private const val CHANNEL_ID = "cinema_torrent_downloads"
        private const val NOTIFICATION_ID = 7301
        private const val ACTION_START = "com.cinema.action.START_TORRENT_DOWNLOAD"
        private const val ACTION_RESTORE = "com.cinema.action.RESTORE_TORRENT_DOWNLOAD"
        private const val EXTRA_MAGNET = "magnet"
        private const val EXTRA_TITLE = "title"

        fun start(context: Context, magnet: String, title: String) {
            val intent = Intent(context, TorrentDownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_MAGNET, magnet)
                putExtra(EXTRA_TITLE, title)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun restore(context: Context) {
            val intent = Intent(context, TorrentDownloadService::class.java).apply { action = ACTION_RESTORE }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
