package com.cinema.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cinema.ui.theme.CinemaDimens
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaOnPrimary
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText

/**
 * Round glass icon button. The visual circle can be smaller than the touch target:
 * the hit area is always at least 48dp.
 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 42.dp,
    iconSize: Dp = 22.dp,
    enabled: Boolean = true,
    selected: Boolean = false,
    level: GlassLevel = GlassLevel.Normal,
    tint: Color = CinemaText
) {
    val touch = if (visualSize > CinemaDimens.minTouch) visualSize else CinemaDimens.minTouch
    Box(
        modifier = modifier
            .size(touch)
            .alpha(if (enabled) 1f else 0.4f)
            .pressable(enabled = enabled, pressedScale = 0.92f, haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(visualSize)
                .glassSurface(CircleShape, level, selected),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(iconSize))
        }
    }
}

enum class GlassButtonStyle { Primary, Glass }

/**
 * Wide action button. Primary = violet gradient with a very soft glow (the "Watch" button);
 * Glass = translucent secondary action.
 * States: normal, pressed (scale), disabled (dimmed), loading (spinner, not clickable).
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: GlassButtonStyle = GlassButtonStyle.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 56.dp
) {
    val shape = CinemaShapes.large
    val usePrimary = style == GlassButtonStyle.Primary && enabled
    val contentColor = when {
        usePrimary -> CinemaOnPrimary
        enabled -> CinemaText
        else -> CinemaHint
    }
    val surface = if (usePrimary) {
        Modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = CinemaPrimary.copy(alpha = 0.35f),
                spotColor = CinemaPrimary.copy(alpha = 0.55f)
            )
            .background(GlassPrimaryGradient, shape)
            .border(0.8.dp, GlassSelectedBorder, shape)
    } else {
        Modifier.glassSurface(shape, GlassLevel.Normal)
    }

    Box(
        modifier = modifier
            .height(height)
            .then(surface)
            .pressable(enabled = enabled && !loading, haptic = true, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
            } else if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(24.dp))
            }
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Filter / option chip. Selected state = gradient fill + check icon (not colour alone). */
@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else 0.4f)
            .pressable(enabled = enabled, role = Role.Tab, pressedScale = 0.94f, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .glassSurface(CinemaShapes.pill, GlassLevel.Subtle)
        ) {
            GlassSelectionOverlay(selected = selected, shape = CinemaShapes.pill)
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = CinemaText,
                        modifier = Modifier.size(16.dp)
                    )
                } else if (leadingIcon != null) {
                    Icon(leadingIcon, null, tint = CinemaMuted, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = label,
                    color = if (selected) CinemaText else CinemaMuted,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1
                )
            }
        }
    }
}
