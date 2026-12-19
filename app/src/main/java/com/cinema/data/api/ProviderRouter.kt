package com.cinema.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Runs the ported providers inside the app (no external server needed).
 * Every provider runs in parallel; a failing provider never blocks the others.
 */
object ProviderRouter {

    private class Named(
        val name: String,
        val call: suspend (String, Boolean, Int, Int) -> Result<PortedSourcesResult>
    )

    private val allProviders = listOf(
        Named("Icefy") { id, tv, s, e -> PortedIcefy.resolve(id, tv, s, e) },
        Named("Popr") { id, tv, s, e -> PortedPopr.resolve(id, tv, s, e) },
        Named("VidSrc") { id, tv, s, e -> PortedVidSrc.resolve(id, tv, s, e) },
        Named("VixSrc") { id, tv, s, e -> PortedVixSrc.resolve(id, tv, s, e) },
        Named("VidRock") { id, tv, s, e -> PortedVidRock.resolve(id, tv, s, e) },
        Named("StreamMafia") { id, tv, s, e -> PortedStreamMafia.resolve(id, tv, s, e) },
        Named("CineSu") { id, tv, s, e -> PortedCineSu.resolve(id, tv, s, e) },
        Named("VidApi") { id, tv, s, e ->
            VidApiPlaybackClient.resolve(id, tv, s, e).map { PortedSourcesResult(it, emptyList()) }
        },
        Named("VidZee") { id, tv, s, e -> PortedVidZee.resolve(id, tv, s, e) },
        Named("Tulnex") { id, tv, s, e -> PortedTulnex.resolve(id, tv, s, e) },
        Named("Peachify") { id, tv, s, e -> PortedPeachify.resolve(id, tv, s, e) },
        Named("VidNest") { id, tv, s, e -> PortedVidNest.resolve(id, tv, s, e) },
        Named("FshareTV") { id, tv, s, e -> PortedFshare.resolve(id, tv, s, e) }
    )

    private val vidSrcProviders = listOf(
        Named("VidSrc") { id, tv, s, e -> PortedVidSrc.resolve(id, tv, s, e) },
        Named("VixSrc") { id, tv, s, e -> PortedVixSrc.resolve(id, tv, s, e) }
    )

    /** Every ported provider, merged into one list of playable sources. */
    suspend fun resolveAll(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<List<CineProResolvedSource>> =
        resolveGroup(allProviders, tmdbId, isTv, season, episode)

    /** Only the VidSrc family (VidSrc and VixSrc). */
    suspend fun resolveVidSrc(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<List<CineProResolvedSource>> =
        resolveGroup(vidSrcProviders, tmdbId, isTv, season, episode)

    private suspend fun resolveGroup(
        group: List<Named>,
        tmdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): Result<List<CineProResolvedSource>> = coroutineScope {
        val outcomes = group.map { provider ->
            async(Dispatchers.IO) { provider.name to provider.call(tmdbId, isTv, season, episode) }
        }.awaitAll()

        val sources = mutableListOf<CineProResolvedSource>()
        val errors = mutableListOf<String>()
        for ((name, result) in outcomes) {
            result.fold(
                onSuccess = { sources += it.sources },
                onFailure = { errors += "$name: ${it.message ?: "خطای نامشخص"}" }
            )
        }

        val unique = sources.distinctBy { it.url }
        if (unique.isEmpty()) {
            Result.failure(IllegalStateException(errors.joinToString("\n").ifBlank { "هیچ منبعی پیدا نشد." }))
        } else {
            Result.success(unique)
        }
    }
}
