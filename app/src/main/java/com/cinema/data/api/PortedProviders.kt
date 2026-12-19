package com.cinema.data.api

// Ported from CinePro core (TypeScript) into the Android app.
// Providers in this file: Icefy, Popr, VidSrc.
// This file replaces the earlier IcefyClient.kt (delete that file).

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.cinema.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

/** Subtitle returned by a ported provider. */
data class PortedSubtitle(val url: String, val label: String)

/** Result of a ported provider: playable sources plus any subtitles. */
data class PortedSourcesResult(
    val sources: List<CineProResolvedSource>,
    val subtitles: List<PortedSubtitle>
)

private const val PORTED_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/150 Safari/537.36"

private val portedClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(35, TimeUnit.SECONDS)
    .callTimeout(45, TimeUnit.SECONDS)
    .build()

private fun validTmdb(id: String): String {
    require(id.matches(Regex("\\d{1,20}"))) { "شناسه TMDB معتبر نیست." }
    return id
}

private fun validEpisode(season: Int, episode: Int) {
    require(season in 0..99 && episode in 1..9999) { "فصل یا قسمت معتبر نیست." }
}

/** Fetches a URL with headers; returns (code, body). Body is empty on failure. */
private fun getText(url: String, headers: Map<String, String>): Pair<Int, String> {
    val builder = Request.Builder().url(url)
    headers.forEach { (k, v) -> builder.header(k, v) }
    portedClient.newCall(builder.get().build()).execute().use { response ->
        return response.code to response.body?.string().orEmpty()
    }
}

// ---------------------------------------------------------------------------
// Icefy (streams.icefy.top)
// ---------------------------------------------------------------------------

object PortedIcefy {
    private const val BASE_URL = "https://streams.icefy.top"
    private val headers = mapOf(
        "User-Agent" to PORTED_UA,
        "Accept" to "application/json, text/javascript, */*; q=0.01",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$BASE_URL/",
        "Origin" to BASE_URL
    )

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                val apiUrl = if (isTv) {
                    validEpisode(season, episode)
                    "$BASE_URL/tv/$tmdbId/$season/$episode"
                } else {
                    "$BASE_URL/movie/$tmdbId"
                }
                val (code, body) = getText(apiUrl, headers)
                check(code in 200..299) {
                    "Icefy پاسخ نداد (HTTP $code)." +
                        if (code == 403) " احتمالاً توسط Cloudflare مسدود شده است." else ""
                }
                val stream = JSONObject(body).optString("stream").trim()
                check(stream.isNotEmpty()) { "Icefy لینک پخش برنگرداند." }
                val parsed = stream.toHttpUrlOrNull()
                check(parsed != null && parsed.isHttps) { "Icefy لینک HTTPS قابل پخش ارائه نکرد." }

                PlaybackRequestHeaders.register(stream, headers)
                PortedSourcesResult(
                    sources = listOf(
                        CineProResolvedSource(
                            id = "icefy", provider = "Icefy", quality = "1080", type = "hls", url = stream
                        )
                    ),
                    subtitles = emptyList()
                )
            }
        }
}

// ---------------------------------------------------------------------------
// Popr (popr.ink): asks several mirror servers in parallel, keeps only the
// streams that really return video (mp4) or a playable HLS playlist.
// ---------------------------------------------------------------------------

object PortedPopr {
    private const val BASE_URL = "https://popr.ink"
    private val baseHeaders = mapOf(
        "User-Agent" to PORTED_UA,
        "Referer" to "$BASE_URL/"
    )
    private val servers = listOf(
        "default", "catflix", "hexa", "Gama", "Liligoon",
        "Sigma", "Prime", "Alfa", "Lamda", "ynx_vidsrc"
    )
    private val invalidQualities = setOf("Hindi", "English", "MAIN")
    private val languageQualities = setOf("Hindi", "English")

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                if (isTv) validEpisode(season, episode)

                val picked = coroutineScope {
                    servers.map { server ->
                        async(Dispatchers.IO) { runCatching { fetchServer(tmdbId, isTv, season, episode, server) }.getOrNull() }
                    }.awaitAll().filterNotNull()
                }

                val sources = picked.map { it.source }
                val subtitles = picked.flatMap { it.subtitles }.distinctBy { it.url }
                check(sources.isNotEmpty()) { "Popr هیچ لینک قابل پخشی پیدا نکرد." }
                PortedSourcesResult(sources, subtitles)
            }
        }

    private data class Picked(val source: CineProResolvedSource, val subtitles: List<PortedSubtitle>)

    private fun fetchServer(tmdbId: String, isTv: Boolean, season: Int, episode: Int, server: String): Picked? {
        val url = buildString {
            append("$BASE_URL/api/vidnest?id=$tmdbId&type=${if (isTv) "tv" else "movie"}")
            if (isTv) append("&server=$server&season=$season&episode=$episode")
            else if (server != "default") append("&server=$server")
        }
        val (code, body) = getText(url, baseHeaders)
        if (code != 200) return null

        val results = JSONObject(body).optJSONArray("results") ?: return null
        val first = results.optJSONObject(0) ?: return null
        val streams = first.optJSONArray("streams") ?: return null
        val stream = streams.optJSONObject(0) ?: return null
        val streamUrl = stream.optString("url").trim()
        if (streamUrl.isEmpty()) return null

        val streamHeaders = stream.optJSONObject("headers")?.toStringMap().orEmpty()
        val (valid, type) = checkStreamType(streamUrl, streamHeaders) ?: return null
        if (!valid) return null

        val quality = stream.optString("quality")
        val proxyHeaders = baseHeaders + streamHeaders
        PlaybackRequestHeaders.register(streamUrl, proxyHeaders)

        val label = if (quality in languageQualities) quality else "English"
        val source = CineProResolvedSource(
            id = "popr_$server",
            provider = "Popr",
            quality = if (quality in invalidQualities || quality.isEmpty()) "auto" else quality,
            type = type,
            url = streamUrl
        )
        return Picked(source, first.optJSONArray("subtitles").toSubtitles(label))
    }

    /** Returns (isValid, type) or null when the request itself fails. */
    private fun checkStreamType(url: String, headers: Map<String, String>): Pair<Boolean, String>? {
        return try {
            val builder = Request.Builder().url(url)
                .header("User-Agent", baseHeaders["User-Agent"] ?: PORTED_UA)
                .header("Referer", baseHeaders["Referer"] ?: "$BASE_URL/")
            headers.forEach { (k, v) -> builder.header(k, v) }
            val shortClient = portedClient.newBuilder()
                .callTimeout(5, TimeUnit.SECONDS).build()
            shortClient.newCall(builder.get().build()).execute().use { res ->
                if (!res.isSuccessful) return false to "mp4"
                val contentType = res.header("Content-Type").orEmpty()
                if (contentType.contains("video/mp4") || contentType.contains("video/webm")) {
                    return true to "mp4"
                }
                val text = res.body?.string().orEmpty().trim()
                when {
                    text.startsWith("#EXTM3U") -> {
                        val segments = text.lines().map { it.trim() }.count { it.isNotEmpty() && !it.startsWith("#") }
                        (segments > 0) to "hls"
                    }
                    text.lowercase().let { it.contains("<!doctype html>") || it.contains("<html") } -> false to "mp4"
                    else -> true to "mp4"
                }
            }
        } catch (_: Exception) {
            false to "mp4"
        }
    }

    private fun JSONObject.toStringMap(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        keys().forEach { key -> out[key] = optString(key) }
        return out
    }

    private fun JSONArray?.toSubtitles(defaultLabel: String): List<PortedSubtitle> {
        if (this == null) return emptyList()
        val out = mutableListOf<PortedSubtitle>()
        for (i in 0 until length()) {
            val sub = optJSONObject(i) ?: continue
            val subUrl = sub.optString("url").trim()
            if (subUrl.isEmpty()) continue
            out += PortedSubtitle(url = subUrl, label = sub.optString("lang").ifBlank { defaultLabel })
        }
        return out
    }
}

// ---------------------------------------------------------------------------
// VidSrc (vsembed.ru): three page hops, then the m3u8 is read from the player
// script. Pure HTTP + regex, no browser needed.
// ---------------------------------------------------------------------------

object PortedVidSrc {
    private const val BASE_URL = "https://vsembed.ru/"
    private val headers = mapOf("User-Agent" to PORTED_UA, "Referer" to BASE_URL)
    private val streamHeaders = mapOf(
        "User-Agent" to PORTED_UA,
        "Referer" to "https://cloudnestra.com/",
        "Origin" to "https://cloudnestra.com"
    )

    private val iframeRegex = Regex("""<iframe[^>]*\s+src=["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
    private val srcRegex = Regex("""src:\s*['"]([^'"]+)['"]""", RegexOption.IGNORE_CASE)
    private val fileRegex = Regex("""file\s*:\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val orRegex = Regex("""\s+or\s+""", RegexOption.IGNORE_CASE)
    private val domains = linkedMapOf(
        "{v1}" to "neonhorizonworkshops.com",
        "{v2}" to "wanderlynest.com",
        "{v3}" to "orchidpixelgardens.com",
        "{v4}" to "cloudnestra.com"
    )

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                val pageUrl = if (isTv) {
                    validEpisode(season, episode)
                    "${BASE_URL}embed/tv?tmdb=$tmdbId&season=$season&episode=$episode"
                } else {
                    "${BASE_URL}embed/movie?tmdb=$tmdbId"
                }

                val html = fetchPage(pageUrl) ?: fail("Failed to fetch page")
                val secondUrl = iframeRegex.find(html)?.groupValues?.get(1) ?: fail("Invalid or expired token")

                val secondHtml = fetchPage(secondUrl) ?: fail("Failed to fetch stream page")
                val thirdUrl = resolveThird(secondHtml, secondUrl) ?: fail("Failed to extract stream URL")

                val thirdHtml = fetchPage(thirdUrl) ?: fail("Failed to fetch final stream page")
                val m3u8s = extractM3u8(thirdHtml) ?: fail("Failed to extract m3u8 URLs")

                val sources = m3u8s.map { url ->
                    PlaybackRequestHeaders.register(url, streamHeaders)
                    CineProResolvedSource(
                        id = "vidsrc_${url.hashCode()}",
                        provider = "VidSrc",
                        quality = "Auto",
                        type = "hls",
                        url = url
                    )
                }
                PortedSourcesResult(sources, emptyList())
            }
        }

    private fun fail(message: String): Nothing = throw IllegalStateException(
        "VidSrc: $message. VidSrc ممکن است VPN را مسدود کند؛ اگر VPN روشن است، خاموشش کنید."
    )

    private fun fetchPage(rawUrl: String): String? {
        val url = if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
        return runCatching {
            val (code, body) = getText(url, headers)
            if (code == 200) body else null
        }.getOrNull()
    }

    private fun resolveThird(html: String, secondUrl: String): String? {
        val rel = srcRegex.find(html)?.groupValues?.get(1) ?: return null
        val base = if (secondUrl.startsWith("//")) "https:$secondUrl" else secondUrl
        return runCatching { URI(base).resolve(rel).toString() }.getOrNull()
    }

    private fun extractM3u8(html: String): List<String>? {
        val fileField = fileRegex.find(html)?.groupValues?.get(1) ?: return null
        val urls = fileField.split(orRegex).map { template ->
            var url = template
            domains.forEach { (placeholder, domain) -> url = url.replace(placeholder, domain) }
            url
        }.filter { !it.contains('{') && !it.contains('}') }
        return urls.takeIf { it.isNotEmpty() }
    }
}

// ---------------------------------------------------------------------------
// VixSrc (vixsrc.to): API gives an embed path, the embed page holds a signed
// token and playlist URL, and the HLS master playlist lists the variants.
// ---------------------------------------------------------------------------

object PortedVixSrc {
    private const val BASE_URL = "https://vixsrc.to"
    private val headers = mapOf(
        "User-Agent" to PORTED_UA,
        "Referer" to "$BASE_URL/",
        "Origin" to BASE_URL
    )

    private val tokenRegex = Regex("""token["']\s*:\s*["']([^"']+)""")
    private val expiresRegex = Regex("""expires["']\s*:\s*["']([^"']+)""")
    private val playlistRegex = Regex("""url\s*:\s*["']([^"']+)""")
    private val variantRegex = Regex("""#EXT-X-STREAM-INF:[^\n]*RESOLUTION=\d+x(\d+)[^\n]*\n([^\n]+)""")

    private data class VixToken(val token: String, val expires: String, val playlist: String)

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                val pageUrl = if (isTv) {
                    validEpisode(season, episode)
                    "$BASE_URL/api/tv/$tmdbId/$season/$episode"
                } else {
                    "$BASE_URL/api/movie/$tmdbId"
                }

                val apiBody = getBody(pageUrl) ?: error("VixSrc: API درخواست را رد کرد.")
                val src = JSONObject(apiBody).optString("src").trim()
                check(src.isNotEmpty()) { "VixSrc: مسیر صفحه‌ی پخش در پاسخ نبود." }

                val html = getBody(BASE_URL + src) ?: error("VixSrc: صفحه‌ی دوم پخش باز نشد.")
                val token = extractToken(html) ?: error("VixSrc: توکن نامعتبر یا منقضی است.")

                val separator = if (token.playlist.contains('?')) "&" else "?"
                val masterUrl = "${token.playlist}${separator}token=${token.token}&expires=${token.expires}&h=1"

                val playlist = getBody(masterUrl, mapOf("Referer" to pageUrl))
                    ?: error("VixSrc: playlist دریافت نشد.")

                val variants = variantRegex.findAll(playlist)
                    .map { it.groupValues[1].toInt() }
                    .toList()
                check(variants.isNotEmpty()) { "VixSrc: هیچ کیفیتی در playlist پیدا نشد." }
                val best = variants.max()

                PlaybackRequestHeaders.register(masterUrl, headers + mapOf("Referer" to pageUrl))
                PortedSourcesResult(
                    sources = listOf(
                        CineProResolvedSource(
                            id = "vixsrc",
                            provider = "VixSrc",
                            quality = "${best}p",
                            type = "hls",
                            url = masterUrl
                        )
                    ),
                    // The TypeScript version disabled subtitle parsing ("Doesn't work"), so none are returned.
                    subtitles = emptyList()
                )
            }
        }

    private fun getBody(url: String, extra: Map<String, String> = emptyMap()): String? = runCatching {
        val (code, body) = getText(url, headers + extra)
        if (code == 200) body else null
    }.getOrNull()

    private fun extractToken(html: String): VixToken? {
        val token = tokenRegex.find(html)?.groupValues?.get(1) ?: return null
        val expires = expiresRegex.find(html)?.groupValues?.get(1) ?: return null
        val playlist = playlistRegex.find(html)?.groupValues?.get(1) ?: return null
        if (isExpired(expires)) return null
        return VixToken(token, expires, playlist)
    }

    /** Same rule as the TypeScript version: a non-numeric expiry is not treated as expired. */
    private fun isExpired(expires: String): Boolean {
        val seconds = expires.toLongOrNull() ?: return false
        return seconds * 1000 - 60_000 < System.currentTimeMillis()
    }
}

// ---------------------------------------------------------------------------
// VidRock (vidrock.net): the item id is AES-CBC encrypted with a fixed key,
// the API returns a map of streams, and some streams need one extra hop.
// ---------------------------------------------------------------------------

object PortedVidRock {
    private const val BASE_URL = "https://vidrock.net/"
    private const val SUB_BASE_URL = "https://sub.vdrk.site"
    private const val PROXY_PREFIX = "https://proxy.vidrock.store/"
    private const val PASSPHRASE = "x7k9mPqT2rWvY8zA5bC3nF6hJ2lK4mN9"

    private val headers = mapOf(
        "User-Agent" to PORTED_UA,
        "Accept" to "application/json, text/javascript, */*; q=0.01",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to BASE_URL,
        "Origin" to BASE_URL
    )

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                if (isTv) validEpisode(season, episode)

                val itemId = if (isTv) "${tmdbId}_${season}_${episode}" else tmdbId
                val type = if (isTv) "tv" else "movie"
                val pageUrl = "${BASE_URL}api/$type/${encryptItemId(itemId)}"

                val body = getBody(pageUrl) ?: error("VidRock: صفحه‌ی منابع باز نشد.")
                val streams = JSONObject(body)

                val sources = mutableListOf<CineProResolvedSource>()
                val keys = streams.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val stream = streams.optJSONObject(key) ?: continue
                    val streamUrl = stream.optString("url").takeIf { it.isNotBlank() && it != "null" } ?: continue
                    val language = stream.optString("language", "")
                    if (streamUrl.contains("hls2.vdrk.site")) {
                        sources += expandCdn(streamUrl, key)
                    } else {
                        val streamHeaders = if (streamUrl.contains("67streams")) {
                            mapOf("Referer" to BASE_URL, "Origin" to BASE_URL.trimEnd('/'))
                        } else {
                            headers
                        }
                        PlaybackRequestHeaders.register(streamUrl, streamHeaders)
                        sources += CineProResolvedSource(
                            id = "vidrock_$key",
                            provider = "VidRock",
                            quality = "1080",
                            type = "hls",
                            url = streamUrl
                        )
                    }
                }

                check(sources.isNotEmpty()) { "VidRock هیچ منبعی برنگرداند." }
                PortedSourcesResult(sources, fetchSubtitles(isTv, tmdbId, season, episode))
            }
        }

    /** The hls2 hop returns a list of resolutions; unwrap the proxy prefix when present. */
    private fun expandCdn(hopUrl: String, key: String): List<CineProResolvedSource> {
        val body = getBody(hopUrl) ?: return emptyList()
        val arr = runCatching { JSONArray(body) }.getOrNull() ?: return emptyList()
        val proxyHeaders = mapOf(
            "User-Agent" to PORTED_UA,
            "Referer" to "https://lok-lok.cc/",
            "Origin" to "https://lok-lok.cc/"
        )
        val out = mutableListOf<CineProResolvedSource>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val raw = obj.optString("url").takeIf { it.isNotBlank() } ?: continue
            val finalUrl = if (raw.startsWith(PROXY_PREFIX)) {
                // Same as JavaScript decodeURIComponent: '+' stays '+', not a space.
                val encoded = raw.removePrefix(PROXY_PREFIX).removePrefix("/")
                java.net.URLDecoder.decode(encoded.replace("+", "%2B"), "UTF-8")
            } else {
                raw
            }
            val resolution = obj.optString("resolution")
            PlaybackRequestHeaders.register(finalUrl, proxyHeaders)
            out += CineProResolvedSource(
                id = "vidrock_${key}_$i",
                provider = "VidRock",
                quality = "${resolution}p",
                type = if (raw.contains(".mp4")) "mp4" else "hls",
                url = finalUrl
            )
        }
        return out
    }

    private fun fetchSubtitles(isTv: Boolean, tmdbId: String, season: Int, episode: Int): List<PortedSubtitle> {
        val url = if (isTv) "$SUB_BASE_URL/v2/tv/$tmdbId/$season/$episode" else "$SUB_BASE_URL/v2/movie/$tmdbId"
        return runCatching {
            val body = getBody(url, mapOf("Referer" to BASE_URL)) ?: return emptyList()
            val arr = JSONArray(body)
            (0 until arr.length()).mapNotNull { i ->
                val sub = arr.optJSONObject(i) ?: return@mapNotNull null
                val file = sub.optString("file").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                PortedSubtitle(url = file, label = sub.optString("label", "Unknown"))
            }
        }.getOrDefault(emptyList())
    }

    private fun getBody(url: String, extra: Map<String, String> = emptyMap()): String? = runCatching {
        val (code, body) = getText(url, headers + extra)
        if (code == 200) body else null
    }.getOrNull()

    /** AES-256-CBC with the passphrase as key and its first 16 characters as IV, then URL-safe base64. */
    private fun encryptItemId(itemId: String): String {
        val key = javax.crypto.spec.SecretKeySpec(PASSPHRASE.toByteArray(Charsets.UTF_8), "AES")
        val iv = javax.crypto.spec.IvParameterSpec(PASSPHRASE.substring(0, 16).toByteArray(Charsets.UTF_8))
        val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key, iv)
        val encrypted = cipher.doFinal(itemId.toByteArray(Charsets.UTF_8))
        return java.util.Base64.getEncoder().encodeToString(encrypted)
            .replace('+', '-').replace('/', '_').replace("=", "")
    }
}

// ---------------------------------------------------------------------------
// StreamMafia / MafiaEmbed (player.nhdapi.com): session cookie + token, then
// an AES-256-GCM encrypted JSON payload that may point to more "switch" files.
// ---------------------------------------------------------------------------

object PortedStreamMafia {
    private const val BASE_URL = "https://player.nhdapi.com"
    private const val KEY_SECRET = "Z9#rL!v2K*5qP&7mXw"

    private val baseHeaders = mapOf(
        "User-Agent" to PORTED_UA,
        "Accept" to "application/json, text/javascript, */*; q=0.01",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$BASE_URL/",
        "Origin" to BASE_URL
    )
    private val variantRegex = Regex("""RESOLUTION=\d+x(\d+)[^\n]*\n([^\n]+)""")

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                if (isTv) validEpisode(season, episode)

                val cookie = fetchSessionCookie(tmdbId) ?: fallbackCookie(tmdbId)
                Thread.sleep(100)
                val token = fetchToken(cookie, tmdbId) ?: error("MafiaEmbed: توکن دسترسی گرفته نشد.")
                val headers = baseHeaders + mapOf(
                    "Cookie" to cookie,
                    "x-api-token" to token,
                    "x-content-id" to tmdbId
                )

                val pageUrl = if (isTv) {
                    "$BASE_URL/api/?tv=$tmdbId&season=$season&episode=$episode"
                } else {
                    "$BASE_URL/api/movie/?id=$tmdbId"
                }
                val payload = getJson(pageUrl, headers) ?: error("MafiaEmbed: پاسخ API نامعتبر بود.")
                val api = decryptPayload(payload)

                val sources = mutableListOf<CineProResolvedSource>()
                sources += extractSources(api, "main")

                // "switches" are other files for the same title (other languages / uploads).
                val switches = api.optJSONArray("switches")
                if (switches != null) {
                    for (i in 0 until switches.length()) {
                        val fileCode = switches.optJSONObject(i)?.optString("file_code")?.takeIf { it.isNotBlank() } ?: continue
                        val sw = getJson("$BASE_URL/api/source/$fileCode", headers) ?: continue
                        sources += extractSources(decryptPayload(sw), fileCode)
                    }
                }

                check(sources.isNotEmpty()) { "MafiaEmbed هیچ منبع قابل پخشی برنگرداند." }
                PortedSourcesResult(sources.distinctBy { it.url }, emptyList())
            }
        }

    private fun fetchSessionCookie(tmdbId: String): String? = runCatching {
        val builder = Request.Builder().url("$BASE_URL/api/session")
        baseHeaders.forEach { (k, v) -> builder.header(k, v) }
        builder.header("x-content-id", tmdbId)
        val req = builder.post(ByteArray(0).toRequestBody(null)).build()
        portedClient.newCall(req).execute().use { res ->
            res.headers("Set-Cookie").firstOrNull()?.substringBefore(';')?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    /** Same fallback as the TypeScript version: a base64 JSON session cookie. */
    private fun fallbackCookie(tmdbId: String): String {
        val json = """{"id":$tmdbId,"iat":${System.currentTimeMillis() / 1000}}"""
        val b64 = java.util.Base64.getEncoder().encodeToString(json.toByteArray(Charsets.UTF_8))
        return "vid_session=$b64"
    }

    private fun fetchToken(cookie: String, tmdbId: String): String? = runCatching {
        val body = getJson("$BASE_URL/api/token", baseHeaders + mapOf("Cookie" to cookie, "x-content-id" to tmdbId))
        body?.optString("token")?.takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun getJson(url: String, headers: Map<String, String>): JSONObject? = runCatching {
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        portedClient.newCall(builder.get().build()).execute().use { res ->
            if (res.code != 200) null else JSONObject(res.body?.string().orEmpty())
        }
    }.getOrNull()

    /** AES-256-GCM with key = SHA-256(secret). Java expects the tag appended to the ciphertext. */
    private fun decryptPayload(payload: JSONObject): JSONObject {
        val iv = java.util.Base64.getDecoder().decode(payload.getString("iv"))
        val tag = java.util.Base64.getDecoder().decode(payload.getString("tag"))
        val data = java.util.Base64.getDecoder().decode(payload.getString("data"))
        val key = java.security.MessageDigest.getInstance("SHA-256")
            .digest(KEY_SECRET.toByteArray(Charsets.UTF_8))
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(key, "AES"),
            javax.crypto.spec.GCMParameterSpec(128, iv)
        )
        val plain = cipher.doFinal(data + tag)
        return JSONObject(String(plain, Charsets.UTF_8))
    }

    private fun extractSources(api: JSONObject, label: String): List<CineProResolvedSource> {
        val stream = api.optJSONObject("stream") ?: return emptyList()
        val out = mutableListOf<CineProResolvedSource>()

        val hls = stream.optString("hls_streaming").trim()
        if (hls.startsWith("https://") || hls.startsWith("http://")) {
            PlaybackRequestHeaders.register(hls, baseHeaders)
            out += CineProResolvedSource(
                id = "streammafia_hls_$label",
                provider = "MafiaEmbed",
                quality = parseHlsQuality(hls),
                type = "hls",
                url = hls
            )
        }

        val downloads = stream.optJSONArray("download")
        if (downloads != null) {
            for (i in 0 until downloads.length()) {
                val d = downloads.optJSONObject(i) ?: continue
                val url = d.optString("url").trim()
                if (!url.startsWith("https://") && !url.startsWith("http://")) continue
                PlaybackRequestHeaders.register(url, baseHeaders)
                out += CineProResolvedSource(
                    id = "streammafia_dl_${label}_$i",
                    provider = "MafiaEmbed",
                    quality = d.optString("quality", "auto").ifBlank { "auto" },
                    type = if (url.contains(".m3u8")) "hls" else "mp4",
                    url = url
                )
            }
        }
        return out
    }

    private fun parseHlsQuality(url: String): String = runCatching {
        val text = getText(url, baseHeaders + mapOf("Referer" to "$BASE_URL/")).second
        val best = variantRegex.findAll(text).map { it.groupValues[1].toInt() }.maxOrNull()
        best?.toString() ?: "auto"
    }.getOrDefault("auto")
}

// ---------------------------------------------------------------------------
// CineSu (cine.su): the HLS master URL is built directly from the TMDB id.
// URL building lives in CineSuClient; this only wraps it as a provider.
// ---------------------------------------------------------------------------

object PortedCineSu {
    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = if (isTv) CineSuClient.tvUrl(tmdbId, season, episode) else CineSuClient.movieUrl(tmdbId)
                val stream = url ?: error("CineSu: شناسه یا شماره‌ی قسمت معتبر نیست.")
                PortedSourcesResult(
                    sources = listOf(
                        CineProResolvedSource(
                            id = "cinesu",
                            provider = "CineSu",
                            quality = "auto",
                            type = "hls",
                            url = stream
                        )
                    ),
                    subtitles = emptyList()
                )
            }
        }
}

// ---------------------------------------------------------------------------
// VidZee (core.vidzee.wtf / player.vidzee.wtf): a key comes from /api-key and is
// decrypted with AES-GCM; every server's links are AES-CBC encrypted with that key.
// ---------------------------------------------------------------------------

object PortedVidZee {
    private const val BASE_URL = "https://core.vidzee.wtf"
    private const val PLAYER_URL = "https://player.vidzee.wtf"
    private const val KEY_SEED = "4f2a9c7d1e8b3a6f0d5c2e9a7b1f4d8c"
    private const val VIDZEE_UA =
        "Mozilla/5.0 (X11; Ubuntu; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.7051.98 Safari/537.36"

    private val headers = mapOf(
        "User-Agent" to VIDZEE_UA,
        "Accept" to "application/json, text/javascript, */*; q=0.01",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$PLAYER_URL/",
        "Origin" to PLAYER_URL
    )

    private data class ServerReply(val links: List<String>, val tracks: List<Pair<String, String>>, val number: Int)

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                if (isTv) validEpisode(season, episode)

                val decKey = fetchDecryptionKey() ?: error("VidZee: کلید رمزگشایی گرفته نشد.")

                val replies = coroutineScope {
                    (0 until 14).map { serverId ->
                        async(Dispatchers.IO) {
                            runCatching { fetchServer(tmdbId, serverId, isTv, season, episode) }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }
                check(replies.isNotEmpty()) { "VidZee: هیچ سروری پاسخ نداد." }

                val links = LinkedHashSet<String>()
                val subs = LinkedHashMap<String, PortedSubtitle>()
                for (reply in replies) {
                    for (raw in reply.links) {
                        decryptLink(raw, decKey)?.let { links += it }
                    }
                    for ((lang, url) in reply.tracks) {
                        val key = "${lang}_${reply.number}"
                        if (!subs.containsKey(key)) {
                            PlaybackRequestHeaders.register(url, headers)
                            subs[key] = PortedSubtitle(
                                url = url,
                                label = lang.replace(Regex("\\d+"), "").trim()
                            )
                        }
                    }
                }

                val sources = links.filter { it.startsWith("http") }.map { link ->
                    val linkHeaders = headersFor(link)
                    if (linkHeaders.isNotEmpty()) PlaybackRequestHeaders.register(link, linkHeaders)
                    CineProResolvedSource(
                        id = "vidzee_${link.hashCode()}",
                        provider = "VidZee",
                        quality = inferQuality(link),
                        type = "hls",
                        url = link
                    )
                }
                check(sources.isNotEmpty()) { "VidZee لینک قابل پخشی برنگرداند." }
                PortedSourcesResult(sources, subs.values.toList())
            }
        }

    private fun fetchServer(tmdbId: String, serverId: Int, isTv: Boolean, season: Int, episode: Int): ServerReply? {
        val url = buildString {
            append("$PLAYER_URL/api/server?id=$tmdbId&sr=$serverId")
            if (isTv) append("&ss=$season&ep=$episode")
        }
        val (code, body) = getText(url, headers)
        if (code != 200) return null
        val json = JSONObject(body)

        val links = mutableListOf<String>()
        json.optJSONArray("url")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.optString("link")?.takeIf { it.isNotBlank() }?.let { links += it }
            }
        }
        val tracks = mutableListOf<Pair<String, String>>()
        json.optJSONArray("tracks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                val lang = t.optString("lang")
                val trackUrl = t.optString("url")
                if (lang.isNotBlank() && trackUrl.isNotBlank()) tracks += lang to trackUrl
            }
        }
        val number = json.optJSONObject("serverInfo")?.optInt("number", serverId) ?: serverId
        return ServerReply(links, tracks, number)
    }

    private fun fetchDecryptionKey(): String? {
        val (code, body) = getText("$BASE_URL/api-key", headers)
        if (code != 200) return null
        val text = body.trim()
        if (text.isEmpty()) return null
        return deriveKey(text)
    }

    /** AES-GCM: the first 12 bytes are the IV, the next 16 the tag, the rest the ciphertext. */
    private fun deriveKey(encoded: String): String? {
        val bytes = runCatching { java.util.Base64.getMimeDecoder().decode(encoded) }.getOrNull() ?: return null
        if (bytes.size <= 28) return null
        val iv = bytes.copyOfRange(0, 12)
        val tag = bytes.copyOfRange(12, 28)
        val cipherText = bytes.copyOfRange(28, bytes.size)
        return runCatching {
            val keyBytes = java.security.MessageDigest.getInstance("SHA-256")
                .digest(KEY_SEED.toByteArray(Charsets.UTF_8))
            val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                javax.crypto.spec.SecretKeySpec(keyBytes, "AES"),
                javax.crypto.spec.GCMParameterSpec(128, iv)
            )
            String(cipher.doFinal(cipherText + tag), Charsets.UTF_8)
        }.getOrNull()
    }

    /** Outer base64 holds "ivBase64:cipherBase64"; AES-CBC with the key padded or cut to 32 bytes. */
    private fun decryptLink(encryptedData: String, key: String): String? {
        if (encryptedData.isBlank() || key.isBlank()) return null
        return runCatching {
            val decoder = java.util.Base64.getMimeDecoder()
            val outer = String(decoder.decode(encryptedData), Charsets.ISO_8859_1)
            val parts = outer.split(":")
            val iv = decoder.decode(parts[0])
            val cipherBytes = decoder.decode(parts[1])

            val keyBytes = ByteArray(32)
            val raw = key.toByteArray(Charsets.UTF_8)
            System.arraycopy(raw, 0, keyBytes, 0, minOf(32, raw.size))

            val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                javax.crypto.Cipher.DECRYPT_MODE,
                javax.crypto.spec.SecretKeySpec(keyBytes, "AES"),
                javax.crypto.spec.IvParameterSpec(iv)
            )
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun headersFor(link: String): Map<String, String> = when {
        link.contains("fast33lane") -> mapOf(
            "Referer" to "https://rapidairmax.site/",
            "Origin" to "https://rapidairmax.site"
        )
        link.contains("serversicuro.cc") -> emptyMap()
        else -> mapOf("Referer" to "$BASE_URL/", "User-Agent" to VIDZEE_UA)
    }

    /** The base framework's inferQuality is not in this repo; this reads the resolution from the link. */
    private fun inferQuality(link: String): String {
        val q = Regex("""(2160|1440|1080|720|480|360)p?""", RegexOption.IGNORE_CASE).find(link)?.groupValues?.get(1)
        return if (q != null) "${q}p" else "auto"
    }
}

// ---------------------------------------------------------------------------
// Tulnex (api.tulnex.com): each server returns a payload with four layers:
// PBKDF2 + AES-GCM, HMAC-SHA512 check, AES-CBC, then a binary-text XOR with a
// PBKDF2 key. Credit: the layer logic follows the vyla-entertainment cinezo source.
// ---------------------------------------------------------------------------

object PortedTulnex {
    private const val BASE_URL = "https://api.tulnex.com"
    private const val L1_KEY = "U24wMHBEMGcjTDFfWDBSX000c3QzckszeSEyMDI2c2V4"
    private const val L1_SALT = "eEs5IW1SMkBwTDUjblE4c2V4"
    private const val L3_KEY = "U24wMHBEMGcjTDNfQUVTX1MzY3VyM0szeUAyMDI2JHNleA=="
    private const val L4_KEY = "U24wMHBEMGcjTDRfSE1BQ19GMW40bFc0bGwjMjAyNiFzZXg="

    private val headers = mapOf(
        "User-Agent" to PORTED_UA,
        "accept" to "application/json, */*",
        "accept-language" to "en-US,en;q=0.9",
        "cache-control" to "no-cache"
    )

    private val servers = listOf(
        "onion", "vidzee", "icefy", "tik", "vaplayer", "vidfast-alpha", "uniquestream",
        "vidfast-mega", "vidfast-vrapid", "allmovies", "vidlink", "vidfast-vedge",
        "vidfast-vfast", "moviebox"
    )

    private data class TulnexStream(val url: String, val headers: Map<String, String>)

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                if (isTv) validEpisode(season, episode)

                val found = coroutineScope {
                    servers.map { server ->
                        async(Dispatchers.IO) {
                            runCatching { scrapeServer(server, tmdbId, isTv, season, episode) }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }

                val sources = found.distinctBy { it.url }.map { stream ->
                    if (stream.headers.isNotEmpty()) PlaybackRequestHeaders.register(stream.url, stream.headers)
                    CineProResolvedSource(
                        id = "tulnex_${stream.url.hashCode()}",
                        provider = "Tulnex",
                        quality = "auto",
                        type = if (stream.url.contains("mkv") || stream.url.contains("mp4")) "mp4" else "hls",
                        url = stream.url
                    )
                }
                check(sources.isNotEmpty()) { "Tulnex هیچ منبعی برنگرداند." }
                PortedSourcesResult(sources, emptyList())
            }
        }

    private fun scrapeServer(server: String, tmdbId: String, isTv: Boolean, season: Int, episode: Int): TulnexStream? {
        val url = if (isTv) "$BASE_URL/$server/tv/$tmdbId/$season/$episode" else "$BASE_URL/$server/movie/$tmdbId"
        val (code, body) = getText(url, headers)
        if (code !in 200..299) return null
        val json = JSONObject(body)
        if (!json.has("payload")) return null
        val decrypted = decryptPayload(json.getString("payload")) ?: return null
        return extractStream(decrypted)
    }

    // ---- four-layer decryption -------------------------------------------

    private fun b64(s: String): ByteArray = java.util.Base64.getMimeDecoder().decode(s)

    /** Same as Buffer.from(x, 'base64').toString() in the original. */
    private fun b64Text(s: String): String = String(b64(s), Charsets.UTF_8)

    private fun pbkdf2(pass: String, salt: ByteArray, iterations: Int, keyLen: Int, algo: String): ByteArray {
        val spec = javax.crypto.spec.PBEKeySpec(pass.toCharArray(), salt, iterations, keyLen * 8)
        return javax.crypto.SecretKeyFactory.getInstance(algo).generateSecret(spec).encoded
    }

    private fun decryptPayload(payload: String): JSONObject? = runCatching {
        val xorKey = pbkdf2(
            b64Text(L1_KEY),
            b64Text(L1_SALT).toByteArray(Charsets.UTF_8),
            50000, 32, "PBKDF2WithHmacSHA256"
        )
        val l4 = decodeL4(payload)
        val l3 = decodeL3(l4)
        val l2 = binaryDecode(l3)
        val text = xorDecrypt(l2, xorKey).trim()
        if (text.startsWith("{")) JSONObject(text) else null
    }.getOrNull()

    /** Layer 4: "hmacHex|base64payload"; the HMAC-SHA512 of the payload must match. */
    private fun decodeL4(data: String): String {
        val sep = data.indexOf('|')
        check(sep != -1) { "L4 no separator" }
        val receivedHmac = data.substring(0, sep)
        val payloadStr = String(b64(data.substring(sep + 1)), Charsets.UTF_8)

        val mac = javax.crypto.Mac.getInstance("HmacSHA512")
        val keyBytes = b64Text(L4_KEY).toByteArray(Charsets.UTF_8)
        mac.init(javax.crypto.spec.SecretKeySpec(keyBytes, "HmacSHA512"))
        val sig = mac.doFinal(payloadStr.toByteArray(Charsets.UTF_8))
        check(receivedHmac.equals(sig.joinToString("") { "%02x".format(it) }, ignoreCase = true)) { "L4 HMAC mismatch" }
        return payloadStr
    }

    /** Layer 3: "iv.salt.ciphertext" (base64 each); AES-CBC with a PBKDF2-SHA512 key. */
    private fun decodeL3(data: String): String {
        val parts = data.split(".")
        check(parts.size == 3) { "L3 invalid" }
        val iv = b64(parts[0])
        // The original passes atob(salt) (a byte string) through UTF-8, so mirror that exactly.
        val saltBytes = String(b64(parts[1]), Charsets.ISO_8859_1).toByteArray(Charsets.UTF_8)
        val keyBytes = pbkdf2(b64Text(L3_KEY), saltBytes, 100000, 32, "PBKDF2WithHmacSHA512")
        val cipher = javax.crypto.Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(keyBytes, "AES"),
            javax.crypto.spec.IvParameterSpec(iv)
        )
        return String(cipher.doFinal(b64(parts[2])), Charsets.UTF_8)
    }

    /** Layer 2: space-separated 8-bit binary groups, each one a character. */
    private fun binaryDecode(encoded: String): String {
        val binary = String(b64(encoded), Charsets.ISO_8859_1)
        return binary.split(" ").joinToString("") { (it.toIntOrNull(2) ?: 0).toChar().toString() }
    }

    /** Layer 1: hex string XOR-ed with a 32-byte key (repeated). */
    private fun xorDecrypt(hex: String, key: ByteArray): String {
        val src = ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toIntOrNull(16)?.toByte() ?: 0.toByte()
        }
        val out = ByteArray(src.size) { i -> (src[i].toInt() xor key[i % 32].toInt()).toByte() }
        return String(out, Charsets.UTF_8)
    }

    // ---- heuristic URL extraction (same order of checks as extractUrl) ----

    private fun JSONObject.str(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

    private fun JSONObject.headerMap(key: String): Map<String, String>? =
        optJSONObject(key)?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).mapNotNull { optJSONObject(it) }

    private fun qualityOf(o: JSONObject): Int = o.optString("quality").replace("p", "").toIntOrNull() ?: 0

    private fun wrap(url: String?, headers: Map<String, String>?): TulnexStream? {
        if (url.isNullOrBlank() || !url.contains("http")) return null
        return TulnexStream(url, headers ?: emptyMap())
    }

    private fun extractStream(d: JSONObject): TulnexStream? {
        val headers = d.headerMap("headers")

        for (key in listOf("url", "stream", "playlist", "streamUrl", "stream_url", "streaming_url", "video_url", "m3u8")) {
            val value = d.str(key)
            if (value != null && value.contains("http")) return wrap(value, headers)
        }

        d.optJSONObject("sources")?.optJSONObject("primary")?.let { primary ->
            if (primary.str("url") != null) return wrap(primary.str("url"), primary.headerMap("headers") ?: headers)
        }

        d.optJSONArray("sources")?.let { arr ->
            val best = arr.objects()
                .filter { (it.str("url") ?: "").contains("http") }
                .sortedByDescending { qualityOf(it) }
                .firstOrNull()
            if (best != null) return wrap(best.str("url"), best.headerMap("headers") ?: headers)
        }

        d.optJSONArray("languages")?.let { arr ->
            val orig = arr.objects().firstOrNull { it.optBoolean("original", false) && (it.optJSONArray("sources")?.length() ?: 0) > 0 }
            if (orig != null) {
                val best = orig.optJSONArray("sources")!!.objects().sortedByDescending { qualityOf(it) }.first()
                return wrap(best.str("url") ?: best.str("file"), best.headerMap("headers") ?: orig.headerMap("headers") ?: headers)
            }
        }

        d.optJSONArray("links")?.let { arr ->
            val link = arr.objects().firstOrNull { (it.str("url") ?: "").contains("http") }
            if (link != null) return wrap(link.str("url"), headers)
        }

        d.optJSONObject("data")?.let { nested ->
            nested.optJSONObject("data")?.optJSONObject("stream")?.let { s ->
                return wrap(s.str("playlist"), headers)
            }
            nested.optJSONObject("stream")?.let { s ->
                return wrap(s.str("playlist"), headers)
            }
            if ((nested.str("url") ?: "").contains("http")) {
                return wrap(nested.str("url"), nested.headerMap("headers") ?: headers)
            }
            nested.optJSONArray("sources")?.let { arr ->
                val src = arr.objects().firstOrNull { (it.str("url") ?: "").contains("http") }
                if (src != null) return wrap(src.str("url"), src.headerMap("headers") ?: headers)
            }
        }

        d.optJSONArray("streams")?.let { arr ->
            val src = arr.objects().firstOrNull {
                (it.str("url") ?: "").contains("http") || (it.str("link") ?: "").contains("http")
            }
            if (src != null) return wrap(src.str("url") ?: src.str("link"), src.headerMap("headers") ?: headers)
        }

        return null
    }
}

// ---------------------------------------------------------------------------
// Peachify (peachify.top): six mirror servers. Responses may be encrypted as
// "iv.ciphertext.tag" (base64url) with AES-256-GCM. Source fields vary per server,
// so each one is read through a list of alias keys, as in the original.
// ---------------------------------------------------------------------------

object PortedPeachify {
    private const val BASE_URL = "https://peachify.top"
    private const val MOVIEBOX_URL = "https://uwu.eat-peach.sbs"
    private const val API_URL = "https://usa.eat-peach.sbs"
    private const val ENC_KEY_B64 =
        "YThmMmExYjVlOWM0NzA4MTRmNmIyYzNhNWQ4ZTdmOWMxYTJiM2M0ZDVlM2Y3YThiOGNhZDFlMmQwYTRkNWM1Yg=="

    private val headers = mapOf(
        "User-Agent" to PORTED_UA,
        "Accept" to "application/json, text/javascript, */*; q=0.01",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$BASE_URL/",
        "Origin" to BASE_URL
    )

    private val servers = listOf(
        "$MOVIEBOX_URL/moviebox",
        "$API_URL/holly",
        "$API_URL/air",
        "$API_URL/multi",
        "$MOVIEBOX_URL/net",
        "$MOVIEBOX_URL/bmb"
    )

    private data class PeachifySource(val url: String, val isHls: Boolean, val quality: Int?, val headers: Map<String, String>?)

    /** The constant is base64 of a hex string; the hex string is the 32-byte AES key. */
    private val aesKey: ByteArray by lazy {
        val hex = String(java.util.Base64.getDecoder().decode(ENC_KEY_B64), Charsets.UTF_8)
        check(hex.length % 2 == 0) { "Peachify: کلید نامعتبر است." }
        ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
    }

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                if (isTv) validEpisode(season, episode)

                val replies = coroutineScope {
                    servers.map { base ->
                        async(Dispatchers.IO) {
                            runCatching { fetchFromServer(base, tmdbId, isTv, season, episode) }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }

                val sources = mutableListOf<CineProResolvedSource>()
                val subtitles = mutableListOf<PortedSubtitle>()
                for ((srcs, subs) in replies) {
                    sources += srcs
                    subtitles += subs
                }

                val unique = sources.distinctBy { it.url }
                check(unique.isNotEmpty()) { "Peachify هیچ منبعی برنگرداند." }
                PortedSourcesResult(unique, subtitles.distinctBy { it.url })
            }
        }

    private fun fetchFromServer(
        base: String,
        tmdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): Pair<List<CineProResolvedSource>, List<PortedSubtitle>>? {
        val url = if (isTv) "$base/tv/$tmdbId/$season/$episode" else "$base/movie/$tmdbId"
        val (code, text) = getText(url, headers)
        if (code != 200) return null

        var body = JSONObject(text)
        if (body.optBoolean("isEncrypted", false) && body.has("data")) {
            body = decryptBody(body.getString("data")) ?: return null
        }

        val rawSources = body.optJSONArray("sources")?.let { arr -> objectsOf(arr) }.orEmpty()
        if (rawSources.isEmpty()) return null

        val sources = rawSources.mapNotNull { parseSource(it) }.map { s ->
            PlaybackRequestHeaders.register(s.url, s.headers ?: headers)
            CineProResolvedSource(
                id = "peachify_${s.url.hashCode()}",
                provider = "Peachify",
                quality = s.quality?.toString() ?: "auto",
                type = if (s.isHls) "hls" else "mp4",
                url = s.url
            )
        }

        val subs = body.optJSONArray("subtitles")?.let { arr -> objectsOf(arr) }.orEmpty()
            .mapNotNull { parseSubtitle(it) }
            .map { sub ->
                PlaybackRequestHeaders.register(sub.url, headers)
                sub
            }
        return sources to subs
    }

    /** AES-256-GCM over "ciphertext + tag"; all three parts are base64url without padding. */
    private fun decryptBody(data: String): JSONObject? = runCatching {
        val parts = data.split(".")
        check(parts.size == 3) { "Invalid payload format" }
        val decoder = java.util.Base64.getUrlDecoder()
        val iv = decoder.decode(parts[0])
        val cipherText = decoder.decode(parts[1])
        val tag = decoder.decode(parts[2])

        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(aesKey, "AES"),
            javax.crypto.spec.GCMParameterSpec(128, iv)
        )
        JSONObject(String(cipher.doFinal(cipherText + tag), Charsets.UTF_8))
    }.getOrNull()

    private fun parseSource(raw: JSONObject): PeachifySource? {
        val url = pickString(raw, listOf("url", "src", "file", "stream", "streamUrl", "playbackUrl")) ?: return null
        val rawType = (pickString(raw, listOf("type", "format", "container")) ?: "").lowercase()
        val isHls = rawType.contains("hls") || rawType.contains("m3u8") || url.lowercase().contains(".m3u8")
        val quality = pickNumber(raw, listOf("quality", "resolution", "height", "res"))
        val headerObj = raw.optJSONObject("headers")
            ?: raw.optJSONObject("header")
            ?: raw.optJSONObject("requestHeaders")
            ?: raw.optJSONObject("httpHeaders")
        val h = headerObj?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }
        return PeachifySource(url, isHls, quality, h)
    }

    private fun parseSubtitle(raw: JSONObject): PortedSubtitle? {
        val url = pickString(raw, listOf("url", "file", "src")) ?: return null
        val label = pickString(raw, listOf("label", "name", "language")) ?: "Auto"
        return PortedSubtitle(url = url, label = label)
    }

    private fun pickString(obj: JSONObject, keys: List<String>): String? {
        for (key in keys) {
            val v = obj.opt(key)
            if (v is String && v.isNotBlank()) return v.trim()
        }
        return null
    }

    /** Numbers as-is; strings use the first 3-4 digit run (for "1080p") or the plain number. */
    private fun pickNumber(obj: JSONObject, keys: List<String>): Int? {
        for (key in keys) {
            when (val v = obj.opt(key)) {
                is Number -> return v.toInt()
                is String -> {
                    if (v.isBlank()) continue
                    Regex("""\d{3,4}""").find(v)?.let { return it.value.toInt() }
                    v.trim().toDoubleOrNull()?.let { return it.toInt() }
                }
            }
        }
        return null
    }

    private fun objectsOf(arr: JSONArray): List<JSONObject> = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
}

// ---------------------------------------------------------------------------
// Fshare TV (fsharetv.cc): movies only. The IMDb id is taken from TMDB's
// external_ids (the app already ships the TMDB key), then the watch page
// gives a source id, and the source API lists the files.
// ---------------------------------------------------------------------------

object PortedFshare {
    private const val BASE_URL = "https://fsharetv.cc"
    private const val TRAILER = "Png81APqcxU"

    private val headers = mapOf(
        "User-Agent" to PORTED_UA,
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$BASE_URL/"
    )
    private val apiHeaders = headers + mapOf(
        "Accept" to "application/json, */*; q=0.01",
        "X-Requested-With" to "XMLHttpRequest"
    )

    private val watchRegex = Regex("""href="(/w/[^"]+)"""")
    private val sourceIdPatterns = listOf(
        Regex("""Movie\.setSource\("([^"]+)""""),
        Regex("""setSource\("([^"]+)""""),
        Regex("""setSource\('([^']+)'"""),
        Regex(""""source_id"\s*:\s*"([^"]+)""""),
        Regex("""source_id\s*=\s*"([^"]+)""""),
        Regex("""file_id\s*=\s*"([^"]+)""""),
        Regex(""""file_id"\s*:\s*"([^"]+)"""")
    )

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                check(!isTv) { "Fshare فقط فیلم دارد." }

                val imdb = imdbIdFor(tmdbId) ?: error("Fshare: شناسه‌ی IMDb پیدا نشد.")
                val watch = findWatchPath(imdb) ?: error("Fshare: صفحه‌ی پخش پیدا نشد.")
                val sourceId = extractSourceId(watch) ?: error("Fshare: شناسه‌ی فایل پیدا نشد.")
                val sources = fetchSources(sourceId)
                check(sources.isNotEmpty()) { "Fshare هیچ منبع قابل پخشی برنگرداند." }
                PortedSourcesResult(sources, emptyList())
            }
        }

    private fun imdbIdFor(tmdbId: String): String? {
        val url = "https://api.themoviedb.org/3/movie/$tmdbId/external_ids?api_key=${BuildConfig.TMDB_DEFAULT_KEY}"
        val (code, body) = getText(url, mapOf("Accept" to "application/json"))
        if (code != 200) return null
        return JSONObject(body).optString("imdb_id").takeIf { it.isNotBlank() }
    }

    private fun findWatchPath(imdb: String): String? {
        val (code, html) = getText("$BASE_URL/movie/$imdb", headers)
        if (code != 200) return null
        return watchRegex.find(html)?.groupValues?.get(1)
    }

    private fun extractSourceId(watchPath: String): String? {
        val (code, html) = getText("$BASE_URL$watchPath", headers)
        if (code != 200) return null
        return sourceIdPatterns.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }
    }

    private fun fetchSources(sourceId: String): List<CineProResolvedSource> {
        val url = "$BASE_URL/api/file/$sourceId/source?trailer=$TRAILER&type=watch"
        val (code, body) = getText(url, apiHeaders)
        if (code !in 200..299) return emptyList()
        val json = JSONObject(body)
        if (json.optString("status") != "ok") return emptyList()
        val file = json.optJSONObject("data")?.optJSONObject("file") ?: return emptyList()

        val all = mutableListOf<JSONObject>()
        file.optJSONArray("sources")?.let { all += objectsOf(it) }
        file.optJSONArray("backups")?.let { all += objectsOf(it) }
        file.optJSONArray("alternatives")?.let { alts ->
            for (i in 0 until alts.length()) {
                alts.optJSONArray(i)?.let { all += objectsOf(it) }
            }
        }

        return all
            .filter { it.optString("src").isNotBlank() }
            .distinctBy { it.optString("src") }
            .sortedByDescending { qualityNumber(it.opt("quality")) }
            .map { s ->
                val src = s.optString("src")
                val fullUrl = if (src.startsWith("http")) src else "$BASE_URL$src"
                PlaybackRequestHeaders.register(fullUrl, headers)
                val rawType = s.optString("type").replace("video/", "").lowercase()
                CineProResolvedSource(
                    id = "fshare_${fullUrl.hashCode()}",
                    provider = "FshareTV",
                    quality = inferQuality(s.optString("label")),
                    type = if (rawType == "mp4" || rawType == "webm") "mp4" else "hls",
                    url = fullUrl
                )
            }
    }

    private fun qualityNumber(v: Any?): Int = when (v) {
        is Number -> v.toInt()
        is String -> v.replace("p", "").toIntOrNull() ?: 0
        else -> 0
    }

    private fun inferQuality(label: String): String {
        val q = Regex("""(2160|1440|1080|720|480|360)""").find(label)?.groupValues?.get(1)
        return if (q != null) "${q}p" else "auto"
    }

    private fun objectsOf(arr: JSONArray): List<JSONObject> = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
}

// ---------------------------------------------------------------------------
// VidNest (vidnest.fun): ten servers; each answers {encrypted, data}, and the
// data string uses VidNest's own base64 alphabet, then JSON. Servers without
// a known response shape (catflix, lamda, flixhq) are skipped, as in the original.
// ---------------------------------------------------------------------------

object PortedVidNest {
    private const val BASE_URL = "https://vidnest.fun"
    private const val API_BASE_URL = "https://new.vidnest.fun"
    private const val VIDNEST_ALPHABET = "RB0fpH8ZEyVLkv7c2i6MAJ5u3IKFDxlS1NTsnGaqmXYdUrtzjwObCgQP94hoeW+/="

    private val headers = mapOf(
        "User-Agent" to PORTED_UA,
        "Accept" to "application/json, text/javascript, */*; q=0.01",
        "Accept-Language" to "en-US,en;q=0.9",
        "Referer" to "$BASE_URL/",
        "Origin" to BASE_URL
    )

    private data class Server(val path: String, val query: String)

    private val servers = listOf(
        Server("moviebox", ""),
        Server("allmovies", ""),
        Server("purstream", ""),
        Server("hollymoviehd", ""),
        Server("vidlink", ""),
        Server("onehd", "?server=upcloud"),
        Server("klikxxi", ""),
        Server("delta", "")
    )

    suspend fun resolve(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<PortedSourcesResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                validTmdb(tmdbId)
                if (isTv) validEpisode(season, episode)

                val replies = coroutineScope {
                    servers.map { server ->
                        async(Dispatchers.IO) {
                            runCatching { fetchAndParse(server, tmdbId, isTv, season, episode) }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }

                val sources = replies.flatMap { it.first }.distinctBy { it.url }
                val subs = replies.flatMap { it.second }.distinctBy { it.url }
                check(sources.isNotEmpty()) { "VidNest هیچ منبعی برنگرداند." }
                PortedSourcesResult(sources, subs)
            }
        }

    private fun fetchAndParse(
        server: Server,
        tmdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): Pair<List<CineProResolvedSource>, List<PortedSubtitle>>? {
        val url = (if (isTv) "$API_BASE_URL/${server.path}/tv/$tmdbId/$season/$episode"
                   else "$API_BASE_URL/${server.path}/movie/$tmdbId") + server.query
        val (code, text) = getText(url, headers)
        if (code != 200) return null
        val envelope = JSONObject(text)
        val root = JSONObject(decodeVidnest(envelope.optString("data")))

        return when (server.path) {
            "klikxxi" -> root.optJSONArray("sources")?.let { arr ->
                objectsOf(arr).mapNotNull { s ->
                    simple(s.optString("url"), s.optString("type"), s.optString("quality", "auto"), null)
                } to emptyList<PortedSubtitle>()
            }
            "allmovies", "delta" -> root.optJSONArray("streams")?.let { arr ->
                objectsOf(arr).mapNotNull { s ->
                    simple(s.optString("url"), s.optString("type"), "auto", s.optJSONObject("headers")?.toMap())
                } to emptyList<PortedSubtitle>()
            }
            "onehd" -> {
                val h = root.optJSONObject("headers")?.toMap()
                val srcUrl = root.optString("url")
                val src = simple(srcUrl, "", "auto", h)
                val subs = root.optJSONArray("subtitles")?.let { arr ->
                    objectsOf(arr).mapNotNull { sub ->
                        sub.optString("url").takeIf { it.isNotBlank() }?.let { u ->
                            PortedSubtitle(u, sub.optString("lang", "Unknown"))
                        }
                    }
                }.orEmpty()
                (listOfNotNull(src) to subs)
            }
            "hollymoviehd" -> root.optJSONArray("sources")?.let { arr ->
                objectsOf(arr).mapNotNull { s ->
                    simple(s.optString("file"), s.optString("type"), s.optString("label", "auto"), null)
                } to emptyList<PortedSubtitle>()
            }
            "vidlink" -> {
                val stream = root.optJSONObject("data")?.optJSONObject("stream") ?: return null
                val h = root.optJSONObject("headers")?.toMap()
                val src = simple(stream.optString("playlist"), stream.optString("type"), "auto", h)
                val subs = stream.optJSONArray("captions")?.let { arr ->
                    objectsOf(arr).mapNotNull { c ->
                        c.optString("url").takeIf { it.isNotBlank() }?.let { u ->
                            PortedSubtitle(u, c.optString("language", "Unknown"))
                        }
                    }
                }.orEmpty()
                (listOfNotNull(src) to subs)
            }
            "purstream" -> root.optJSONArray("sources")?.let { arr ->
                objectsOf(arr).mapNotNull { s ->
                    simple(s.optString("url"), s.optString("format"), inferQuality(s.optString("name")), null)
                } to emptyList<PortedSubtitle>()
            }
            "moviebox" -> {
                val h = root.optJSONObject("headers")?.toMap()
                root.optJSONArray("url")?.let { arr ->
                    objectsOf(arr).mapNotNull { u ->
                        simple(u.optString("link"), u.optString("type"), u.optString("resolution", "auto"), h)
                    }
                }.orEmpty() to emptyList<PortedSubtitle>()
            }
            else -> null
        }
    }

    private fun simple(url: String, type: String, quality: String, h: Map<String, String>?): CineProResolvedSource? {
        if (!url.startsWith("http")) return null
        if (h != null && h.isNotEmpty()) PlaybackRequestHeaders.register(url, h)
        val lowerType = type.lowercase()
        val isMp4 = lowerType == "mp4" || lowerType == "mkv" || lowerType == "webm" || url.contains(".mp4")
        return CineProResolvedSource(
            id = "vidnest_${url.hashCode()}",
            provider = "VidNest",
            quality = quality.ifBlank { "auto" },
            type = if (isMp4) "mp4" else "hls",
            url = url
        )
    }

    private fun inferQuality(label: String): String {
        val q = Regex("""(2160|1440|1080|720|480|360)""").find(label)?.groupValues?.get(1)
        return if (q != null) "${q}p" else "auto"
    }

    private fun JSONObject.toMap(): Map<String, String> =
        keys().asSequence().associateWith { optString(it) }

    private fun objectsOf(arr: JSONArray): List<JSONObject> = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }

    /** VidNest's custom base64: its own alphabet, padded to a multiple of 4; unknown characters count as 64. */
    private fun decodeVidnest(input: String): String {
        require(input.isNotEmpty()) { "VidNest: payload خالی است." }
        var padded = input
        val mod = padded.length % 4
        if (mod != 0) padded += "=".repeat(4 - mod)

        fun value(ch: Char): Int = VIDNEST_ALPHABET.indexOf(ch).let { if (it < 0) 64 else it }

        val out = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < padded.length) {
            val chunk = padded.substring(i, i + 4)
            val c0 = value(chunk[0])
            val c1 = value(chunk[1])
            val c2 = if (chunk[2] == '=') 64 else value(chunk[2])
            val c3 = if (chunk[3] == '=') 64 else value(chunk[3])
            out.write(((c0 shl 2) or (c1 shr 4)) and 0xff)
            if (c2 != 64) out.write((((c1 and 0x0f) shl 4) or (c2 shr 2)) and 0xff)
            if (c3 != 64) out.write((((c2 and 0x03) shl 6) or c3) and 0xff)
            i += 4
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }
}
