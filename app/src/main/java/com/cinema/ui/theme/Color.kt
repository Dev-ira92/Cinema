package com.cinema.ui.theme

import androidx.compose.ui.graphics.Color

// Every colour comes from the selected theme (see AppTheme / Palette). They are plain properties, so
// all existing usages keep working and recompose when the theme changes.

// Backgrounds
val CinemaBackground: Color get() = AppTheme.palette.background
val CinemaBackgroundAlt: Color get() = AppTheme.palette.backgroundAlt
val CinemaSurface: Color get() = AppTheme.palette.surface
val CinemaCard: Color get() = AppTheme.palette.card
val CinemaElevated: Color get() = AppTheme.palette.elevated

// Brand
val CinemaPrimary: Color get() = AppTheme.palette.primary
val CinemaPrimaryLight: Color get() = AppTheme.palette.primaryLight
val CinemaPrimaryDeep: Color get() = AppTheme.palette.primaryDeep
val CinemaSecondary: Color get() = AppTheme.palette.secondary
val CinemaGold: Color get() = AppTheme.palette.gold

// Text
val CinemaText: Color get() = AppTheme.palette.text
val CinemaMuted: Color get() = AppTheme.palette.muted
val CinemaHint: Color get() = AppTheme.palette.hint

// Status
val CinemaGreen: Color get() = AppTheme.palette.green
val CinemaRed: Color get() = AppTheme.palette.red
val CinemaWarning: Color get() = AppTheme.palette.warning

// Borders / overlays
val CinemaBorder: Color get() = AppTheme.palette.border
val CinemaOverlay: Color get() = AppTheme.palette.overlay

// Content colors
val CinemaOnPrimary: Color get() = AppTheme.palette.onPrimary
val CinemaOnBackground: Color get() = AppTheme.palette.text
val CinemaOnSurface: Color get() = AppTheme.palette.text
