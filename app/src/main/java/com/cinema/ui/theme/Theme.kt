package com.cinema.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CinemaDarkColors = darkColorScheme(
    primary = CinemaPrimary,
    onPrimary = CinemaOnPrimary,
    secondary = CinemaSecondary,
    onSecondary = Color(0xFF00252A),
    tertiary = CinemaGold,
    background = CinemaBackground,
    onBackground = CinemaOnBackground,
    surface = CinemaSurface,
    onSurface = CinemaOnSurface,
    surfaceVariant = CinemaCard,
    onSurfaceVariant = CinemaMuted,
    error = CinemaRed,
    outline = CinemaBorder,
    scrim = Color(0xB3000000)
)

private val base = Typography()

/**
 * Type scale. No letterSpacing on body/label styles on purpose: letter spacing breaks
 * Arabic-script letter joining, and most of the UI is Persian.
 *
 *  headlineMedium – page / movie title      titleLarge  – screen title
 *  headlineSmall  – person name             titleMedium – section / card title
 *  bodyLarge      – primary description     bodyMedium  – description text
 *  bodySmall      – helper text             labelLarge  – buttons
 *  labelMedium    – chips / badges          labelSmall  – tiny tags / status
 */
private val CinemaTypography = Typography(
    headlineLarge  = base.headlineLarge.copy(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold),
    headlineMedium = base.headlineMedium.copy(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold),
    headlineSmall  = base.headlineSmall.copy(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
    titleLarge     = base.titleLarge.copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium    = base.titleMedium.copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall     = base.titleSmall.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge      = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium     = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 23.sp),
    bodySmall      = base.bodySmall.copy(fontSize = 12.sp, lineHeight = 19.sp),
    labelLarge     = base.labelLarge.copy(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
    labelMedium    = base.labelMedium.copy(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium),
    labelSmall     = base.labelSmall.copy(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
)

private val CinemaMaterialShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small      = RoundedCornerShape(12.dp),
    medium     = RoundedCornerShape(16.dp),
    large      = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** The UI is Persian-first, so the whole composition tree is RTL (the player forces LTR locally). */
@Composable
fun CinemaTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = CinemaDarkColors,
            typography = CinemaTypography,
            shapes = CinemaMaterialShapes,
            content = content
        )
    }
}
