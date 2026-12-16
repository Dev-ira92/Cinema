package com.cinema.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The account page's data (name, favourite genres, favourite actor), readable live by the UI.
 * [version] increases on every save so the home screen knows when to rebuild its personal rows.
 */
object UserProfile {
    var name by mutableStateOf("")
    var favGenres by mutableStateOf<List<String>>(emptyList())   // English genre names
    var actorId by mutableIntStateOf(0)
    var actorName by mutableStateOf("")
    var version by mutableIntStateOf(0)

    val hasFavorites: Boolean get() = favGenres.isNotEmpty() || actorId > 0

    fun load(context: Context) {
        name = AppPrefs.profileName(context)
        favGenres = AppPrefs.favGenres(context)
        actorId = AppPrefs.favActorId(context)
        actorName = AppPrefs.favActorName(context)
        version++
    }

    fun save(context: Context, newName: String, genres: List<String>, newActorId: Int, newActorName: String) {
        AppPrefs.saveProfile(context, newName, genres, newActorId, newActorName)
        load(context)
    }
}
