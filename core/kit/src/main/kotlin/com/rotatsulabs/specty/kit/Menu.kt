package com.rotatsulabs.specty.kit

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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

/**
 * A menu that the control which opens it turns into: it starts in the control's own footprint and grows from that corner,
 * the width first and the height easing after, and folds back into the control when dismissed. These are timed curves,
 * not springs, so the edge never passes its final size. Put it in the same box as the control, and hide the control while
 * [onCover] says so, so only one of the two is ever seen. With [leaving], dismissing drops it at once: the menu lives in
 * its own window and would otherwise fold back on top of the screen being opened. Under [LocalFluid] it drips out
 * of the control instead, see [DropMenu].
 */
@Composable
fun Menu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = Dp.Unspecified,
    onCover: (Boolean) -> Unit = {},
    leaving: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (fluidSupported && LocalFluid.current) {
        DropMenu(expanded, onDismiss, modifier, width, leaving, content)
        return
    }
    val reveal = remember { Animatable(0f) }
    var showing by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            if (!showing) reveal.snapTo(0f)
            closing = false
            showing = true
            onCover(true)
            reveal.animateTo(1f, tween(OpenMillis, easing = LinearEasing))
        } else if (showing) {
            closing = true
            if (leaving) reveal.snapTo(0f) else reveal.animateTo(0f, tween(CloseMillis, easing = CloseEasing))
            showing = false
            onCover(false)
        }
    }
    if (!showing) return
    val density = LocalDensity.current
    val position = remember(density) { OverAnchor(with(density) { MenuMargin.roundToPx() }) }
    val sizing = if (width == Dp.Unspecified) Modifier.widthIn(min = 196.dp, max = 280.dp).width(IntrinsicSize.Max) else Modifier.width(width)
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Box(
            Modifier
                .padding(MenuMargin)
                .graphicsLayer {
                    val t = reveal.value
                    shape = RevealShape(
                        radius = MenuRadius.toPx(),
                        start = position.anchor,
                        width = if (closing) t else WidthEasing.transform((t / WidthShare).coerceAtMost(1f)),
                        height = if (closing) t else HeightEasing.transform(t),
                        fromRight = position.fromRight,
                        fromBottom = position.fromBottom,
                    )
                    clip = true
                    shadowElevation = 8.dp.toPx() * t
                }
                .background(Kit.colors.surfaceContainerHigh),
        ) {
            Column(
                modifier
                    .graphicsLayer {
                        val t = reveal.value
                        alpha = (if (closing) (t - 0.5f) * 2f else (t - FadeStart) / FadeShare).coerceIn(0f, 1f)
                    }
                    .then(sizing)
                    .verticalScroll(rememberScrollState())
                    .padding(6.dp)
                    .selectableGroup(),
                content = content,
            )
        }
    }
}

/** A round rect that starts as the control's footprint in one corner of the menu and opens to its full size. */
private class RevealShape(
    private val radius: Float,
    private val start: IntSize,
    private val width: Float,
    private val height: Float,
    private val fromRight: Boolean,
    private val fromBottom: Boolean,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val startWidth = minOf(start.width.toFloat(), size.width)
        val startHeight = minOf(start.height.toFloat(), size.height)
        val w = startWidth + (size.width - startWidth) * width
        val h = startHeight + (size.height - startHeight) * height
        // The control is fully round; the corner settles to the menu's own as it grows.
        val round = minOf(startWidth, startHeight) / 2f
        val left = if (fromRight) size.width - w else 0f
        val top = if (fromBottom) size.height - h else 0f
        return Outline.Rounded(RoundRect(left, top, left + w, top + h, CornerRadius(round + (radius - round) * height)))
    }
}

/** Room left around the card for its shadow. The popup is shifted by as much, so the card itself lines up with the anchor. */
private val MenuMargin = 8.dp
private val MenuRadius = 24.dp

private const val OpenMillis = 380
private const val CloseMillis = 220
private const val WidthShare = 0.55f
private const val FadeStart = 0.12f
private const val FadeShare = 0.35f
private val WidthEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)
private val HeightEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val CloseEasing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)

/** Lays the menu over its anchor, growing towards the middle of the window. */
private class OverAnchor(private val margin: Int) : PopupPositionProvider {
    var fromRight by mutableStateOf(false)
    var fromBottom by mutableStateOf(false)
    var anchor by mutableStateOf(IntSize.Zero)

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        anchor = anchorBounds.size
        fromRight = anchorBounds.left + anchorBounds.right > windowSize.width
        fromBottom = anchorBounds.top - margin + popupContentSize.height > windowSize.height
        val x = if (fromRight) anchorBounds.right + margin - popupContentSize.width else anchorBounds.left - margin
        val y = if (fromBottom) anchorBounds.bottom + margin - popupContentSize.height else anchorBounds.top - margin
        return IntOffset(
            x.coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width)),
            y.coerceIn(0, maxOf(0, windowSize.height - popupContentSize.height)),
        )
    }
}

/**
 * One row in a [Menu]. With [selected] it is a choice: the chosen one is tinted and checked. With null it is an action,
 * shown with its [icon]. Every item gives a little under a finger.
 */
@Composable
fun MenuItem(
    text: String,
    selected: Boolean?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    icon: ImageVector? = null,
) {
    val colors = Kit.colors
    val source = remember { MutableInteractionSource() }
    val container by animateColorAsState(if (selected == true) colors.secondaryContainer else Color.Transparent, Motion.effects(), label = "menuItem")
    val content = if (selected == true) colors.onSecondaryContainer else colors.onSurface
    val press = if (selected == null) {
        Modifier.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(selected = selected, interactionSource = source, indication = null, role = Role.RadioButton, onClick = onClick)
    }
    Row(
        modifier
            .fillMaxWidth()
            .pressBounce(source)
            .clip(RoundedCornerShape(18.dp))
            .background(container)
            .then(press)
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = colors.onSurfaceVariant, size = 22.dp)
        } else if (selected != null) {
            Box(Modifier.size(18.dp)) { if (selected) CheckMark(content) }
        }
        Text(text, Modifier.weight(1f), color = content, style = Kit.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (trailing != null) Text(trailing, color = colors.onSurfaceVariant, style = Kit.typography.labelMedium, maxLines = 1)
    }
}

/** A heading over a set of choices in a [Menu]. */
@Composable
fun MenuLabel(text: String) {
    Text(text, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), color = Kit.colors.primary, style = Kit.typography.labelMedium)
}

/** A thin line between two sets of items in a [Menu]. */
@Composable
fun MenuDivider() {
    Box(Modifier.padding(horizontal = 14.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Kit.colors.outlineVariant))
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
