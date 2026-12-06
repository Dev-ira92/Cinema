package com.cinema.data

import android.content.Context

/**
 * Lightweight wrappers that read from AppPrefs — kept as a separate
 * object so screens that only need UI prefs don't import everything.
 */
object UiPrefs {

    fun posterSize(ctx: Context)  : Int     = AppPrefs.posterSize(ctx)
    fun showRatings(ctx: Context) : Boolean = AppPrefs.showRatings(ctx)
    fun haptics(ctx: Context)     : Boolean = AppPrefs.haptics(ctx)

    fun setPosterSize(ctx: Context, v: Int)      = AppPrefs.setPosterSize(ctx, v)
    fun setShowRatings(ctx: Context, v: Boolean) = AppPrefs.setShowRatings(ctx, v)
    fun setHaptics(ctx: Context, v: Boolean)     = AppPrefs.setHaptics(ctx, v)
}
