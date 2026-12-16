package com.cinema.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.cinema.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaText
import kotlin.math.PI
import kotlin.math.atan2

/**
 * Animated three-line menu button that morphs into an X (same idea as the Uiverse hamburger
 * the app owner picked): top and bottom lines slide to the centre and rotate, the middle fades.
 */
@Composable
fun HamburgerToggle(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "hamburger"
    )
    Box(
        modifier = modifier
            .size(38.dp)
            .glassSurface(CircleShape, GlassLevel.Subtle, expanded)
            .pressable(pressedScale = 0.92f, haptic = true, onClick = onClick)
            .semantics { contentDescription = if (expanded) "بستن منو" else "باز کردن منو" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(22.dp)) {
            val w = size.width
            val cx = w / 2f
            val cy = size.height / 2f
            val gap = size.height * 0.3f
            val len = w * 0.78f
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            fun line(y: Float, angle: Float, alpha: Float) {
                rotate(angle, pivot = Offset(cx, cy)) {
                    drawLine(
                        color = Color.White.copy(alpha = alpha),
                        start = Offset(cx - len / 2f, y),
                        end = Offset(cx + len / 2f, y),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round
                    )
                }
            }
            line(cy - gap * (1f - p), 45f * p, 1f)
            line(cy, 0f, 1f - p)
            line(cy + gap * (1f - p), -45f * p, 1f)
        }
    }
}

/**
 * Small ring that replaces the long seek bar. The filled arc is the part already watched
 * (clockwise from the top), the centre shows the time left. Tap or drag around the ring to seek.
 */
@Composable
fun CircularSeek(
    progress: Float,
    centerText: String,
    onChange: (Float) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ringSize: androidx.compose.ui.unit.Dp = 64.dp
) {
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinish)
    fun fractionAt(pos: Offset, w: Float, h: Float): Float {
        val a = atan2(pos.y - h / 2f, pos.x - w / 2f)              // -π..π, 0 = right
        return ((a + PI / 2).toFloat().let { if (it < 0) it + 2f * PI.toFloat() else it } / (2f * PI.toFloat()))
            .coerceIn(0f, 1f)
    }
    Box(
        modifier = modifier
            .size(ringSize)
            .glassSurface(CircleShape, GlassLevel.Subtle)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { pos ->
                    change(fractionAt(pos, size.width.toFloat(), size.height.toFloat())); finish()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { pos -> change(fractionAt(pos, size.width.toFloat(), size.height.toFloat())) },
                    onDragEnd = { finish() },
                    onDragCancel = { finish() },
                    onDrag = { c, _ ->
                        c.consume()
                        change(fractionAt(c.position, size.width.toFloat(), size.height.toFloat()))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(ringSize - 8.dp)) {
            val sw = 4.dp.toPx()
            val inset = sw / 2f
            val d = Size(size.width - sw, size.height - sw)
            drawArc(
                color = Color(0x44FFFFFF), startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = Offset(inset, inset), size = d, style = Stroke(sw)
            )
            drawArc(
                color = CinemaPrimaryLight, startAngle = -90f, sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false, topLeft = Offset(inset, inset), size = d,
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        Text(centerText, color = CinemaText, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
    }
}
