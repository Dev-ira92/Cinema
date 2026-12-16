package com.cinema.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.cinema.ui.theme.CinemaBackgroundAlt
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaShapes

class BottomBarItem(val route: String, val label: String, val icon: ImageVector)

/** Bottom navigation: Home, Downloads, History. The selected item gets the glass highlight. */
@Composable
fun CinemaBottomBar(items: List<BottomBarItem>, currentRoute: String?, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CinemaBackgroundAlt)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { it ->
            val selected = currentRoute == it.route
            Column(
                modifier = Modifier
                    .weight(1f)
                    .glassSurface(CinemaShapes.medium, if (selected) GlassLevel.Normal else GlassLevel.Subtle, selected)
                    .pressable(role = Role.Tab, pressedScale = 0.96f, onClick = { if (!selected) onSelect(it.route) })
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(it.icon, null, tint = if (selected) CinemaPrimaryLight else CinemaMuted, modifier = Modifier.size(22.dp))
                Text(
                    it.label,
                    color = if (selected) CinemaPrimaryLight else CinemaMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
