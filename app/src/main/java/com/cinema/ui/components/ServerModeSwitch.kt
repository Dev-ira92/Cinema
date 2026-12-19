package com.cinema.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinema.ui.theme.CinemaGold
import com.cinema.ui.theme.CinemaMuted

/**
 * Compact animated switch between Cinema's two independent catalogues.
 * This is a client-side navigation control; it does not create or require a backend.
 */
@Composable
fun ServerModeSwitch(
    isGlobal: Boolean,
    onGlobalClick: () -> Unit,
    onInternalClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0x99161922))
            .padding(3.dp)
    ) {
        val half = maxWidth / 2
        val target = if (isGlobal) half else 0.dp
        val indicatorX by animateDpAsState(targetValue = target, label = "server-switch")
        Box(
            modifier = Modifier
                .offset(x = indicatorX)
                .height(36.dp)
                .fillMaxWidth(0.5f)
                .clip(RoundedCornerShape(21.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(CinemaGold.copy(alpha = 0.88f), Color(0xFFFFD96A))
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.5f)
                .height(36.dp)
                .clip(RoundedCornerShape(21.dp))
                .clickable(onClick = onInternalClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "داخلی",
                color = if (!isGlobal) Color(0xFF17130A) else CinemaMuted,
                fontSize = 12.sp,
                fontWeight = if (!isGlobal) FontWeight.Bold else FontWeight.Medium
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.5f)
                .height(36.dp)
                .clip(RoundedCornerShape(21.dp))
                .clickable(onClick = onGlobalClick),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "جهانی",
                color = if (isGlobal) Color(0xFF17130A) else CinemaMuted,
                fontSize = 12.sp,
                fontWeight = if (isGlobal) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
