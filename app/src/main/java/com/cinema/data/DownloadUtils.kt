package com.cinema.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

fun enqueueFileDownload(
    ctx     : Context,
    url     : String,
    title   : String,
    referer : String = "",
): Boolean = runCatching {
    val dm  = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val req = DownloadManager.Request(Uri.parse(url)).apply {
        setTitle(title)
        setDescription("Cinema")
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Cinema/$title.mp4")
        addRequestHeader("Referer", referer)
    }
    dm.enqueue(req) > 0
}.getOrDefault(false)

suspend fun saveSubtitle(ctx: Context, name: String, url: String): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val client = OkHttpClient()
            val body   = client.newCall(Request.Builder().url(url).build()).execute()
                .use { it.body?.bytes() } ?: return@runCatching false
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "Cinema"
            ).apply { mkdirs() }
            File(dir, name).writeBytes(body)
            true
        }.getOrDefault(false)
    }
