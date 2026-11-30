package com.rotatsulabs.specty.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.morph.Specs

/** A small fact such as a codec or a sample rate. It does nothing when touched. */
@Composable
fun InfoChip(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = Kit.colors.surfaceContainerHigh,
    content: Color = contentColorFor(container),
) {
    Row(
        modifier.height(28.dp).clip(RoundedCornerShape(14.dp)).background(container).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = content, style = Kit.typography.labelMedium, maxLines = 1)
    }
}

/** A chip that squares off when it is off and rounds into a pill when it is on. */
@Composable
fun FilterChip(
    label: String,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val colors = Kit.colors
    val container by animateColorAsState(if (selected) colors.secondaryContainer else colors.surfaceContainerHigh, Motion.effects(), label = "container")
    val content by animateColorAsState(if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant, Motion.effects(), label = "content")
    val on by animateFloatAsState(if (selected) 1f else 0f, Motion.spatial(Speed.Fast), label = "selected")
    val press = rememberPress(interactionSource)
    val radius = with(LocalDensity.current) { 10.dp.toPx().toDouble() }
    val rest = remember(radius) { Specs.roundedRect(radius) }
    val shape = remember(on, press, rest) { MorphShape(rest, Specs.Pill, on - 0.5f * press) }
    Row(
        modifier
            .minTouchTarget()
            .toggleable(
                value = selected, interactionSource = interactionSource, indication = null, enabled = enabled,
                role = Role.Checkbox, onValueChange = onSelectedChange,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .height(32.dp)
                .graphicsLayer {
                    val scale = PressMath.scale(press)
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(container)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides content) {
                Text(label, style = Kit.typography.labelLarge, maxLines = 1)
            }
        }
    }
}
