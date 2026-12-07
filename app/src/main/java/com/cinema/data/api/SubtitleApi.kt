package com.cinema.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SubtitleResult(
    val name     : String,
    val language : String,
    val url      : String,
)

object SubtitleApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    /**
     * Fetch subtitle list from subdl.com.
     * tmdbId: numeric TMDB id
     * lang: "fa", "en", "ar", "tr" etc.
     * isTv: for series
     * season/episode: for series episodes
     */
    suspend fun search(
        tmdbId  : String,
        lang    : String,
        isTv    : Boolean,
        season  : Int = 1,
        episode : Int = 1,
    ): List<SubtitleResult> = withContext(Dispatchers.IO) {
        runCatching {
            val type   = if (isTv) "tv" else "movie"
            val epPart = if (isTv) "&season_number=$season&episode_number=$episode" else ""
            val url    = "https://api.subdl.com/api/v1/subtitles?api_key=SDAPI&tmdb_id=$tmdbId&type=$type&languages=$lang$epPart"

            val req  = Request.Builder().url(url).build()
            val body = client.newCall(req).execute().use { it.body?.string() ?: "" }
            val json = JSONObject(body)
            val arr  = json.optJSONArray("subtitles") ?: return@runCatching emptyList()

            (0 until arr.length()).map { i ->
                val item = arr.getJSONObject(i)
                SubtitleResult(
                    name     = item.optString("release_name", "Subtitle ${i + 1}"),
                    language = item.optString("language", lang),
                    url      = "https://dl.subdl.com" + item.optString("url"),
                )
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Download SRT content and convert to VTT for WebView injection.
     */
    suspend fun downloadVtt(subtitleUrl: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val req  = Request.Builder().url(subtitleUrl).build()
            val srt  = client.newCall(req).execute().use { it.body?.string() ?: "" }
            srtToVtt(srt)
        }.getOrNull()
    }

    private fun srtToVtt(srt: String): String {
        val sb = StringBuilder("WEBVTT\n\n")
        val blocks = srt.trim().split(Regex("\\r?\\n\\r?\\n"))
        for (block in blocks) {
            val lines = block.trim().lines()
            if (lines.size < 3) continue
            // skip index line
            val timeLine = lines.firstOrNull { it.contains("-->") } ?: continue
            val textLines = lines.dropWhile { !it.contains("-->") }.drop(1)
            sb.append(timeLine.replace(",", ".")).append("\n")
            textLines.forEach { sb.append(it).append("\n") }
            sb.append("\n")
        }
        return sb.toString()
    }

    /**
     * JavaScript to inject a VTT subtitle track into an existing HTML5 video element.
     * Call this via WebView.evaluateJavascript() after page load.
     */
    fun buildInjectJs(vttContent: String, lang: String): String {
        val escaped = vttContent
            .replace("\\", "\\\\")
            .replace("`", "\\`")
            .replace("$", "\\$")
        return """
            (function() {
                const video = document.querySelector('video');
                if (!video) return;
                
                // remove old tracks
                const old = video.querySelector('track[data-injected]');
                if (old) old.remove();
                
                const blob = new Blob([`$escaped`], { type: 'text/vtt' });
                const url  = URL.createObjectURL(blob);
                const track = document.createElement('track');
                track.kind    = 'subtitles';
                track.label   = '$lang';
                track.srclang = '$lang';
                track.src     = url;
                track.default = true;
                track.setAttribute('data-injected', '1');
                video.appendChild(track);
                
                // force show
                if (video.textTracks.length > 0) {
                    for (let i = 0; i < video.textTracks.length; i++) {
                        video.textTracks[i].mode = i === video.textTracks.length - 1 ? 'showing' : 'hidden';
                    }
                }
            })();
        """.trimIndent()
    }
}
