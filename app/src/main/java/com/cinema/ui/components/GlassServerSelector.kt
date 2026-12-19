package com.cinema.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinema.ui.theme.CinemaGold
import com.cinema.ui.theme.CinemaMuted

/** Compact animated glass selector for playback sources. */
@Composable
fun GlassServerSelector(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val container by animateColorAsState(
                if (selected) CinemaGold.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.045f),
                label = "server-chip-bg-$index"
            )
            val borderColor by animateColorAsState(
                if (selected) CinemaGold.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.10f),
                label = "server-chip-border-$index"
            )
            val elevation by animateDpAsState(if (selected) 3.dp else 0.dp, label = "server-chip-elevation-$index")
            Surface(
                modifier = Modifier.clickable { onSelect(index) },
                shape = RoundedCornerShape(50),
                color = container,
                border = BorderStroke(if (selected) 1.dp else 0.7.dp, borderColor),
                shadowElevation = elevation
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
                    color = if (selected) CinemaGold else CinemaMuted,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
