package com.cinema.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Appearance preferences that the UI reads live (Compose snapshot state):
 * changing one in Settings updates every screen immediately.
 */
object UiPrefs {
    /** 0 = small posters, 1 = medium, 2 = large */
    var posterSize by mutableStateOf(1)
    var showRatings by mutableStateOf(true)
    var haptics by mutableStateOf(true)

    fun load(context: Context) {
        posterSize = AppPrefs.posterSize(context)
        showRatings = AppPrefs.showRatings(context)
        haptics = AppPrefs.haptics(context)
    }
}
