package com.cinema.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaShapes

class BottomBarItem(val route: String, val label: String, val icon: ImageVector)

/**
 * Floating glass bar at the bottom of the Global pages.
 * The selected tab widens into a pill and shows its label; the others show only the icon,
 * so four tabs fit on a narrow phone and stay readable on tablets.
 */
@Composable
fun CinemaBottomBar(items: List<BottomBarItem>, currentRoute: String?, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .glassSurface(CinemaShapes.pill, GlassLevel.Elevated, false)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            val selected = currentRoute == item.route
            val tint = if (selected) CinemaPrimaryLight else CinemaMuted
            Row(
                modifier = Modifier
                    .weight(if (selected) 1.7f else 1f)
                    .heightIn(min = 48.dp)
                    .glassSurface(CinemaShapes.pill, GlassLevel.Normal, selected)
                    .pressable(
                        role = Role.Tab,
                        pressedScale = 0.95f,
                        onClick = { if (!selected) onSelect(item.route) }
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(item.icon, item.label, tint = tint, modifier = Modifier.size(22.dp))
                if (selected) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        item.label,
                        color = tint,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
