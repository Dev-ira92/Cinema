package com.cinema.data

import android.content.Context
import com.cinema.BuildConfig
import com.cinema.data.api.SubtitleParams
import com.cinema.data.api.TmdbConfig

object AppPrefs {

    private const val FILE = "cinema_prefs"
    private const val KEY_TMDB          = "tmdb_key"
    private const val KEY_SUB_LANG      = "sub_lang"
    private const val KEY_SUB_SIZE      = "sub_size"
    private const val KEY_SUB_COLOR     = "sub_color"
    private const val KEY_SUB_OPACITY   = "sub_opacity"
    private const val KEY_SUB_FONT      = "sub_font"

    data class SubtitleOption(val code: String, val label: String)

    val subtitleLanguages = listOf(
        SubtitleOption("fa", "فارسی"),
        SubtitleOption("en", "English"),
        SubtitleOption("ar", "العربية"),
        SubtitleOption("tr", "Türkçe"),
        SubtitleOption("",   "Off"),
    )

    val subtitleSizes = listOf(
        Pair(16, "S"),
        Pair(20, "M"),
        Pair(26, "L"),
    )

    val subtitleFonts = listOf(
        "Vazirmatn",
        "Roboto",
        "Arial",
    )

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ── TMDB key ─────────────────────────────────────────────────────────────
    fun tmdbKey(ctx: Context): String =
        prefs(ctx).getString(KEY_TMDB, "")?.takeIf { it.isNotBlank() }
            ?: BuildConfig.TMDB_DEFAULT_KEY

    fun setTmdbKey(ctx: Context, key: String) {
        val clean = key.trim()
        prefs(ctx).edit().putString(KEY_TMDB, clean).apply()
        TmdbConfig.key = clean.ifBlank { BuildConfig.TMDB_DEFAULT_KEY }
    }

    // ── Subtitle prefs ────────────────────────────────────────────────────────
    fun subtitleLang(ctx: Context)  : String = prefs(ctx).getString(KEY_SUB_LANG, "fa")    ?: "fa"
    fun subtitleSize(ctx: Context)  : Int    = prefs(ctx).getInt(KEY_SUB_SIZE, 20)
    fun subtitleColor(ctx: Context) : String = prefs(ctx).getString(KEY_SUB_COLOR, "ffffff") ?: "ffffff"
    fun subtitleOpacity(ctx: Context): Float = prefs(ctx).getFloat(KEY_SUB_OPACITY, 0.85f)
    fun subtitleFont(ctx: Context)  : String = prefs(ctx).getString(KEY_SUB_FONT, "Vazirmatn") ?: "Vazirmatn"

    fun setSubtitleLang(ctx: Context, v: String)  = prefs(ctx).edit().putString(KEY_SUB_LANG, v).apply()
    fun setSubtitleSize(ctx: Context, v: Int)      = prefs(ctx).edit().putInt(KEY_SUB_SIZE, v).apply()
    fun setSubtitleColor(ctx: Context, v: String)  = prefs(ctx).edit().putString(KEY_SUB_COLOR, v).apply()
    fun setSubtitleOpacity(ctx: Context, v: Float) = prefs(ctx).edit().putFloat(KEY_SUB_OPACITY, v).apply()
    fun setSubtitleFont(ctx: Context, v: String)   = prefs(ctx).edit().putString(KEY_SUB_FONT, v).apply()

    fun loadSubtitleParams(ctx: Context) = SubtitleParams(
        lang    = subtitleLang(ctx),
        fontSize = subtitleSize(ctx),
        color   = subtitleColor(ctx),
        opacity = subtitleOpacity(ctx),
        font    = subtitleFont(ctx),
    )
}
