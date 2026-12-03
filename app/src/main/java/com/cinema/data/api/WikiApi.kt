package com.cinema.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Short "who is this person" summary from Wikipedia (introduction only). */
object WikiApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    /**
     * @param lang Wikipedia language code ("fa", "en"…).
     * @param hint extra search word that narrows the match (e.g. "actor", "بازیگر").
     * @return the first sentences of the article, or null when nothing reliable was found.
     */
    suspend fun summary(name: String, lang: String, hint: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://$lang.wikipedia.org/w/api.php".toHttpUrl().newBuilder()
                .addQueryParameter("action", "query")
                .addQueryParameter("format", "json")
                .addQueryParameter("generator", "search")
                .addQueryParameter("gsrsearch", "$name $hint")
                .addQueryParameter("gsrlimit", "1")
                .addQueryParameter("prop", "extracts")
                .addQueryParameter("exintro", "1")
                .addQueryParameter("explaintext", "1")
                .addQueryParameter("redirects", "1")
                .build()
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val pages = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("query")?.optJSONObject("pages") ?: return@use null
                val page = pages.keys().asSequence().firstOrNull()?.let { pages.optJSONObject(it) } ?: return@use null
                val title = page.optString("title")
                val extract = page.optString("extract").trim()
                if (extract.isBlank()) return@use null
                // Reject a wrong person: at least one word of the searched name must appear in the title.
                val words = name.lowercase().split(" ").filter { it.length > 2 }
                if (lang == "en" && words.none { title.lowercase().contains(it) }) return@use null
                shorten(extract)
            }
        }.getOrNull()
    }

    private fun shorten(text: String): String {
        val first = text.substringBefore("\n").trim()
        val sentences = first.split(Regex("(?<=[.!؟?])\\s+"))
        var out = ""
        for (s in sentences) {
            if (out.length + s.length > 380 && out.isNotEmpty()) break
            out += (if (out.isEmpty()) "" else " ") + s
            if (out.length >= 220) break
        }
        return out.ifBlank { first.take(380) }
    }
}
