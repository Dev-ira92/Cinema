package com.cinema.data

import android.content.Context

/**
 * In-memory UI preferences. Call init(ctx) once at app start.
 * Properties are readable without a context everywhere (Composables, adapters, etc).
 */
object UiPrefs {

    var posterSize  : Int     = 1
        private set
    var showRatings : Boolean = true
        private set
    var haptics     : Boolean = true
        private set

    fun init(ctx: Context) {
        posterSize  = AppPrefs.posterSize(ctx)
        showRatings = AppPrefs.showRatings(ctx)
        haptics     = AppPrefs.haptics(ctx)
    }

    fun setPosterSize(ctx: Context, v: Int) {
        posterSize = v
        AppPrefs.setPosterSize(ctx, v)
    }

    fun setShowRatings(ctx: Context, v: Boolean) {
        showRatings = v
        AppPrefs.setShowRatings(ctx, v)
    }

    fun setHaptics(ctx: Context, v: Boolean) {
        haptics = v
        AppPrefs.setHaptics(ctx, v)
    }
}
