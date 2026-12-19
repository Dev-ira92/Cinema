package com.cinema.data.api

import android.content.Context

/**
 * In-app replacement for the old VidSrc Scraper server client.
 * It no longer needs Node.js, Playwright or a server URL: VidSrc and VixSrc run inside the app.
 * validBase / health / isConfigured are kept so the existing screens still compile.
 */
object VidSrcScraperClient {
    fun validBase(value: String): Boolean = true

    fun isConfigured(context: Context): Boolean = true

    suspend fun health(context: Context): Result<String> =
        Result.success("داخل برنامه (بدون سرور)")

    suspend fun resolve(
        context: Context,
        tmdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): Result<List<CineProResolvedSource>> =
        ProviderRouter.resolveVidSrc(tmdbId, isTv, season, episode)
}
