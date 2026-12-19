package com.cinema.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ProviderStatus { Idle, Running, Ok, Failed }

/** Result of the last run of one provider, so the UI can show each one separately. */
data class ProviderReport(
    val name: String,
    val status: ProviderStatus = ProviderStatus.Idle,
    val sources: List<CineProResolvedSource> = emptyList(),
    val error: String? = null
)

/**
 * Runs the in-app providers in parallel. Every provider reports its own status
 * (ok / failed with the reason), and a failing provider never blocks the others.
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

    /** Names of every provider, in display order. */
    val providerNames: List<String> = allProviders.map { it.name }

    private val _reports = MutableStateFlow(providerNames.associateWith { ProviderReport(it) })

    /** Latest report per provider name. Observed by the provider sheet. */
    val reports: StateFlow<Map<String, ProviderReport>> = _reports.asStateFlow()

    /** Every provider, merged into one list of playable sources. */
    suspend fun resolveAll(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<List<CineProResolvedSource>> =
        runGroup(allProviders, tmdbId, isTv, season, episode)

    /** Only VidSrc and VixSrc. */
    suspend fun resolveVidSrc(tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<List<CineProResolvedSource>> =
        runGroup(vidSrcProviders, tmdbId, isTv, season, episode)

    /** Runs a single provider again, for the "retry" button of that provider. */
    suspend fun resolveOne(name: String, tmdbId: String, isTv: Boolean, season: Int, episode: Int): Result<List<CineProResolvedSource>> {
        val provider = allProviders.firstOrNull { it.name == name }
            ?: return Result.failure(IllegalArgumentException("پرووایدر ناشناخته: $name"))
        return runGroup(listOf(provider), tmdbId, isTv, season, episode)
    }

    private fun setReport(report: ProviderReport) {
        _reports.update { it + (report.name to report) }
    }

    private suspend fun runGroup(
        group: List<Named>,
        tmdbId: String,
        isTv: Boolean,
        season: Int,
        episode: Int
    ): Result<List<CineProResolvedSource>> = coroutineScope {
        group.forEach { setReport(ProviderReport(it.name, ProviderStatus.Running)) }

        val outcomes = group.map { provider ->
            async(Dispatchers.IO) {
                val result = try {
                    provider.call(tmdbId, isTv, season, episode)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
                provider.name to result
            }
        }.awaitAll()

        val merged = mutableListOf<CineProResolvedSource>()
        val errors = mutableListOf<String>()
        for ((name, result) in outcomes) {
            result.fold(
                onSuccess = { ok ->
                    val list = ok.sources.distinctBy { it.url }
                    if (list.isEmpty()) {
                        setReport(ProviderReport(name, ProviderStatus.Failed, emptyList(), "هیچ لینکی برنگشت"))
                        errors += "$name: هیچ لینکی برنگشت"
                    } else {
                        setReport(ProviderReport(name, ProviderStatus.Ok, list, null))
                        merged += list
                    }
                },
                onFailure = { e ->
                    val message = e.message ?: "خطای نامشخص"
                    setReport(ProviderReport(name, ProviderStatus.Failed, emptyList(), message))
                    errors += "$name: $message"
                }
            )
        }

        val unique = merged.distinctBy { it.url }
        if (unique.isEmpty()) {
            Result.failure(IllegalStateException(errors.joinToString("\n").ifBlank { "هیچ منبعی پیدا نشد." }))
        } else {
            Result.success(unique)
        }
    }
}
