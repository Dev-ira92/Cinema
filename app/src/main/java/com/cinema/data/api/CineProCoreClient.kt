package com.cinema.data.api

import android.content.Context

/** A playable stream resolved by one of the in-app providers. */
data class CineProResolvedSource(
    val id: String,
    val provider: String,
    val quality: String,
    val type: String,
    val url: String
)

/**
 * In-app replacement for the old CinePro Core server client.
 * No external server or URL is needed anymore: sources come from ProviderRouter.
 * validBase / health / configuredHost are kept so the existing screens still compile.
 */
object CineProCoreClient {
    fun isConfigured(context: Context): Boolean = true

    fun configuredHost(context: Context): String? = null

    fun validBase(value: String): Boolean = true

    suspend fun health(context: Context): Result<String> =
        Result.success("داخل برنامه (بدون سرور)")

    suspend fun resolve(
        context: Context,
        tmdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): Result<List<CineProResolvedSource>> =
        ProviderRouter.resolveAll(tmdbId, isTv, season, episode)
}
