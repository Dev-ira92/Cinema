package com.cinema.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cinema.data.api.SubtitleTranslator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Whole-app language. The app's own texts are written in Persian (the source language).
 * For any other language every Persian text shown on screen is translated on demand
 * (Google web translate, the same unofficial endpoint the app already uses), batched,
 * and saved on the device, so each text is fetched only once and works offline afterwards.
 * Until a text has been translated it is shown in Persian. Movie titles and names are
 * never touched: only texts that contain Persian/Arabic letters are translated.
 */
object I18n {
    class Lang(val code: String, val label: String, val rtl: Boolean)

    val languages = listOf(
        Lang("fa", "فارسی", true),
        Lang("en", "English", false),
        Lang("ar", "العربية", true),
        Lang("tr", "Türkçe", false),
        Lang("ru", "Русский", false),
        Lang("es", "Español", false),
        Lang("fr", "Français", false),
        Lang("de", "Deutsch", false)
    )

    var lang by mutableStateOf("fa")
        private set
    val isRtl: Boolean get() = languages.firstOrNull { it.code == lang }?.rtl ?: true

    /** Bumped when new translations arrive, so Compose re-reads every translated text. */
    private var version by mutableIntStateOf(0)

    private const val FILE = "i18n_cache"
    private const val SEP = "\n§§\n"
    private val SOURCE = Regex("[\u0600-\u06FF]")

    private val cache = ConcurrentHashMap<String, String>()          // text -> translation (current language)
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private val failed = ConcurrentHashMap.newKeySet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var appContext: Context? = null
    @Volatile private var flushScheduled = false

    fun init(context: Context) {
        appContext = context.applicationContext
        reload(context)
    }

    fun reload(context: Context) {
        appContext = context.applicationContext
        applyLanguage(AppPrefs.appLang(context))
    }

    fun setLanguage(context: Context, code: String) {
        appContext = context.applicationContext
        AppPrefs.setAppLang(context, code)
        applyLanguage(code)
    }

    private fun applyLanguage(code: String) {
        cache.clear(); pending.clear(); failed.clear()
        if (code != "fa") {
            runCatching {
                val raw = appContext?.getSharedPreferences(FILE, Context.MODE_PRIVATE)?.getString(code, null)
                if (raw != null) JSONObject(raw).let { o -> o.keys().forEach { k -> cache[k] = o.getString(k) } }
            }
        }
        lang = code
        version++
    }

    /** Translates [text] for the current language (returns it unchanged for Persian or non-Persian text). */
    fun tr(text: String): String {
        @Suppress("UNUSED_VARIABLE") val subscribe = version   // makes the caller recompose when translations arrive
        if (lang == "fa" || text.isBlank() || !SOURCE.containsMatchIn(text)) return text
        cache[text]?.let { return it }
        if (!failed.contains(text) && pending.add(text)) scheduleFlush()
        return text
    }

    private fun scheduleFlush() {
        if (flushScheduled) return
        flushScheduled = true
        scope.launch {
            delay(150)
            flushScheduled = false
            flush()
        }
    }

    private fun flush() {
        val code = lang
        if (code == "fa") return
        val batch = pending.toList().also { pending.removeAll(it.toSet()) }
        if (batch.isEmpty()) return

        // Pack into requests of at most ~1200 characters.
        val groups = mutableListOf<MutableList<String>>()
        var cur = mutableListOf<String>(); var len = 0
        for (t in batch) {
            if (len + t.length > 1200 && cur.isNotEmpty()) { groups += cur; cur = mutableListOf(); len = 0 }
            cur += t; len += t.length + SEP.length
        }
        if (cur.isNotEmpty()) groups += cur

        var gotAny = false
        for (g in groups) {
            if (lang != code) return                       // language changed meanwhile
            val out = SubtitleTranslator.translateBlocking(g.joinToString(SEP), code)
            val parts = out?.split(Regex("\\s*§§\\s*"))
            if (parts != null && parts.size == g.size) {
                g.forEachIndexed { i, t -> cache[t] = parts[i].trim().ifEmpty { t } }
                gotAny = true
            } else {
                // The batch could not be split back: translate one by one.
                for (t in g) {
                    val one = SubtitleTranslator.translateBlocking(t, code)
                    if (one != null) { cache[t] = one.trim().ifEmpty { t }; gotAny = true } else failed += t
                }
            }
        }
        if (gotAny && lang == code) {
            version++
            persist(code)
        }
    }

    private fun persist(code: String) {
        val ctx = appContext ?: return
        runCatching {
            val o = JSONObject()
            cache.entries.take(4000).forEach { o.put(it.key, it.value) }
            ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(code, o.toString()).apply()
        }
    }
}
