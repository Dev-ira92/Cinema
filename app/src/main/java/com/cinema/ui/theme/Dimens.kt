package com.cinema.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Spacing scale used by every screen. */
object CinemaSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Corner radii: one family of shapes for the whole app. */
object CinemaShapes {
    val small  = RoundedCornerShape(12.dp)
    val medium = RoundedCornerShape(16.dp)
    val large  = RoundedCornerShape(22.dp)
    val xlarge = RoundedCornerShape(28.dp)
    val pill   = RoundedCornerShape(50)
    val sheetTop = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

object CinemaDimens {
    /** Minimum touch target. */
    val minTouch = 48.dp
    /** Minimum poster card width used by the adaptive grids. */
    val posterMinWidth = 120.dp
    /** Max content width on tablets / landscape. */
    val contentMaxWidth = 720.dp
}
