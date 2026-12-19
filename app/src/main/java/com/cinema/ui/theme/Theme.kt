package com.cinema.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun schemeFor(p: Palette) =
    if (p.isLight) lightColorScheme(
        primary = p.primary, onPrimary = p.onPrimary, secondary = p.secondary, onSecondary = Color.White,
        tertiary = p.gold, background = p.background, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.card, onSurfaceVariant = p.muted,
        error = p.red, outline = p.border, scrim = Color(0x66000000)
    ) else darkColorScheme(
        primary = p.primary, onPrimary = p.onPrimary, secondary = p.secondary, onSecondary = Color(0xFF00252A),
        tertiary = p.gold, background = p.background, onBackground = p.text,
        surface = p.surface, onSurface = p.text, surfaceVariant = p.card, onSurfaceVariant = p.muted,
        error = p.red, outline = p.border, scrim = Color(0xB3000000)
    )

private val base = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.copy(fontFamily = CinemaFontFamily),
        displayMedium = t.displayMedium.copy(fontFamily = CinemaFontFamily),
        displaySmall = t.displaySmall.copy(fontFamily = CinemaFontFamily),
        headlineLarge = t.headlineLarge.copy(fontFamily = CinemaFontFamily),
        headlineMedium = t.headlineMedium.copy(fontFamily = CinemaFontFamily),
        headlineSmall = t.headlineSmall.copy(fontFamily = CinemaFontFamily),
        titleLarge = t.titleLarge.copy(fontFamily = CinemaFontFamily),
        titleMedium = t.titleMedium.copy(fontFamily = CinemaFontFamily),
        titleSmall = t.titleSmall.copy(fontFamily = CinemaFontFamily),
        bodyLarge = t.bodyLarge.copy(fontFamily = CinemaFontFamily),
        bodyMedium = t.bodyMedium.copy(fontFamily = CinemaFontFamily),
        bodySmall = t.bodySmall.copy(fontFamily = CinemaFontFamily),
        labelLarge = t.labelLarge.copy(fontFamily = CinemaFontFamily),
        labelMedium = t.labelMedium.copy(fontFamily = CinemaFontFamily),
        labelSmall = t.labelSmall.copy(fontFamily = CinemaFontFamily)
    )
}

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
    extraSmall = RoundedCornerShape(4.dp),
    small      = RoundedCornerShape(8.dp),
    medium     = RoundedCornerShape(12.dp),
    large      = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

/** Persian/Arabic UI is RTL, other app languages LTR (the player forces LTR locally). */
@Composable
fun CinemaTheme(content: @Composable () -> Unit) {
    val palette = AppTheme.palette
    val scheme = remember(palette.id) { schemeFor(palette) }

    // Dark icons in the status/navigation bar on a light theme, light icons on a dark one.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? Activity)?.window?.let { w ->
                WindowCompat.getInsetsController(w, view).apply {
                    isAppearanceLightStatusBars = palette.isLight
                    isAppearanceLightNavigationBars = palette.isLight
                }
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides (if (com.cinema.data.I18n.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr)) {
        MaterialTheme(
            colorScheme = scheme,
            typography = CinemaTypography,
            shapes = CinemaMaterialShapes,
            content = content
        )
    }
}
