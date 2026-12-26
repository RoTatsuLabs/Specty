package com.rotatsulabs.specty.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.morph.Specs

enum class ButtonStyle { Filled, Tonal, Outlined, Text }

/** Heights follow the M3 Expressive sizes; [pressedRadius] is how square the shape gets while it is pressed. */
enum class ButtonSize(val height: Dp, val padding: Dp, val icon: Dp, val pressedRadius: Dp) {
    XSmall(32.dp, 12.dp, 18.dp, 8.dp),
    Small(40.dp, 16.dp, 20.dp, 10.dp),
    Compact(48.dp, 20.dp, 24.dp, 14.dp),
    Medium(56.dp, 24.dp, 24.dp, 16.dp),
    Large(96.dp, 48.dp, 32.dp, 28.dp),
    XLarge(136.dp, 64.dp, 40.dp, 28.dp),
}

private class ButtonColors(val container: Color, val content: Color, val border: Color?)

private fun buttonColors(colors: KitColors, style: ButtonStyle, enabled: Boolean): ButtonColors {
    if (!enabled) {
        val disabled = colors.onSurface.copy(alpha = 0.38f)
        return when (style) {
            ButtonStyle.Filled, ButtonStyle.Tonal -> ButtonColors(colors.onSurface.copy(alpha = 0.12f), disabled, null)
            ButtonStyle.Outlined -> ButtonColors(Color.Transparent, disabled, colors.onSurface.copy(alpha = 0.12f))
            ButtonStyle.Text -> ButtonColors(Color.Transparent, disabled, null)
        }
    }
    return when (style) {
        ButtonStyle.Filled -> ButtonColors(colors.primary, colors.onPrimary, null)
        ButtonStyle.Tonal -> ButtonColors(colors.secondaryContainer, colors.onSecondaryContainer, null)
        ButtonStyle.Outlined -> ButtonColors(Color.Transparent, colors.primary, colors.outline)
        ButtonStyle.Text -> ButtonColors(Color.Transparent, colors.primary, null)
    }
}

@Composable
private fun labelStyle(size: ButtonSize): TextStyle = when (size) {
    ButtonSize.XSmall -> Kit.typography.labelMedium
    ButtonSize.Small, ButtonSize.Compact -> Kit.typography.labelLarge
    ButtonSize.Medium -> Kit.typography.titleMedium
    ButtonSize.Large, ButtonSize.XLarge -> Kit.typography.headlineSmall
}

/** A pill that squares up on a spring while it is pressed. */
@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Filled,
    size: ButtonSize = ButtonSize.Small,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable RowScope.() -> Unit,
) {
    val target = buttonColors(Kit.colors, style, enabled)
    val container by animateColorAsState(target.container, Motion.effects(), label = "container")
    val contentColor by animateColorAsState(target.content, Motion.effects(), label = "content")
    val press = rememberPress(interactionSource)
    val pressedPx = with(LocalDensity.current) { size.pressedRadius.toPx().toDouble() }
    val squared = remember(pressedPx) { Specs.roundedRect(pressedPx) }
    val shape = remember(press, squared) { MorphShape(Specs.Pill, squared, press) }
    val textStyle = labelStyle(size)
    Box(
        modifier
            .minTouchTarget()
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .height(size.height)
                .graphicsLayer {
                    val scale = PressMath.scale(press)
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(container)
                .then(if (target.border != null) Modifier.border(1.dp, target.border, shape) else Modifier)
                .padding(horizontal = size.padding),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor, LocalTextStyle provides textStyle) {
                if (icon != null) Icon(icon, null, size = size.icon)
                content()
            }
        }
    }
}

/**
 * A round icon button. With [selected] set it toggles: it is a circle when off and squares up, in the stronger colour,
 * when on, and the change runs on the same spring as the press.
 */
@Composable
fun IconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.Tonal,
    size: ButtonSize = ButtonSize.Small,
    enabled: Boolean = true,
    selected: Boolean? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val effective = when (selected) {
        true -> ButtonStyle.Filled
        false -> style
        null -> style
    }
    val target = buttonColors(Kit.colors, effective, enabled)
    val container by animateColorAsState(target.container, Motion.effects(), label = "container")
    val contentColor by animateColorAsState(target.content, Motion.effects(), label = "content")
    val press = rememberPress(interactionSource)
    val on by animateFloatAsState(if (selected == true) 1f else 0f, Motion.spatial(Speed.Fast), label = "selected")
    val squaredPx = with(LocalDensity.current) { size.pressedRadius.toPx().toDouble() }
    val squared = remember(squaredPx) { Specs.roundedRect(squaredPx) }
    val shape = remember(press, on, squared) { MorphShape(Specs.Circle, squared, 0.7f * on + 0.4f * press) }
    val click = if (selected == null) {
        Modifier.clickable(interactionSource = interactionSource, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier.toggleable(
            value = selected, interactionSource = interactionSource, indication = null, enabled = enabled,
            role = Role.Switch, onValueChange = { onClick() },
        )
    }
    Box(modifier.minTouchTarget().then(click), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size.height)
                .graphicsLayer {
                    val scale = PressMath.scale(press)
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(container)
                .then(if (target.border != null) Modifier.border(1.dp, target.border, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, tint = contentColor, size = size.icon)
        }
    }
}
