package com.cinema.data

import android.content.Context
import com.cinema.BuildConfig

object AppPrefs {

    data class SubtitleLanguage(val code: String, val label: String)
    data class ContentLanguage(val code: String, val label: String, val flag: String)
    data class PlaybackSpeed(val value: Float, val label: String)

    val subtitleLanguages = listOf(
        SubtitleLanguage("fa", "فارسی"),
        SubtitleLanguage("en", "English"),
        SubtitleLanguage("ar", "عربی"),
        SubtitleLanguage("tr", "Türkçe"),
        SubtitleLanguage("", "خاموش")
    )

    val contentLanguages = listOf(
        ContentLanguage("fa-IR", "فارسی", "🇮🇷"),
        ContentLanguage("en-US", "English", "🇺🇸"),
        ContentLanguage("ar",    "عربی",    "🇸🇦"),
        ContentLanguage("tr-TR", "Türkçe",  "🇹🇷"),
        ContentLanguage("fr-FR", "Français","🇫🇷"),
        ContentLanguage("de-DE", "Deutsch", "🇩🇪"),
        ContentLanguage("hi-IN", "हिन्दी",   "🇮🇳"),
    )

    val playbackSpeeds = listOf(
        PlaybackSpeed(0.5f, "0.5×"),
        PlaybackSpeed(0.75f, "0.75×"),
        PlaybackSpeed(1.0f, "عادی"),
        PlaybackSpeed(1.25f, "1.25×"),
        PlaybackSpeed(1.5f, "1.5×"),
        PlaybackSpeed(2.0f, "2×"),
    )

    const val PROVIDER_VIDAPI = "vidapi"

    private const val FILE                 = "cinema_prefs"
    private const val KEY_TMDB             = "tmdb_key"
    private const val KEY_PROVIDER         = "player_provider"
    private const val KEY_SUBTITLE_LANG    = "subtitle_lang"
    private const val KEY_CONTENT_LANG     = "content_lang"
    private const val KEY_PLAYBACK_SPEED   = "playback_speed"
    private const val KEY_AUTO_PLAY        = "auto_play"
    private const val KEY_SKIP_INTRO       = "skip_intro"
    private const val KEY_GESTURE_SEEK     = "gesture_seek"
    private const val KEY_SEEK_SECONDS     = "seek_seconds"
    private const val KEY_POSTER_SIZE      = "poster_size"
    private const val KEY_SHOW_RATINGS     = "show_ratings"
    private const val KEY_HAPTICS          = "haptics"
    private const val KEY_SHOW_REMAINING   = "show_remaining"
    private const val KEY_AUTO_FULLSCREEN  = "auto_fullscreen"
    private const val KEY_SOURCE           = "play_source"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ── TMDB ──────────────────────────────────────────────────────────────
    // The TMDB key is fixed by the project (BuildConfig). It is not user-editable and is
    // never shown in the UI, logs or error messages.
    fun tmdbKey(context: Context): String {
        // A key saved by an older version must never override the project key: drop it.
        val p = prefs(context)
        if (p.contains(KEY_TMDB)) p.edit().remove(KEY_TMDB).apply()
        return BuildConfig.TMDB_DEFAULT_KEY
    }

    // ── Player provider ───────────────────────────────────────────────────
    fun playerProvider(context: Context): String =
        prefs(context).getString(KEY_PROVIDER, PROVIDER_VIDAPI) ?: PROVIDER_VIDAPI

    fun setPlayerProvider(context: Context, id: String) {
        prefs(context).edit().putString(KEY_PROVIDER, id).apply()
    }

    // ── Subtitle language ─────────────────────────────────────────────────
    fun subtitleLang(context: Context): String =
        prefs(context).getString(KEY_SUBTITLE_LANG, "en") ?: "en"

    fun setSubtitleLang(context: Context, code: String) {
        prefs(context).edit().putString(KEY_SUBTITLE_LANG, code).apply()
    }

    // ── Content language ──────────────────────────────────────────────────
    fun contentLang(context: Context): String =
        prefs(context).getString(KEY_CONTENT_LANG, "en-US") ?: "en-US"

    fun setContentLang(context: Context, code: String) {
        prefs(context).edit().putString(KEY_CONTENT_LANG, code).apply()
    }

    // ── Playback speed ────────────────────────────────────────────────────
    fun playbackSpeed(context: Context): Float =
        prefs(context).getFloat(KEY_PLAYBACK_SPEED, 1.0f)

    fun setPlaybackSpeed(context: Context, speed: Float) {
        prefs(context).edit().putFloat(KEY_PLAYBACK_SPEED, speed).apply()
    }

    // ── Auto-play ─────────────────────────────────────────────────────────
    fun autoPlay(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_PLAY, false)

    fun setAutoPlay(context: Context, v: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_PLAY, v).apply()
    }

    // ── Skip intro ────────────────────────────────────────────────────────
    fun skipIntro(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SKIP_INTRO, false)

    fun setSkipIntro(context: Context, v: Boolean) {
        prefs(context).edit().putBoolean(KEY_SKIP_INTRO, v).apply()
    }

    // ── Gesture seek ─────────────────────────────────────────────────────
    fun gestureSeek(context: Context): Boolean =
        prefs(context).getBoolean(KEY_GESTURE_SEEK, true)

    fun setGestureSeek(context: Context, v: Boolean) {
        prefs(context).edit().putBoolean(KEY_GESTURE_SEEK, v).apply()
    }

    // ── Seek seconds ──────────────────────────────────────────────────────
    fun seekSeconds(context: Context): Int =
        prefs(context).getInt(KEY_SEEK_SECONDS, 10)

    fun setSeekSeconds(context: Context, v: Int) {
        prefs(context).edit().putInt(KEY_SEEK_SECONDS, v).apply()
    }

    // ── Appearance ────────────────────────────────────────────────────────
    fun posterSize(context: Context): Int = prefs(context).getInt(KEY_POSTER_SIZE, 1).coerceIn(0, 2)

    fun setPosterSize(context: Context, v: Int) {
        prefs(context).edit().putInt(KEY_POSTER_SIZE, v.coerceIn(0, 2)).apply()
        UiPrefs.posterSize = v.coerceIn(0, 2)
    }

    fun showRatings(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_RATINGS, true)

    fun setShowRatings(context: Context, v: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOW_RATINGS, v).apply()
        UiPrefs.showRatings = v
    }

    fun haptics(context: Context): Boolean = prefs(context).getBoolean(KEY_HAPTICS, true)

    fun setHaptics(context: Context, v: Boolean) {
        prefs(context).edit().putBoolean(KEY_HAPTICS, v).apply()
        UiPrefs.haptics = v
    }

    // ── Player: show remaining time instead of total duration ─────────────
    fun showRemaining(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_REMAINING, false)

    fun setShowRemaining(context: Context, v: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOW_REMAINING, v).apply()
    }

    /** Open the player in landscape fullscreen right away (like MX Player). */
    fun autoFullscreen(context: Context): Boolean = prefs(context).getBoolean(KEY_AUTO_FULLSCREEN, true)

    fun setAutoFullscreen(context: Context, v: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_FULLSCREEN, v).apply()
    }

    /** Last chosen play source: index in Server2.servers, or servers.size = torrent. */
    fun playSource(context: Context): Int = prefs(context).getInt(KEY_SOURCE, 0).coerceIn(0, 20)

    fun setPlaySource(context: Context, v: Int) {
        prefs(context).edit().putInt(KEY_SOURCE, v.coerceIn(0, 20)).apply()
    }

    // ── Reset ─────────────────────────────────────────────────────────────
    /** Resets every user setting to its default. The fixed TMDB key is not a setting and is unaffected. */
    fun resetAll(context: Context) {
        prefs(context).edit().clear().apply()
        UiPrefs.load(context)
    }
}
