package com.cinema.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.cinema.data.UiPrefs
import com.cinema.ui.theme.CinemaBackground
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaPrimaryDeep
import com.cinema.ui.theme.CinemaSecondary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaSpacing

/**
 * How "heavy" a glass layer is.
 *  Subtle   – barely-there tint (inside other panels)
 *  Normal   – default panels
 *  Elevated – cards that sit above the page
 *  OnImage  – darker tint, used on top of posters so text stays readable
 *  Overlay  – almost opaque, used for dialogs / sheets / menus
 */
enum class GlassLevel { Subtle, Normal, Elevated, OnImage, Overlay }

// Brushes are created once (no per-recomposition allocations).
private val FillSubtle   = Brush.verticalGradient(listOf(Color(0x0FFFFFFF), Color(0x08FFFFFF)))
private val FillNormal   = Brush.verticalGradient(listOf(Color(0x1CFFFFFF), Color(0x0EFFFFFF)))
private val FillElevated = Brush.verticalGradient(listOf(Color(0x2AFFFFFF), Color(0x14FFFFFF)))
private val FillOnImage  = Brush.verticalGradient(listOf(Color(0x9907080D), Color(0xB307080D)))
private val FillOverlay  = Brush.verticalGradient(listOf(Color(0xF51C2030), Color(0xF5121521)))

/** Soft top highlight → faint bottom edge: reads as light hitting a glass rim. */
val GlassBorderBrush: Brush = Brush.verticalGradient(listOf(Color(0x47FFFFFF), Color(0x10FFFFFF)))
val GlassSelectedFill: Brush = Brush.horizontalGradient(
    listOf(CinemaPrimaryDeep.copy(alpha = 0.80f), CinemaPrimary.copy(alpha = 0.70f))
)
val GlassSelectedBorder: Brush = Brush.verticalGradient(listOf(Color(0xAAC9BFFF), Color(0x407B61FF)))
val GlassPrimaryGradient: Brush = Brush.horizontalGradient(listOf(CinemaPrimaryDeep, CinemaPrimary))

/** Translucent fill + fine light border. Shadows are intentionally not used on translucent layers. */
fun Modifier.glassSurface(
    shape: Shape = CinemaShapes.medium,
    level: GlassLevel = GlassLevel.Normal,
    selected: Boolean = false
): Modifier {
    val fill: Brush = if (selected) GlassSelectedFill else when (level) {
        GlassLevel.Subtle   -> FillSubtle
        GlassLevel.Normal   -> FillNormal
        GlassLevel.Elevated -> FillElevated
        GlassLevel.OnImage  -> FillOnImage
        GlassLevel.Overlay  -> FillOverlay
    }
    val border: Brush = if (selected) GlassSelectedBorder else GlassBorderBrush
    return this
        .background(fill, shape)
        .border(0.8.dp, border, shape)
}

/**
 * Clickable with a short press-scale animation (no ripple) and optional haptic tick.
 * Used by every tappable glass component so the feedback is consistent.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    pressedScale: Float = 0.96f,
    haptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = tween(durationMillis = 110),
        label = "pressScale"
    )
    val feedback = LocalHapticFeedback.current
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role
        ) {
            if (haptic && UiPrefs.haptics) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/** Animated "selected" layer that fades in over a glass shape (chips, segments). */
@Composable
fun BoxScope.GlassSelectionOverlay(selected: Boolean, shape: Shape) {
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "selection"
    )
    Box(
        Modifier
            .matchParentSize()
            .graphicsLayer { this.alpha = alpha }
            .background(GlassSelectedFill, shape)
            .border(0.8.dp, GlassSelectedBorder, shape)
    )
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = CinemaShapes.large,
    level: GlassLevel = GlassLevel.Normal,
    selected: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(CinemaSpacing.lg),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val clickModifier = if (onClick != null) Modifier.pressable(pressedScale = 0.98f, onClick = onClick) else Modifier
    Column(
        modifier = modifier
            .then(clickModifier)
            .glassSurface(shape, level, selected)
            .padding(contentPadding),
        content = content
    )
}

/** Page background: midnight black with two very soft ambient glows. */
@Composable
fun CinemaBackdrop(
    modifier: Modifier = Modifier,
    glow: Color = CinemaPrimary,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .background(CinemaBackground)
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glow.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.15f, 0f),
                        radius = size.minDimension * 0.95f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(CinemaSecondary.copy(alpha = 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.95f, size.height * 0.9f),
                        radius = size.minDimension * 0.85f
                    )
                )
            },
        content = content
    )
}
