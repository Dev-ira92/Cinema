package com.cinema.ui.components

import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaCard
import com.cinema.ui.theme.CinemaBorder
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.cinema.ui.components.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText

// ── Shimmer / skeleton ────────────────────────────────────────────────────────

/** Soft moving highlight used by skeleton placeholders. Only redraws, never re-measures. */
fun Modifier.shimmer(shape: Shape = CinemaShapes.medium): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val progress by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerProgress"
    )
    this
        .clip(shape)
        .background(CinemaBorder.copy(alpha = 0.5f))
        .drawBehind {
            val start = progress * size.width
            drawRect(
                Brush.linearGradient(
                    colors = listOf(Color.Transparent, CinemaBorder, Color.Transparent),
                    start = Offset(start, 0f),
                    end = Offset(start + size.width * 0.6f, size.height * 0.3f)
                )
            )
        }
}

/** Skeleton that matches a poster card (poster + two text lines). */
@Composable
fun PosterSkeleton(modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(2f / 3f).shimmer(CinemaShapes.medium))
        Box(Modifier.fillMaxWidth(0.85f).height(12.dp).shimmer(CinemaShapes.pill))
        Box(Modifier.fillMaxWidth(0.5f).height(10.dp).shimmer(CinemaShapes.pill))
    }
}

/** Generic text-line skeleton block (used for plot / info placeholders). */
@Composable
fun TextSkeleton(lines: Int = 3, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(lines) { index ->
            Box(
                Modifier
                    .fillMaxWidth(if (index == lines - 1) 0.6f else 1f)
                    .height(12.dp)
                    .shimmer(CinemaShapes.pill)
            )
        }
    }
}

// ── Loading ───────────────────────────────────────────────────────────────────

/** Spinner inside a glass pill (never a bare spinner on the page). */
@Composable
fun GlassLoading(
    modifier: Modifier = Modifier,
    label: String? = null,
    spinnerSize: Dp = 20.dp
) {
    Row(
        modifier = modifier
            .glassSurface(CinemaShapes.pill, GlassLevel.Normal)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(spinnerSize),
            strokeWidth = 2.dp,
            color = CinemaPrimaryLight
        )
        if (label != null) {
            Text(label, color = CinemaMuted, style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ── Error / empty ─────────────────────────────────────────────────────────────

@Composable
fun GlassErrorPanel(
    message: String,
    modifier: Modifier = Modifier,
    title: String = "مشکلی پیش آمد",
    icon: ImageVector = Icons.Rounded.ErrorOutline,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "تلاش مجدد"
) {
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(CinemaRed.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = CinemaRed, modifier = Modifier.size(26.dp))
            }
            Text(title, color = CinemaText, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(message, color = CinemaMuted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            if (onRetry != null) {
                Spacer(Modifier.height(4.dp))
                GlassButton(
                    text = retryLabel,
                    onClick = onRetry,
                    icon = Icons.Rounded.Refresh,
                    style = GlassButtonStyle.Glass,
                    height = 48.dp
                )
            }
        }
    }
}

@Composable
fun GlassEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.SearchOff
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .glassSurface(CircleShape, GlassLevel.Subtle),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = CinemaMuted, modifier = Modifier.size(30.dp))
        }
        Text(message, color = CinemaMuted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}

// ── Dialog / bottom sheet ─────────────────────────────────────────────────────

@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    dismissLabel: String = "بستن",
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            modifier = modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            shape = CinemaShapes.xlarge,
            level = GlassLevel.Overlay
        ) {
            Text(title, color = CinemaText, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            content()
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (confirmLabel != null && onConfirm != null) {
                    GlassButton(
                        text = confirmLabel,
                        onClick = onConfirm,
                        height = 48.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
                GlassButton(
                    text = dismissLabel,
                    onClick = onDismiss,
                    style = GlassButtonStyle.Glass,
                    height = 48.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassBottomSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = CinemaShapes.sheetTop,
        containerColor = CinemaCard.copy(alpha = 0.97f),
        scrimColor = Color(0x99000000),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .background(CinemaHint, CinemaShapes.pill)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    color = CinemaText,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                )
            }
            content()
        }
    }
}
