package com.cinema.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** One finished download saved by the app (a video in Movies/Cinema). */
data class DownloadedFile(
    val name: String,
    val sizeBytes: Long,
    val dateMs: Long,
    val uri: Uri,
    private val file: File? = null
) {
    internal fun deleteFrom(context: Context): Boolean = runCatching {
        if (file != null) file.delete() else context.contentResolver.delete(uri, null, null) > 0
    }.getOrDefault(false)
}

/** Lists and removes the movies the app has downloaded (MediaStore entries and app-folder files). */
object DownloadsStorage {

    fun list(context: Context): List<DownloadedFile> {
        val out = mutableListOf<DownloadedFile>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                arrayOf(
                    MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.SIZE, MediaStore.Video.Media.DATE_ADDED
                ),
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?", arrayOf("Movies/Cinema%"),
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    out += DownloadedFile(
                        name = c.getString(1).orEmpty(), sizeBytes = c.getLong(2), dateMs = c.getLong(3) * 1000L,
                        uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                    )
                }
            }
        }

        runCatching {
            val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            moviesDir?.walkTopDown()?.filter { it.isFile && it.extension.lowercase() in setOf("mp4", "mkv", "webm", "m4v", "mov", "avi", "ts") }?.forEach { f ->
                out += DownloadedFile(f.name, f.length(), f.lastModified(), Uri.fromFile(f), f)
            }
        }
        return out.sortedByDescending { it.dateMs }
    }

    /** Deletes every downloaded movie; returns how many were removed. */
    fun deleteAll(context: Context): Int = list(context).count { it.deleteFrom(context) }

    fun delete(context: Context, file: DownloadedFile): Boolean = file.deleteFrom(context)

    fun formatSize(bytes: Long): String {
        val gb = bytes / 1_073_741_824.0
        return if (gb >= 1) "%.2f GB".format(gb) else "%.0f MB".format(bytes / 1_048_576.0)
    }
}
