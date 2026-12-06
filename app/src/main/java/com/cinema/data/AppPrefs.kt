package com.cinema.data

import android.content.Context
import com.cinema.BuildConfig
import com.cinema.data.api.SubtitleParams
import com.cinema.data.api.TmdbConfig

object AppPrefs {

    private const val FILE = "cinema_prefs"

    // Keys
    private const val KEY_TMDB             = "tmdb_key"
    private const val KEY_SUB_LANG         = "sub_lang"
    private const val KEY_SUB_SIZE         = "sub_size"
    private const val KEY_SUB_COLOR        = "sub_color"
    private const val KEY_SUB_OPACITY      = "sub_opacity"
    private const val KEY_SUB_FONT         = "sub_font"
    private const val KEY_CONTENT_LANG     = "content_lang"
    private const val KEY_PLAYBACK_SPEED   = "playback_speed"
    private const val KEY_AUTO_PLAY        = "auto_play"
    private const val KEY_GESTURE_SEEK     = "gesture_seek"
    private const val KEY_SEEK_SECONDS     = "seek_seconds"
    private const val KEY_SHOW_REMAINING   = "show_remaining"
    private const val KEY_AUTO_FULLSCREEN  = "auto_fullscreen"
    private const val KEY_POSTER_SIZE      = "poster_size"
    private const val KEY_SHOW_RATINGS     = "show_ratings"
    private const val KEY_HAPTICS          = "haptics"
    private const val KEY_PROVIDER         = "player_provider"

    const val PROVIDER_VIDAPI = "vidapi"

    // ── Data classes ──────────────────────────────────────────────────────────

    data class SubtitleOption(val code: String, val label: String)
    data class ContentLangOption(val code: String, val label: String)

    val subtitleLanguages = listOf(
        SubtitleOption("fa", "فارسی"),
        SubtitleOption("en", "English"),
        SubtitleOption("ar", "العربية"),
        SubtitleOption("tr", "Türkçe"),
        SubtitleOption("",   "Off"),
    )

    val contentLanguages = listOf(
        ContentLangOption("en",    "English"),
        ContentLangOption("fa",    "Persian"),
        ContentLangOption("multi", "All"),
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

    val playbackSpeeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    // ── Prefs accessor ────────────────────────────────────────────────────────

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ── TMDB ─────────────────────────────────────────────────────────────────

    fun tmdbKey(ctx: Context): String =
        prefs(ctx).getString(KEY_TMDB, "")?.takeIf { it.isNotBlank() }
            ?: BuildConfig.TMDB_DEFAULT_KEY

    fun setTmdbKey(ctx: Context, key: String) {
        val clean = key.trim()
        prefs(ctx).edit().putString(KEY_TMDB, clean).apply()
        TmdbConfig.key = clean.ifBlank { BuildConfig.TMDB_DEFAULT_KEY }
    }

    // ── Subtitle ──────────────────────────────────────────────────────────────

    fun subtitleLang(ctx: Context)   : String = prefs(ctx).getString(KEY_SUB_LANG, "fa") ?: "fa"
    fun subtitleSize(ctx: Context)   : Int    = prefs(ctx).getInt(KEY_SUB_SIZE, 20)
    fun subtitleColor(ctx: Context)  : String = prefs(ctx).getString(KEY_SUB_COLOR, "ffffff") ?: "ffffff"
    fun subtitleOpacity(ctx: Context): Float  = prefs(ctx).getFloat(KEY_SUB_OPACITY, 0.85f)
    fun subtitleFont(ctx: Context)   : String = prefs(ctx).getString(KEY_SUB_FONT, "Vazirmatn") ?: "Vazirmatn"

    fun setSubtitleLang(ctx: Context, v: String)  = prefs(ctx).edit().putString(KEY_SUB_LANG, v).apply()
    fun setSubtitleSize(ctx: Context, v: Int)      = prefs(ctx).edit().putInt(KEY_SUB_SIZE, v).apply()
    fun setSubtitleColor(ctx: Context, v: String)  = prefs(ctx).edit().putString(KEY_SUB_COLOR, v).apply()
    fun setSubtitleOpacity(ctx: Context, v: Float) = prefs(ctx).edit().putFloat(KEY_SUB_OPACITY, v).apply()
    fun setSubtitleFont(ctx: Context, v: String)   = prefs(ctx).edit().putString(KEY_SUB_FONT, v).apply()

    fun loadSubtitleParams(ctx: Context) = SubtitleParams(
        lang     = subtitleLang(ctx),
        fontSize = subtitleSize(ctx),
        color    = subtitleColor(ctx),
        opacity  = subtitleOpacity(ctx),
        font     = subtitleFont(ctx),
    )

    // ── Content language ──────────────────────────────────────────────────────

    fun contentLang(ctx: Context)           : String = prefs(ctx).getString(KEY_CONTENT_LANG, "en") ?: "en"
    fun setContentLang(ctx: Context, v: String)      = prefs(ctx).edit().putString(KEY_CONTENT_LANG, v).apply()

    // ── Playback ──────────────────────────────────────────────────────────────

    fun playbackSpeed(ctx: Context)             : Float   = prefs(ctx).getFloat(KEY_PLAYBACK_SPEED, 1.0f)
    fun autoPlay(ctx: Context)                  : Boolean = prefs(ctx).getBoolean(KEY_AUTO_PLAY, true)
    fun gestureSeek(ctx: Context)               : Boolean = prefs(ctx).getBoolean(KEY_GESTURE_SEEK, true)
    fun seekSeconds(ctx: Context)               : Int     = prefs(ctx).getInt(KEY_SEEK_SECONDS, 10)
    fun showRemaining(ctx: Context)             : Boolean = prefs(ctx).getBoolean(KEY_SHOW_REMAINING, false)
    fun autoFullscreen(ctx: Context)            : Boolean = prefs(ctx).getBoolean(KEY_AUTO_FULLSCREEN, true)

    fun setPlaybackSpeed(ctx: Context, v: Float)   = prefs(ctx).edit().putFloat(KEY_PLAYBACK_SPEED, v).apply()
    fun setAutoPlay(ctx: Context, v: Boolean)       = prefs(ctx).edit().putBoolean(KEY_AUTO_PLAY, v).apply()
    fun setGestureSeek(ctx: Context, v: Boolean)    = prefs(ctx).edit().putBoolean(KEY_GESTURE_SEEK, v).apply()
    fun setSeekSeconds(ctx: Context, v: Int)        = prefs(ctx).edit().putInt(KEY_SEEK_SECONDS, v).apply()
    fun setShowRemaining(ctx: Context, v: Boolean)  = prefs(ctx).edit().putBoolean(KEY_SHOW_REMAINING, v).apply()
    fun setAutoFullscreen(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_AUTO_FULLSCREEN, v).apply()

    // ── UI ────────────────────────────────────────────────────────────────────

    fun posterSize(ctx: Context)   : Int     = prefs(ctx).getInt(KEY_POSTER_SIZE, 1)
    fun showRatings(ctx: Context)  : Boolean = prefs(ctx).getBoolean(KEY_SHOW_RATINGS, true)
    fun haptics(ctx: Context)      : Boolean = prefs(ctx).getBoolean(KEY_HAPTICS, true)

    fun setPosterSize(ctx: Context, v: Int)      = prefs(ctx).edit().putInt(KEY_POSTER_SIZE, v).apply()
    fun setShowRatings(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean(KEY_SHOW_RATINGS, v).apply()
    fun setHaptics(ctx: Context, v: Boolean)     = prefs(ctx).edit().putBoolean(KEY_HAPTICS, v).apply()

    // ── Provider ──────────────────────────────────────────────────────────────

    fun playerProvider(ctx: Context): String =
        prefs(ctx).getString(KEY_PROVIDER, PROVIDER_VIDAPI) ?: PROVIDER_VIDAPI

    fun setPlayerProvider(ctx: Context, id: String) =
        prefs(ctx).edit().putString(KEY_PROVIDER, id).apply()

    // ── Reset ─────────────────────────────────────────────────────────────────

    fun resetAll(ctx: Context) =
        prefs(ctx).edit().clear().apply()
}
