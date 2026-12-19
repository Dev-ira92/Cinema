package com.cinema.data

import android.content.Context
import com.cinema.BuildConfig

object AppPrefs {

    data class SubtitleLanguage(val code: String, val label: String)
    data class ContentLanguage(val code: String, val label: String, val flag: String)
    data class PlaybackSpeed(val value: Float, val label: String)
    data class PickRules(
        val preferredResolution: String = "1080p",
        val minimumSeeds: Int = 5,
        val maximumSizeGb: Int = 0,
        val preferHdr: Boolean = true,
        // prefer_non_cam: rank theatrical releases higher without hiding CAM/TS.
        // show_all: no CAM/TS penalty or filtering. exclude_cam: remove CAM/TS results.
        val camReleaseMode: String = CAM_MODE_PREFER_NON_CAM,
        val preferredAudioLanguage: String = "any",
        val preferredSubtitleLanguage: String = "any",
        val hdrMode: String = HDR_MODE_PREFER_HDR,
        val preferAtmos: Boolean = false,
        val minimumSizeGb: Int = 0,
        val preferredReleaseGroups: String = "",
        val blockedReleaseGroups: String = "",
        val blockedKeywords: String = ""
    )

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
    private const val KEY_SUBTITLE_DELAY_MS = "subtitle_delay_ms"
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
    private const val KEY_APP_LANG         = "app_lang"
    private const val KEY_TRANSLATE_LANG   = "translate_lang"
    private const val KEY_PROFILE_NAME     = "profile_name"
    private const val KEY_FAV_GENRES       = "profile_fav_genres"
    private const val KEY_FAV_ACTOR_ID     = "profile_fav_actor_id"
    private const val KEY_FAV_ACTOR_NAME   = "profile_fav_actor_name"
    private const val KEY_UNIT3D_URL       = "unit3d_tracker_url"
    private const val KEY_UNIT3D_TOKEN     = "unit3d_api_token"
    private const val KEY_JACKETT_URL      = "jackett_base_url"
    private const val KEY_JACKETT_KEY      = "jackett_api_key"
    private const val KEY_PROWLARR_URL     = "prowlarr_base_url"
    private const val KEY_PROWLARR_KEY    = "prowlarr_api_key"
    private const val KEY_PICK_RESOLUTION = "pick_preferred_resolution"
    private const val KEY_PICK_MIN_SEEDS = "pick_minimum_seeds"
    private const val KEY_PICK_MAX_SIZE = "pick_maximum_size_gb"
    private const val KEY_PICK_HDR = "pick_prefer_hdr"
    private const val KEY_PICK_EXCLUDE_CAM = "pick_exclude_cam" // Legacy key; retained for safe upgrade compatibility.
    private const val KEY_PICK_CAM_RELEASE_MODE = "pick_cam_release_mode"
    private const val KEY_PICK_AUDIO_LANGUAGE = "pick_audio_language"
    private const val KEY_PICK_SUBTITLE_LANGUAGE = "pick_subtitle_language"

    const val HDR_MODE_ANY = "any"
    const val HDR_MODE_PREFER_HDR = "prefer_hdr"
    const val HDR_MODE_PREFER_DV = "prefer_dv"
    const val HDR_MODE_REQUIRE_HDR = "require_hdr"
    const val HDR_MODE_REQUIRE_DV = "require_dv"
    private const val KEY_PICK_HDR_MODE = "pick_hdr_mode"
    private const val KEY_PICK_ATMOS = "pick_prefer_atmos"
    private const val KEY_PICK_MIN_SIZE = "pick_minimum_size_gb"
    private const val KEY_PICK_PREFERRED_GROUPS = "pick_preferred_release_groups"
    private const val KEY_PICK_BLOCKED_GROUPS = "pick_blocked_release_groups"
    private const val KEY_PICK_BLOCKED_KEYWORDS = "pick_blocked_keywords"

    const val CAM_MODE_PREFER_NON_CAM = "prefer_non_cam"
    const val CAM_MODE_SHOW_ALL = "show_all"
    const val CAM_MODE_EXCLUDE = "exclude_cam"
    val PICK_LANGUAGE_CODES = setOf("any", "fa", "en", "ar", "tr", "ja", "fr", "de", "ru", "es", "hi")

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Keep legacy keys for Global; Internal player preferences use an isolated namespace. */
    private fun playerKey(key: String, source: String): String =
        if (source.equals("internal", ignoreCase = true)) "internal_$key" else key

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
    fun subtitleLang(context: Context, source: String = "global"): String =
        prefs(context).getString(playerKey(KEY_SUBTITLE_LANG, source), "en") ?: "en"

    fun setSubtitleLang(context: Context, code: String, source: String = "global") {
        prefs(context).edit().putString(playerKey(KEY_SUBTITLE_LANG, source), code).apply()
    }

    /** Offset applied while converting external SRT/VTT/ASS subtitle files. */
    fun subtitleDelayMs(context: Context, source: String = "global"): Int =
        prefs(context).getInt(playerKey(KEY_SUBTITLE_DELAY_MS, source), 0).coerceIn(-5000, 5000)

    fun setSubtitleDelayMs(context: Context, value: Int, source: String = "global") {
        prefs(context).edit().putInt(playerKey(KEY_SUBTITLE_DELAY_MS, source), value.coerceIn(-5000, 5000)).apply()
    }

    // ── Content language ──────────────────────────────────────────────────
    fun contentLang(context: Context): String =
        prefs(context).getString(KEY_CONTENT_LANG, "en-US") ?: "en-US"

    fun setContentLang(context: Context, code: String) {
        prefs(context).edit().putString(KEY_CONTENT_LANG, code).apply()
    }

    // ── Playback speed ────────────────────────────────────────────────────
    fun playbackSpeed(context: Context, source: String = "global"): Float =
        prefs(context).getFloat(playerKey(KEY_PLAYBACK_SPEED, source), 1.0f)

    fun setPlaybackSpeed(context: Context, speed: Float, source: String = "global") {
        prefs(context).edit().putFloat(playerKey(KEY_PLAYBACK_SPEED, source), speed).apply()
    }

    // ── Auto-play ─────────────────────────────────────────────────────────
    fun autoPlay(context: Context, source: String = "global"): Boolean =
        prefs(context).getBoolean(playerKey(KEY_AUTO_PLAY, source), false)

    fun setAutoPlay(context: Context, v: Boolean, source: String = "global") {
        prefs(context).edit().putBoolean(playerKey(KEY_AUTO_PLAY, source), v).apply()
    }

    // ── Skip intro ────────────────────────────────────────────────────────
    fun skipIntro(context: Context, source: String = "global"): Boolean =
        prefs(context).getBoolean(playerKey(KEY_SKIP_INTRO, source), false)

    fun setSkipIntro(context: Context, v: Boolean, source: String = "global") {
        prefs(context).edit().putBoolean(playerKey(KEY_SKIP_INTRO, source), v).apply()
    }

    // ── Gesture seek ─────────────────────────────────────────────────────
    fun gestureSeek(context: Context, source: String = "global"): Boolean =
        prefs(context).getBoolean(playerKey(KEY_GESTURE_SEEK, source), true)

    fun setGestureSeek(context: Context, v: Boolean, source: String = "global") {
        prefs(context).edit().putBoolean(playerKey(KEY_GESTURE_SEEK, source), v).apply()
    }

    // ── Seek seconds ──────────────────────────────────────────────────────
    fun seekSeconds(context: Context, source: String = "global"): Int =
        prefs(context).getInt(playerKey(KEY_SEEK_SECONDS, source), 10)

    fun setSeekSeconds(context: Context, v: Int, source: String = "global") {
        prefs(context).edit().putInt(playerKey(KEY_SEEK_SECONDS, source), v).apply()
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
    fun showRemaining(context: Context, source: String = "global"): Boolean =
        prefs(context).getBoolean(playerKey(KEY_SHOW_REMAINING, source), false)

    fun setShowRemaining(context: Context, v: Boolean, source: String = "global") {
        prefs(context).edit().putBoolean(playerKey(KEY_SHOW_REMAINING, source), v).apply()
    }

    /** Open the player in landscape fullscreen right away (like MX Player). */
    fun autoFullscreen(context: Context, source: String = "global"): Boolean =
        prefs(context).getBoolean(playerKey(KEY_AUTO_FULLSCREEN, source), true)

    fun setAutoFullscreen(context: Context, v: Boolean, source: String = "global") {
        prefs(context).edit().putBoolean(playerKey(KEY_AUTO_FULLSCREEN, source), v).apply()
    }

    /** Last chosen source: five legacy embeds, CinePro Core, VidSrc Scraper, on-device CineSu, then Torrent. */
    fun playSource(context: Context): Int {
        val p = prefs(context)
        val version = p.getInt("play_source_order_version", 0)
        val old = p.getInt(KEY_SOURCE, 0)
        val migrated = when {
            version < 1 -> if (!p.contains(KEY_SOURCE)) 0 else when (old) {
                0 -> 2 // Vidfast
                1 -> 3 // Cinezo
                2 -> 4 // VAPLayer
                3 -> 8 // Torrent
                else -> old.coerceIn(0, 20)
            }
            version < 2 -> when (old) {
                0 -> 0 // VidLink
                1 -> 2 // Vidfast
                2 -> 3 // Cinezo
                3 -> 4 // VAPLayer
                4 -> 8 // Torrent
                else -> old.coerceIn(0, 20)
            }
            version < 3 -> if (old == 5) 8 else old.coerceIn(0, 20) // old Torrent index
            version < 4 -> if (old == 6) 8 else old.coerceIn(0, 20) // v3 CinePro-only preview
            version < 5 -> if (old == 7) 8 else old.coerceIn(0, 20) // move saved Torrent after new on-device CineSu
            else -> old.coerceIn(0, 20)
        }
        if (version < 5) p.edit().putInt(KEY_SOURCE, migrated).putInt("play_source_order_version", 5).apply()
        return migrated
    }

    fun setPlaySource(context: Context, v: Int) {
        prefs(context).edit().putInt(KEY_SOURCE, v.coerceIn(0, 20))
            .putInt("play_source_order_version", 5).apply()
    }

    // ── Personal CinePro Core connection ──────────────────────────────────
    private const val KEY_CINEPRO_BASE_URL = "cinepro_core_base_url"

    fun cineProBaseUrl(context: Context): String =
        prefs(context).getString(KEY_CINEPRO_BASE_URL, "").orEmpty().trim().trimEnd('/')

    fun setCineProBaseUrl(context: Context, value: String) {
        prefs(context).edit().putString(KEY_CINEPRO_BASE_URL, value.trim().trimEnd('/')).apply()
    }

    private const val KEY_VIDSRC_SCRAPER_URL = "vidsrc_scraper_base_url"
    private const val KEY_BACKEND_STREAM_HOSTS = "backend_stream_hosts"

    fun vidSrcScraperBaseUrl(context: Context): String =
        prefs(context).getString(KEY_VIDSRC_SCRAPER_URL, "").orEmpty().trim().trimEnd('/')

    fun setVidSrcScraperBaseUrl(context: Context, value: String) {
        prefs(context).edit().putString(KEY_VIDSRC_SCRAPER_URL, value.trim().trimEnd('/')).apply()
    }

    fun rememberBackendStreamHost(context: Context, host: String) {
        val clean = host.trim().lowercase().takeIf { it.isNotBlank() } ?: return
        val current = prefs(context).getString(KEY_BACKEND_STREAM_HOSTS, "").orEmpty()
            .split(',').map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
        val updated = (listOf(clean) + current.filterNot { it == clean }).take(20)
        prefs(context).edit().putString(KEY_BACKEND_STREAM_HOSTS, updated.joinToString(",")).apply()
    }

    fun isBackendStreamHost(context: Context, host: String): Boolean =
        host.lowercase() in prefs(context).getString(KEY_BACKEND_STREAM_HOSTS, "").orEmpty()
            .split(',').map { it.trim() }.filter { it.isNotBlank() }

    // ── App language (whole UI) ───────────────────────────────────────────
    fun appLang(context: Context): String = prefs(context).getString(KEY_APP_LANG, "fa") ?: "fa"

    fun setAppLang(context: Context, code: String) {
        prefs(context).edit().putString(KEY_APP_LANG, code).apply()
    }

    /** Language that overviews and biographies are translated into (the "translate" button). */
    fun translateLang(context: Context): String = prefs(context).getString(KEY_TRANSLATE_LANG, "fa") ?: "fa"

    fun setTranslateLang(context: Context, code: String) {
        prefs(context).edit().putString(KEY_TRANSLATE_LANG, code).apply()
    }

    // ── Account / profile ─────────────────────────────────────────────────
    fun profileName(context: Context): String = prefs(context).getString(KEY_PROFILE_NAME, "") ?: ""

    /** Favourite genres, stored by their English name (stable, see ExploreData.genres). */
    fun favGenres(context: Context): List<String> =
        (prefs(context).getString(KEY_FAV_GENRES, "") ?: "").split(",").map { it.trim() }.filter { it.isNotEmpty() }

    fun favActorId(context: Context): Int = prefs(context).getInt(KEY_FAV_ACTOR_ID, 0)
    fun favActorName(context: Context): String = prefs(context).getString(KEY_FAV_ACTOR_NAME, "") ?: ""

    fun saveProfile(context: Context, name: String, genres: List<String>, actorId: Int, actorName: String) {
        prefs(context).edit()
            .putString(KEY_PROFILE_NAME, name.trim())
            .putString(KEY_FAV_GENRES, genres.joinToString(","))
            .putInt(KEY_FAV_ACTOR_ID, actorId)
            .putString(KEY_FAV_ACTOR_NAME, actorName)
            .apply()
    }

    // ── UNIT3D private tracker ────────────────────────────────────────────
    fun unit3dUrl(context: Context): String =
        prefs(context).getString(KEY_UNIT3D_URL, "") ?: ""

    fun unit3dToken(context: Context): String = readSecret(context, KEY_UNIT3D_TOKEN)

    fun setUnit3dCredentials(context: Context, url: String, token: String) {
        prefs(context).edit().putString(KEY_UNIT3D_URL, url.trim().trimEnd('/')).apply()
        writeSecret(context, KEY_UNIT3D_TOKEN, token.trim())
    }

    // ── Jackett / Prowlarr ─────────────────────────────────────────────────
    fun jackettUrl(context: Context): String = prefs(context).getString(KEY_JACKETT_URL, "") ?: ""
    fun jackettApiKey(context: Context): String = readSecret(context, KEY_JACKETT_KEY)
    fun setJackettCredentials(context: Context, url: String, key: String) {
        prefs(context).edit().putString(KEY_JACKETT_URL, url.trim().trimEnd('/')).apply()
        writeSecret(context, KEY_JACKETT_KEY, key.trim())
    }

    fun prowlarrUrl(context: Context): String = prefs(context).getString(KEY_PROWLARR_URL, "") ?: ""
    fun prowlarrApiKey(context: Context): String = readSecret(context, KEY_PROWLARR_KEY)
    fun setProwlarrCredentials(context: Context, url: String, key: String) {
        prefs(context).edit().putString(KEY_PROWLARR_URL, url.trim().trimEnd('/')).apply()
        writeSecret(context, KEY_PROWLARR_KEY, key.trim())
    }

    /** Read encrypted credentials, migrating older plaintext values once when possible. */
    private fun readSecret(context: Context, key: String): String {
        val encrypted = CredentialVault.read(context, key)
        if (encrypted.isNotEmpty()) return encrypted
        val legacy = prefs(context).getString(key, "") ?: ""
        if (legacy.isNotEmpty() && CredentialVault.write(context, key, legacy)) {
            prefs(context).edit().remove(key).apply()
            return legacy
        }
        return legacy
    }

    /** Never writes a credential in plaintext. A failed encryption leaves the previous value intact. */
    private fun writeSecret(context: Context, key: String, value: String) {
        if (value.isEmpty()) {
            CredentialVault.remove(context, key)
            prefs(context).edit().remove(key).apply()
        } else if (CredentialVault.write(context, key, value)) {
            prefs(context).edit().remove(key).apply()
        }
    }


    // ── Torrent source preferences ────────────────────────────────────────
    data class TorrentProvider(val id: String, val label: String)

    val torrentProviders = listOf(
        TorrentProvider("knaben", "Knaben"),
        TorrentProvider("torrentscsv", "TorrentsCSV"),
        TorrentProvider("thepiratebay", "The Pirate Bay"),
        TorrentProvider("nyaa", "Nyaa"),
        TorrentProvider("yts", "YTS"),
        TorrentProvider("subsplease", "SubsPlease"),
        TorrentProvider("bitsearch", "BitSearch"),
        TorrentProvider("eztv", "EZTV"),
        TorrentProvider("torrentfunk", "TorrentFunk"),
        TorrentProvider("limetorrents", "LimeTorrents"),
        TorrentProvider("unit3d", "UNIT3D"),
        TorrentProvider("jackett", "Jackett"),
        TorrentProvider("prowlarr", "Prowlarr")
    )

    private const val KEY_TORRENT_PROVIDER_ORDER = "torrent_provider_order"
    private const val KEY_TORRENT_PROVIDER_ENABLED = "torrent_provider_enabled_"

    fun torrentProviderOrder(context: Context): List<String> {
        val saved = prefs(context).getString(KEY_TORRENT_PROVIDER_ORDER, null)
            ?.split(",")?.filter { id -> torrentProviders.any { it.id == id } }.orEmpty()
        return (saved + torrentProviders.map { it.id }).distinct()
    }

    fun setTorrentProviderOrder(context: Context, order: List<String>) {
        val normalized = (order.filter { id -> torrentProviders.any { it.id == id } } + torrentProviders.map { it.id }).distinct()
        prefs(context).edit().putString(KEY_TORRENT_PROVIDER_ORDER, normalized.joinToString(",")).apply()
    }

    fun isTorrentProviderEnabled(context: Context, id: String): Boolean =
        prefs(context).getBoolean(KEY_TORRENT_PROVIDER_ENABLED + id, true)

    fun setTorrentProviderEnabled(context: Context, id: String, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TORRENT_PROVIDER_ENABLED + id, enabled).apply()
    }

    fun enabledTorrentProviders(context: Context): Set<String> =
        torrentProviders.filter { isTorrentProviderEnabled(context, it.id) }.map { it.id }.toSet()


    // ── Torrent Pick Rules ─────────────────────────────────────────────────
    fun pickRules(context: Context): PickRules {
        val p = prefs(context)
        return PickRules(
            preferredResolution = p.getString(KEY_PICK_RESOLUTION, "1080p") ?: "1080p",
            minimumSeeds = p.getInt(KEY_PICK_MIN_SEEDS, 5).coerceIn(0, 100),
            maximumSizeGb = p.getInt(KEY_PICK_MAX_SIZE, 0).coerceIn(0, 200),
            preferHdr = p.getBoolean(KEY_PICK_HDR, true),
            camReleaseMode = p.getString(KEY_PICK_CAM_RELEASE_MODE, CAM_MODE_PREFER_NON_CAM)
                ?.takeIf { it in setOf(CAM_MODE_PREFER_NON_CAM, CAM_MODE_SHOW_ALL, CAM_MODE_EXCLUDE) }
                ?: CAM_MODE_PREFER_NON_CAM,
            preferredAudioLanguage = p.getString(KEY_PICK_AUDIO_LANGUAGE, "any")
                ?.takeIf { it in PICK_LANGUAGE_CODES } ?: "any",
            preferredSubtitleLanguage = p.getString(KEY_PICK_SUBTITLE_LANGUAGE, "any")
                ?.takeIf { it in PICK_LANGUAGE_CODES } ?: "any",
            hdrMode = p.getString(KEY_PICK_HDR_MODE, HDR_MODE_PREFER_HDR)
                ?.takeIf { it in setOf(HDR_MODE_ANY, HDR_MODE_PREFER_HDR, HDR_MODE_PREFER_DV, HDR_MODE_REQUIRE_HDR, HDR_MODE_REQUIRE_DV) }
                ?: HDR_MODE_PREFER_HDR,
            preferAtmos = p.getBoolean(KEY_PICK_ATMOS, false),
            minimumSizeGb = p.getInt(KEY_PICK_MIN_SIZE, 0).coerceIn(0, 100),
            preferredReleaseGroups = p.getString(KEY_PICK_PREFERRED_GROUPS, "") ?: "",
            blockedReleaseGroups = p.getString(KEY_PICK_BLOCKED_GROUPS, "") ?: "",
            blockedKeywords = p.getString(KEY_PICK_BLOCKED_KEYWORDS, "") ?: ""
        )
    }

    fun setPickRules(context: Context, rules: PickRules) {
        prefs(context).edit()
            .putString(KEY_PICK_RESOLUTION, rules.preferredResolution)
            .putInt(KEY_PICK_MIN_SEEDS, rules.minimumSeeds.coerceIn(0, 100))
            .putInt(KEY_PICK_MAX_SIZE, rules.maximumSizeGb.coerceIn(0, 200))
            .putBoolean(KEY_PICK_HDR, rules.preferHdr)
            .putString(KEY_PICK_CAM_RELEASE_MODE, rules.camReleaseMode.takeIf {
                it in setOf(CAM_MODE_PREFER_NON_CAM, CAM_MODE_SHOW_ALL, CAM_MODE_EXCLUDE)
            } ?: CAM_MODE_PREFER_NON_CAM)
            .putString(KEY_PICK_AUDIO_LANGUAGE, rules.preferredAudioLanguage.takeIf { it in PICK_LANGUAGE_CODES } ?: "any")
            .putString(KEY_PICK_SUBTITLE_LANGUAGE, rules.preferredSubtitleLanguage.takeIf { it in PICK_LANGUAGE_CODES } ?: "any")
            .putString(KEY_PICK_HDR_MODE, rules.hdrMode.takeIf { it in setOf(HDR_MODE_ANY, HDR_MODE_PREFER_HDR, HDR_MODE_PREFER_DV, HDR_MODE_REQUIRE_HDR, HDR_MODE_REQUIRE_DV) } ?: HDR_MODE_PREFER_HDR)
            .putBoolean(KEY_PICK_ATMOS, rules.preferAtmos)
            .putInt(KEY_PICK_MIN_SIZE, rules.minimumSizeGb.coerceIn(0, 100))
            .putString(KEY_PICK_PREFERRED_GROUPS, rules.preferredReleaseGroups.take(500))
            .putString(KEY_PICK_BLOCKED_GROUPS, rules.blockedReleaseGroups.take(500))
            .putString(KEY_PICK_BLOCKED_KEYWORDS, rules.blockedKeywords.take(500))
            .apply()
    }

    // ── Reset ─────────────────────────────────────────────────────────────
    /** Resets every user setting to its default. The fixed TMDB key is not a setting and is unaffected. */
    fun resetAll(context: Context) {
        prefs(context).edit().clear().apply()
        CredentialVault.clearAll(context)
        UiPrefs.load(context)
        UserProfile.load(context)
        I18n.reload(context)
        com.cinema.ui.theme.AppTheme.load(context)
    }
}
