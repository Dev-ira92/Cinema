package com.cinema.data.api

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import org.json.JSONArray
import org.json.JSONObject

/** Caches metadata for five minutes and stores downloaded WebVTT files in app-private storage. */
class SubtitleRepository(
    private val api: SubtitleApi = SubtitleApi(),
    private val cacheTtlMs: Long = 300_000L,
    private val appContext: Context? = null
) {
    private data class Cached(val at: Long, val result: SubtitleLookupResult)
    companion object {
        private val lookupCache = ConcurrentHashMap<String, Cached>()

        /** Keep newest downloads first, avoid duplicate local files, and bound preference size. */
        internal fun mergeSavedSubtitles(
            existing: List<SubtitleFile>,
            incoming: List<SubtitleFile>,
            maxFiles: Int = 40
        ): List<SubtitleFile> {
            if (maxFiles <= 0) return emptyList()
            return (incoming + existing)
                .distinctBy { it.localPath.ifBlank { it.localUri } }
                .take(maxFiles)
        }

        /** Remove repeated provider entries before spending time or bandwidth downloading them. */
        internal fun distinctSubtitleItems(items: List<SubtitleItem>): List<SubtitleItem> =
            items.distinctBy { it.id }

        /** A cached file is reusable only when it is non-empty and has an exact WebVTT header. */
        internal fun isReusableCachedSubtitle(file: File): Boolean = runCatching {
            file.isFile && file.length() > 0L &&
                file.bufferedReader(Charsets.UTF_8).use { it.readLine()?.removePrefix("\uFEFF")?.trim() == "WEBVTT" }
        }.getOrDefault(false)

        /** Temporary files are deliberately excluded from cleanup while a download may be active. */
        internal fun isTemporarySubtitleFile(file: File): Boolean = file.name.endsWith(".tmp", ignoreCase = true)

        /** Writes beside the destination and atomically replaces it without deleting a valid old copy first. */
        internal fun writeSubtitleAtomically(file: File, content: String): Boolean = runCatching {
            require(content.lineSequence().firstOrNull()?.removePrefix("\uFEFF")?.trim() == "WEBVTT") {
                "Invalid WebVTT content"
            }
            val parent = file.parentFile ?: return@runCatching false
            if (!parent.exists() && !parent.mkdirs()) return@runCatching false
            val temporary = Files.createTempFile(parent.toPath(), "${file.name}.", ".tmp").toFile()
            try {
                temporary.writeText(content, Charsets.UTF_8)
                if (!isReusableCachedSubtitle(temporary)) return@runCatching false
                try {
                    Files.move(
                        temporary.toPath(), file.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
                isReusableCachedSubtitle(file)
            } finally {
                if (temporary.exists()) temporary.delete()
            }
        }.getOrDefault(false)
    }

    suspend fun lookup(videoId: VideoId, lang: String): SubtitleLookupResult = withContext(Dispatchers.IO) {
        val key = "$videoId|$lang"
        val now = System.currentTimeMillis()
        lookupCache[key]?.takeIf { now - it.at < cacheTtlMs }?.let { return@withContext it.result }
        val result = when (videoId) {
            is VideoId.Imdb -> api.lookupByImdb(videoId.id, lang, videoId.season, videoId.episode)
            is VideoId.Tmdb -> api.lookupByTmdb(videoId.id, videoId.type, lang, videoId.season, videoId.episode)
            is VideoId.ReleaseName -> api.lookupByReleaseName(videoId.name, lang)
            is VideoId.Title -> api.searchByTitle(videoId.query, lang)
        }
        lookupCache[key] = Cached(now, result)
        result
    }

    /** Normalize ISO-639 two/three-letter aliases so TSDB results rank consistently. */
    internal fun normalizedLanguage(code: String): String = when (code.trim().lowercase()) {
        "fa", "fas", "per" -> "fa"
        "en", "eng" -> "en"
        "ar", "ara" -> "ar"
        "tr", "tur" -> "tr"
        "es", "spa" -> "es"
        "fr", "fra", "fre" -> "fr"
        "de", "deu", "ger" -> "de"
        "ru", "rus" -> "ru"
        "ja", "jpn" -> "ja"
        "ko", "kor" -> "ko"
        "zh", "zho", "chi" -> "zh"
        else -> code.trim().lowercase()
    }

    /**
     * Scores title/release-name overlap without requiring an exact scene-group match.
     * Generic release words are ignored so they cannot create false matches.
     */
    internal fun releaseMatchScore(releaseName: String, releaseHint: String): Int {
        val ignored = setOf("the", "and", "for", "with", "from", "movie", "series", "web", "dl", "proper", "repack", "bluray", "brrip", "webrip", "webdl", "h264", "h265", "x264", "x265", "1080p", "720p", "2160p", "480p")
        fun tokens(value: String) = Regex("[a-z0-9]+")
            .findAll(value.lowercase())
            .map { it.value }
            .filter { it.length > 1 && it !in ignored }
            .toSet()
        val expected = tokens(releaseHint)
        if (expected.isEmpty()) return 0
        val actual = tokens(releaseName)
        if (actual.isEmpty()) return 0
        val overlap = expected.count { it in actual }
        // Return a percentage so titles with different token counts are comparable.
        return overlap * 100 / expected.size
    }

    /** Stable, relevance-first ordering; original provider order breaks remaining ties. */
    fun rank(
        items: List<SubtitleItem>,
        preferredLanguage: String,
        playerFormat: String = "vtt",
        wantsHi: Boolean = false,
        releaseHint: String = ""
    ): List<SubtitleItem> {
        val preferred = normalizedLanguage(preferredLanguage)
        return items.withIndex().sortedWith(
            compareByDescending<IndexedValue<SubtitleItem>> {
                preferred.isNotBlank() && normalizedLanguage(it.value.language) == preferred
            }.thenByDescending {
                it.value.format.equals(playerFormat, true)
            }.thenByDescending {
                releaseMatchScore(it.value.releaseName, releaseHint)
            }.thenBy {
                if (wantsHi) !it.value.hearingImpaired else it.value.hearingImpaired
            }.thenBy { it.index }
        ).map { it.value }
    }

    suspend fun downloadSubtitle(context: Context, item: SubtitleItem, format: String = "vtt"): SubtitleFile? = withContext(Dispatchers.IO) {
        runCatching {
            val digest = MessageDigest.getInstance("SHA-256").digest("${item.id}|$format".toByteArray()).joinToString("") { "%02x".format(it) }
            val dir = File(context.filesDir, "subtitles/tsdb").apply { mkdirs() }
            val file = File(dir, "$digest.vtt")
            if (isReusableCachedSubtitle(file)) {
                return@runCatching SubtitleFile("file://${file.absolutePath}", file.absolutePath, item.language, "vtt", item.releaseName, item.hearingImpaired)
            }
            if (file.exists()) file.delete()
            val bytes = api.downloadSubtitle(item.downloadUrl.ifBlank { "https://api.thesubtitledb.org/get/${item.id}" }, format)
            require(bytes.isNotEmpty()) { "Empty subtitle" }
            val raw = SubtitleConverter.decode(bytes)
            val vtt = if (format == "vtt") {
                if (raw.trimStart().startsWith("WEBVTT")) raw else SubtitleConverter.toVtt(raw, item.format)
            } else SubtitleConverter.toVtt(raw, item.format)
            require(!vtt.isNullOrBlank() && vtt.startsWith("WEBVTT")) { "Invalid subtitle content" }
            require(writeSubtitleAtomically(file, vtt)) { "Could not safely save subtitle" }
            SubtitleFile("file://${file.absolutePath}", file.absolutePath, item.language, "vtt", item.releaseName, item.hearingImpaired)
        }.getOrNull()
    }

    suspend fun searchAndDownload(
        context: Context,
        videoId: VideoId,
        lang: String,
        maxFiles: Int = 8,
        releaseHint: String = ""
    ): List<SubtitleFile> = withContext(Dispatchers.IO) {
        val result = runCatching { lookup(videoId, lang) }.getOrNull() ?: return@withContext emptyList()
        val downloaded = distinctSubtitleItems(rank(result.items, lang, releaseHint = releaseHint))
            .take(maxFiles.coerceAtLeast(0)).mapNotNull { item -> downloadSubtitle(context, item) }
        persistSaved(context, videoId, downloaded)
        downloaded
    }

    data class StorageStats(val fileCount: Int, val totalBytes: Long, val orphanCount: Int, val orphanBytes: Long)

    /** Reports only files inside the app-private TSDB subtitle directory. */
    fun storageStats(context: Context): StorageStats {
        val root = File(context.filesDir, "subtitles/tsdb")
        val rootPath = runCatching { root.canonicalPath + File.separator }.getOrNull()
            ?: return StorageStats(0, 0L, 0, 0L)
        val referenced = context.getSharedPreferences("tsdb_subtitles", Context.MODE_PRIVATE).all.values
            .filterIsInstance<String>()
            .flatMap { raw ->
                val array = runCatching { JSONArray(raw) }.getOrNull() ?: return@flatMap emptyList()
                (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)?.optString("path")?.takeIf { it.isNotBlank() }
                        ?.let { path -> runCatching { File(path).canonicalPath }.getOrNull() }
                }
            }.toSet()
        val files = root.listFiles()?.filter { it.isFile && !isTemporarySubtitleFile(it) }.orEmpty().filter {
            runCatching { it.canonicalPath.startsWith(rootPath) }.getOrDefault(false)
        }
        val orphaned = files.filter { file ->
            runCatching { file.canonicalPath !in referenced }.getOrDefault(false)
        }
        return StorageStats(files.size, files.sumOf { it.length() }, orphaned.size, orphaned.sumOf { it.length() })
    }

    /** Deletes only unreferenced regular files under the dedicated TSDB cache directory. */
    fun cleanupOrphanedFiles(context: Context): Int {
        val root = File(context.filesDir, "subtitles/tsdb")
        val rootPath = runCatching { root.canonicalPath + File.separator }.getOrNull() ?: return 0
        val referenced = context.getSharedPreferences("tsdb_subtitles", Context.MODE_PRIVATE).all.values
            .filterIsInstance<String>()
            .flatMap { raw ->
                val array = runCatching { JSONArray(raw) }.getOrNull() ?: return@flatMap emptyList()
                (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)?.optString("path")?.takeIf { it.isNotBlank() }
                        ?.let { path -> runCatching { File(path).canonicalPath }.getOrNull() }
                }
            }.toSet()
        return root.listFiles()?.count { file ->
            val canonical = runCatching { file.canonicalPath }.getOrNull()
            file.isFile && !isTemporarySubtitleFile(file) && canonical != null &&
                canonical.startsWith(rootPath) && canonical !in referenced &&
                runCatching { file.delete() }.getOrDefault(false)
        } ?: 0
    }

    fun saved(context: Context, videoId: VideoId): List<SubtitleFile> {
        val raw = context.getSharedPreferences("tsdb_subtitles", Context.MODE_PRIVATE)
            .getString(storageKey(videoId), null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            val path = item.optString("path")
            val file = File(path)
            if (!file.isFile || file.length() == 0L) return@mapNotNull null
            SubtitleFile("file://${file.absolutePath}", file.absolutePath, item.optString("language", "und"), "vtt", item.optString("release"), item.optBoolean("hi"))
        }
    }

    /** Removes one saved subtitle entry and its app-private file, without touching other titles. */
    fun removeSaved(context: Context, videoId: VideoId, subtitle: SubtitleFile): Boolean {
        val preferences = context.getSharedPreferences("tsdb_subtitles", Context.MODE_PRIVATE)
        val key = storageKey(videoId)
        val current = saved(context, videoId)
        val targetPath = runCatching { File(subtitle.localPath).canonicalPath }.getOrNull() ?: return false
        val subtitleDir = File(context.filesDir, "subtitles/tsdb").canonicalFile
        val target = File(targetPath)
        val allowedRoot = subtitleDir.path + File.separator
        if (!targetPath.startsWith(allowedRoot)) return false

        val remaining = current.filterNot {
            runCatching { File(it.localPath).canonicalPath }.getOrNull() == targetPath
        }
        val array = JSONArray()
        remaining.forEach { file ->
            array.put(JSONObject().put("path", file.localPath).put("language", file.language)
                .put("release", file.releaseName).put("hi", file.hearingImpaired))
        }
        preferences.edit().putString(key, array.toString()).apply()

        // A TSDB file can be referenced by more than one title; keep it while any
        // other saved-title index still points to the same canonical path.
        val referencedElsewhere = preferences.all.any { (otherKey, value) ->
            if (otherKey == key || value !is String) false else {
                val otherArray = runCatching { JSONArray(value) }.getOrNull()
                otherArray != null && (0 until otherArray.length()).any { index ->
                    val otherPath = otherArray.optJSONObject(index)?.optString("path").orEmpty()
                    runCatching { File(otherPath).canonicalPath }.getOrNull() == targetPath
                }
            }
        }
        if (!referencedElsewhere && target.isFile) target.delete()
        return true
    }

    private fun persistSaved(context: Context, videoId: VideoId, files: List<SubtitleFile>) {
        // A new search must not erase subtitles the user downloaded earlier for this title.
        val mergedFiles = mergeSavedSubtitles(saved(context, videoId), files)
        val array = JSONArray()
        mergedFiles.forEach { file ->
            array.put(JSONObject().put("path", file.localPath).put("language", file.language)
                .put("release", file.releaseName).put("hi", file.hearingImpaired))
        }
        context.getSharedPreferences("tsdb_subtitles", Context.MODE_PRIVATE).edit()
            .putString(storageKey(videoId), array.toString()).apply()
    }

    private fun storageKey(videoId: VideoId): String = MessageDigest.getInstance("SHA-256")
        .digest(videoId.toString().toByteArray()).joinToString("") { "%02x".format(it) }

    suspend fun fetchSubtitleForVideo(videoId: VideoId, lang: String): Result<SubtitleFile> = withContext(Dispatchers.IO) {
        val context = appContext ?: return@withContext Result.failure(IllegalStateException("Create SubtitleRepository with an application Context"))
        runCatching {
            val results = searchAndDownload(context, videoId, lang, 20)
            results.firstOrNull() ?: throw IllegalStateException("No matching subtitle found")
        }
    }

    suspend fun fetchSubtitleForVideo(context: Context, videoId: VideoId, lang: String): Result<SubtitleFile> =
        SubtitleRepository(api, cacheTtlMs, context.applicationContext).fetchSubtitleForVideo(videoId, lang)
}
