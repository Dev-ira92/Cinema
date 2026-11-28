package com.cinema.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CinemaDarkColors = darkColorScheme(
    primary = CinemaPrimary,
    onPrimary = CinemaOnPrimary,

    secondary = CinemaSecondary,
    onSecondary = CinemaOnPrimary,

    tertiary = CinemaGreen,

    background = CinemaBackground,
    onBackground = CinemaOnBackground,

    surface = CinemaSurface,
    onSurface = CinemaOnSurface,

    error = CinemaRed,

    surfaceVariant = CinemaCard,
    onSurfaceVariant = CinemaMuted,

    outline = CinemaBorder
)

private val base = Typography()

private val CinemaTypography = Typography(
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    headlineSmall  = base.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge     = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium    = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall     = base.labelSmall.copy(letterSpacing = 0.6.sp),
    labelMedium    = base.labelMedium.copy(fontWeight = FontWeight.Medium)
)

private val CinemaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small      = RoundedCornerShape(12.dp),
    medium     = RoundedCornerShape(16.dp),
    large      = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CinemaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CinemaDarkColors,
        typography = CinemaTypography,
        shapes = CinemaShapes,
        content = content
    )
}
