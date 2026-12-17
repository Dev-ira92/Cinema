package com.cinema.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cinema.data.api.TmdbApi
import com.cinema.data.api.TmdbHit
import com.cinema.data.api.TmdbPerson
import com.cinema.data.api.TmdbPersonCredits
import com.cinema.data.api.toMediaItem
import com.cinema.data.model.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import java.util.Locale

data class PersonUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val person: TmdbPerson? = null,
    val titles: List<MediaItem> = emptyList()
)

class PersonViewModel : ViewModel() {

    private val _state = MutableStateFlow(PersonUiState())
    val state: StateFlow<PersonUiState> = _state.asStateFlow()

    private var loadedId: Int? = null

    fun load(personId: Int) {
        if (personId <= 0 || loadedId == personId) return
        loadedId = personId

        _state.value = PersonUiState(loading = true)

        viewModelScope.launch {
            try {
                val api = TmdbApi.service
                val person = api.person(personId, "en-US")
                val credits = api.personCredits(personId, "en-US")
                val titles = credits.toRelevantFilmography(person.knownForDepartment)

                _state.update { it.copy(loading = false, person = person, titles = titles) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loadedId = null
                _state.update { it.copy(loading = false, error = e.toMessage()) }
            }
        }
    }

    fun retry(personId: Int) {
        loadedId = null
        load(personId)
    }

    /**
     * TMDB combined_credits contains both cast and every crew department.
     * Mixing those lists makes an actor's page show unrelated production jobs.
     * Select only credits belonging to the person's primary department.
     */
    private fun TmdbPersonCredits.toRelevantFilmography(department: String?): List<MediaItem> {
        val dept = department.orEmpty().trim().lowercase(Locale.ROOT)
        val selected: List<TmdbHit> = when (dept) {
            "acting" -> cast.orEmpty().filter { hit ->
                val role = hit.character.orEmpty().lowercase(Locale.ROOT)
                role.isNotBlank() && !role.contains("self") &&
                    !role.contains("himself") && !role.contains("herself") &&
                    !role.contains("host") && !role.contains("uncredited")
            }
            "directing" -> crew.orEmpty().filter { it.job.equals("Director", ignoreCase = true) }
            "writing" -> crew.orEmpty().filter { hit ->
                val job = hit.job.orEmpty().lowercase(Locale.ROOT)
                job.contains("writer") || job.contains("screenplay") || job.contains("story")
            }
            "production" -> crew.orEmpty().filter { hit ->
                val job = hit.job.orEmpty().lowercase(Locale.ROOT)
                job.contains("producer") || job.contains("production")
            }
            "camera" -> crew.orEmpty().filter { hit ->
                val job = hit.job.orEmpty().lowercase(Locale.ROOT)
                job.contains("cinematograph") || job.contains("camera") || job.contains("director of photography")
            }
            "editing" -> crew.orEmpty().filter { it.job.orEmpty().contains("editor", ignoreCase = true) }
            "sound" -> crew.orEmpty().filter { it.job.orEmpty().contains("sound", ignoreCase = true) }
            "art" -> crew.orEmpty().filter { it.job.orEmpty().contains("art", ignoreCase = true) }
            else -> {
                // Unknown departments: prefer cast when present; otherwise show crew
                // only when the returned credit has a concrete job title.
                cast.orEmpty().takeIf { it.isNotEmpty() }
                    ?: crew.orEmpty().filter { !it.job.isNullOrBlank() }
            }
        }

        return selected
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }
            .distinctBy { "${it.mediaType}:${it.id}" }
            .sortedByDescending { it.popularity ?: 0.0 }
            .mapNotNull { it.toMediaItem() }
    }

    private fun Throwable.toMessage(): String = when (this) {
        is HttpException -> "Request failed (HTTP ${code()})."
        is IOException -> "Network error. TMDB is blocked in some countries; a VPN may be required."
        else -> "Something went wrong."
    }
}
