package com.cinema.ui.components

import com.cinema.ui.theme.CinemaBorder
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.cinema.ui.components.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText

/** Titled group of settings rows inside one glass panel. */
@Composable
fun GlassSettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassSectionHeader(title, Modifier.padding(horizontal = 4.dp))
        GlassPanel(contentPadding = PaddingValues(0.dp), content = content)
    }
}

@Composable
fun GlassSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = CinemaBorder
    )
}

/**
 * One setting: icon, clear title, short description, current value, and either a custom
 * control ([trailing], e.g. a switch) or a chevron when it opens a picker ([onClick]).
 */
@Composable
fun GlassSettingsRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val clickModifier = if (onClick != null) Modifier.pressable(pressedScale = 0.99f, onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier)
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .glassSurface(CinemaShapes.small, GlassLevel.Subtle),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = CinemaPrimaryLight, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = CinemaText, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) {
                Text(subtitle, color = CinemaHint, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (value != null) {
            Text(value, color = CinemaPrimaryLight, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null) {
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = CinemaMuted, modifier = Modifier.size(22.dp))
        }
    }
}

/** A choice inside a picker sheet. Selected = filled glass + check icon + bold text. */
@Composable
fun GlassOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CinemaShapes.medium
    Box(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .pressable(role = Role.RadioButton, pressedScale = 0.98f, haptic = true, onClick = onClick)
            .glassSurface(shape, GlassLevel.Subtle)
    ) {
        GlassSelectionOverlay(selected = selected, shape = shape)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = if (selected) CinemaText else CinemaMuted,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                )
            )
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "انتخاب‌شده", tint = CinemaText, modifier = Modifier.size(20.dp))
            }
        }
    }
}
