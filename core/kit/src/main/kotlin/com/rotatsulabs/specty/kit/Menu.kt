package com.rotatsulabs.specty.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.rotatsulabs.specty.morph.Specs

/**
 * A menu that opens from its anchor: it grows out of a pill into a card on a spatial spring, so it overshoots a little,
 * and it fades away on a quick effects spring. Put it in the same box as the control that opens it.
 */
@Composable
fun Menu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val progress = remember { Animatable(0f) }
    var showing by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            showing = true
            progress.animateTo(1f, Motion.spatial())
        } else {
            progress.animateTo(0f, Motion.effects(Speed.Fast))
            showing = false
        }
    }
    val density = LocalDensity.current
    val position = remember(density) { BelowAnchor(with(density) { MenuMargin.roundToPx() }) }
    val cardRadius = with(density) { 24.dp.toPx().toDouble() }
    val card = remember(cardRadius) { Specs.roundedRect(cardRadius) }
    if (showing) {
        val shape = MorphShape(Specs.Pill, card, progress.value)
        Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
            Column(
                modifier
                    .padding(MenuMargin)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        val scale = 0.55f + 0.45f * progress.value
                        scaleX = scale
                        scaleY = scale
                        alpha = progress.value.coerceIn(0f, 1f)
                    }
                    .shadow(8.dp, shape)
                    .clip(shape)
                    .background(Kit.colors.surfaceContainerHigh)
                    .widthIn(min = 212.dp, max = 280.dp)
                    .width(IntrinsicSize.Max)
                    .padding(6.dp)
                    .selectableGroup(),
                content = content,
            )
        }
    }
}

/** Room left around the card for its shadow. The popup is shifted by as much, so the card itself lines up with the anchor. */
private val MenuMargin = 8.dp

private class BelowAnchor(private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.left - margin).coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
        val below = anchorBounds.bottom - margin
        val above = anchorBounds.top + margin - popupContentSize.height
        val y = if (below + popupContentSize.height <= windowSize.height) below else maxOf(0, above)
        return IntOffset(x, y)
    }
}

/** One choice in a [Menu]. The chosen one is tinted and checked, and every item gives a little under a finger. */
@Composable
fun MenuItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    val colors = Kit.colors
    val source = remember { MutableInteractionSource() }
    val container by animateColorAsState(if (selected) colors.secondaryContainer else Color.Transparent, Motion.effects(), label = "menuItem")
    val content = if (selected) colors.onSecondaryContainer else colors.onSurface
    Row(
        modifier
            .fillMaxWidth()
            .pressBounce(source)
            .clip(RoundedCornerShape(16.dp))
            .background(container)
            .selectable(selected = selected, interactionSource = source, indication = null, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(18.dp)) { if (selected) CheckMark(content) }
        Text(text, Modifier.weight(1f), color = content, style = Kit.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) Text(trailing, color = colors.onSurfaceVariant, style = Kit.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun CheckMark(color: Color) {
    Canvas(Modifier.size(18.dp)) {
        val w = size.width
        val path = Path().apply {
            moveTo(w * 0.12f, w * 0.54f)
            lineTo(w * 0.40f, w * 0.80f)
            lineTo(w * 0.88f, w * 0.22f)
        }
        drawPath(path, color, style = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
