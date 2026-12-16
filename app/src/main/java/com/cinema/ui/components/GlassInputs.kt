package com.cinema.ui.components

import com.cinema.ui.theme.CinemaBorder
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.cinema.ui.components.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.cinema.ui.theme.CinemaHint
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText

/**
 * Glass search field: focus glow, loading spinner and one-tap clear.
 * Search behaviour itself (debounce, API calls) stays in the ViewModel.
 */
@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    onClear: () -> Unit = { onQueryChange("") }
) {
    var focused by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val borderColor by animateColorAsState(
        targetValue = if (focused) CinemaPrimaryLight else CinemaBorder,
        animationSpec = tween(180),
        label = "searchBorder"
    )
    val glowColor by animateColorAsState(
        targetValue = if (focused) CinemaPrimary.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = tween(180),
        label = "searchGlow"
    )
    val shape = CinemaShapes.large

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(glowColor, shape)
            .glassSurface(shape, if (focused) GlassLevel.Elevated else GlassLevel.Normal)
            .then(if (focused) Modifier.border(1.2.dp, borderColor, shape) else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = if (focused) CinemaPrimaryLight else CinemaMuted,
            modifier = Modifier.size(22.dp)
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = CinemaText,
                textDirection = TextDirection.Content
            ),
            cursorBrush = SolidColor(CinemaPrimaryLight),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { focused = it.isFocused },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = CinemaHint,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1
                        )
                    }
                    inner()
                }
            }
        )
        when {
            loading -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = CinemaPrimaryLight
            )
            query.isNotEmpty() -> Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .pressable(pressedScale = 0.88f, onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(CinemaBorder, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "پاک کردن جستجو",
                        tint = CinemaText,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

/**
 * Liquid-glass segmented control with a sliding glass indicator.
 * The selected segment is shown with a raised indicator AND bolder text (not colour only).
 */
@Composable
fun GlassSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp
) {
    if (options.isEmpty()) return
    val shape = CinemaShapes.large
    val inner = CinemaShapes.medium

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .glassSurface(shape, GlassLevel.Normal)
            .padding(4.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val indicatorX = animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = tween(durationMillis = 240),
            label = "segmentIndicator"
        )

        // Moving indicator (offset is layout-direction aware, so it also follows RTL ordering).
        Box(
            modifier = Modifier
                .offset { IntOffset(indicatorX.value.roundToPx(), 0) }
                .width(segmentWidth)
                .fillMaxHeight()
                .glassSurface(inner, GlassLevel.Elevated, selected = true)
        )

        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pressable(role = Role.Tab, pressedScale = 0.97f, haptic = true) { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) CinemaText else CinemaMuted,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** − value + control. Buttons disable at the limits so invalid values cannot be selected. */
@Composable
fun GlassStepper(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    canDecrement: Boolean,
    canIncrement: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, color = CinemaMuted, style = MaterialTheme.typography.labelMedium)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            GlassIconButton(
                icon = Icons.Rounded.Remove,
                contentDescription = "کاهش $label",
                onClick = onDecrement,
                enabled = canDecrement,
                visualSize = 36.dp,
                iconSize = 20.dp
            )
            Text(
                text = valueText,
                color = CinemaText,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 40.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            GlassIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "افزایش $label",
                onClick = onIncrement,
                enabled = canIncrement,
                visualSize = 36.dp,
                iconSize = 20.dp
            )
        }
    }
}

/** Glass toggle switch (52×32 visual, 48dp+ touch area). */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val thumbX = animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(durationMillis = 160),
        label = "switchThumb"
    )
    val trackShape = CinemaShapes.pill

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 32.dp)
                .glassSurface(trackShape, GlassLevel.Normal, selected = checked)
                .padding(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbX.value.roundToPx(), 0) }
                    .size(24.dp)
                    .background(if (checked) CinemaText else CinemaMuted, CircleShape)
            )
        }
    }
}
