package com.rotatsulabs.specty.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A 36 dp pill that floats on a picture. With [checked] set it is a toggle, otherwise a button. */
@Composable
fun OverlayPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    checked: Boolean? = null,
    container: Color = Color.Black.copy(alpha = 0.55f),
    contentColor: Color = Color.White,
    padding: Dp = 12.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val background by animateColorAsState(container, Motion.effects(), label = "overlayContainer")
    val tint by animateColorAsState(contentColor, Motion.effects(), label = "overlayContent")
    val click = if (checked == null) {
        Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
    } else {
        Modifier.toggleable(value = checked, interactionSource = source, indication = null, role = Role.Checkbox, onValueChange = { onClick() })
    }
    Box(modifier.minTouchTarget().then(click), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .pressBounce(source)
                .height(36.dp)
                .widthIn(min = 36.dp)
                .clip(CircleShape)
                .background(background)
                .padding(horizontal = padding),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides tint, LocalTextStyle provides Kit.typography.labelLarge) {
                content()
            }
        }
    }
}
