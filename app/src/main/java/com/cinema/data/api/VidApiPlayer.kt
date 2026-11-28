package com.cinema.data.api

import android.net.Uri
import com.cinema.data.model.MediaIds

/**
 * The one and only player server (the same one the IMDbPlay extension uses).
 *   movie: /embed/movie/{imdb_id}
 *   tv:    /embed/tv/{imdb_id}?autonext=1   (season/episode are picked inside the player)
 * It only accepts IMDb ids (tt...).
 */
object Server2 {

    const val HOST = "proxy.garageband.rocks"

    private const val BASE = "https://$HOST/embed"

    fun watchUrl(imdbId: String?, isTv: Boolean): String? {
        val id = MediaIds.imdbOrNull(imdbId) ?: return null
        return if (isTv) "$BASE/tv/$id?autonext=1" else "$BASE/movie/$id"
    }

    fun isAllowedUrl(url: String): Boolean {
        val uri = Uri.parse(url)
        return uri.scheme == "https" && uri.host == HOST
    }
}
