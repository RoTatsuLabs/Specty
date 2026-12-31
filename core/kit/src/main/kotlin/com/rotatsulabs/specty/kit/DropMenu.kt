// The way the drop pulls away is after MaterialGlass (https://github.com/Rahkeen/MaterialGlass), MIT License.
package com.rotatsulabs.specty.kit

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * A [Menu] as a drop: it swells out of the control, hangs from it by a neck and pinches off into the card. The control
 * stays where it is. The menu has its own window, which cannot see the screen behind it, so the drop is nearly solid.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun DropMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier,
    width: Dp,
    leaving: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fall = remember { Animatable(0f) }
    var showing by remember { mutableStateOf(false) }
    val renderer = remember { FluidRenderer() }
    val field = LocalFluidField.current
    DisposableEffect(field) {
        onDispose { field?.remove(renderer) }
    }
    LaunchedEffect(expanded) {
        if (expanded) {
            if (!showing) fall.snapTo(0f)
            showing = true
            fall.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 220f, visibilityThreshold = 0.001f))
        } else if (showing) {
            if (leaving) fall.snapTo(0f) else fall.animateTo(0f, tween(DropCloseMillis, easing = LinearEasing))
            showing = false
            field?.remove(renderer)
        }
    }
    if (!showing) return
    val density = LocalDensity.current
    val position = remember(density) { with(density) { UnderAnchor(DropMargin.roundToPx(), DropGap.roundToPx()) } }
    var card by remember { mutableStateOf(IntSize.Zero) }
    val surface = Kit.colors.surfaceContainerHigh
    val sizing = if (width == Dp.Unspecified) Modifier.widthIn(min = 196.dp, max = 280.dp).width(IntrinsicSize.Max) else Modifier.width(width)

    fun cardIn(size: Size, margin: Float): Rect {
        val left = if (position.fromRight) size.width - margin - card.width else margin
        val top = if (position.above) margin else size.height - margin - card.height
        return Rect(left, top, left + card.width, top + card.height)
    }

    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Layout(
            modifier = Modifier
                .pointerInput(onDismiss) { detectTapGestures { onDismiss() } }
                .drawBehind {
                    if (card == IntSize.Zero) return@drawBehind
                    val t = fall.value
                    val button = position.button.let { Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
                    val drop = dropAt(t, button, cardIn(size, DropMargin.toPx()), position.above, DropRadius.toPx())
                    val u = t.coerceIn(0f, 1f)
                    val reach = 4f * u * (1f - u) * DropNeck.toPx()
                    val shape = Rect(drop.left, drop.top, drop.right, drop.bottom)
                    val corner = drop.topLeftCornerRadius.x
                    val from = FluidPiece(button, minOf(button.width, button.height) / 2f, surface, reach)
                    val falling = FluidPiece(shape, corner, surface, reach)
                    val origin = Offset(position.window.x.toFloat(), position.window.y.toFloat())
                    field?.put(renderer, listOf(falling.copy(rect = shape.translate(origin))))
                    // The buttons beside this one: the drop flows around them instead of lying on top.
                    val beside = field?.others(renderer).orEmpty()
                        .map { it.copy(rect = it.rect.translate(-origin)) }
                        .filter { it.rect.center.y in button.top..button.bottom && !it.rect.contains(button.center) }
                    with(renderer) { draw(listOf(from, falling), beside, hollow = 1) }
                },
            content = {
                Column(
                    modifier
                        .pointerInput(Unit) { detectTapGestures { } }
                        .graphicsLayer {
                            val t = fall.value
                            alpha = ((t - DropFadeStart) / DropFadeShare).coerceIn(0f, 1f)
                            // Cut to the drop, in the card's own coordinates.
                            val margin = DropMargin.toPx()
                            val whole = cardIn(
                                Size(
                                    maxOf(card.width, position.button.width) + margin * 2f,
                                    card.height + position.button.height + DropGap.toPx() + margin * 2f,
                                ),
                                margin,
                            )
                            val button = position.button.let { Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) }
                            val drop = dropAt(t, button, whole, position.above, DropRadius.toPx())
                            shape = DropShape(
                                RoundRect(
                                    drop.left - whole.left, drop.top - whole.top, drop.right - whole.left, drop.bottom - whole.top,
                                    drop.topLeftCornerRadius,
                                ),
                            )
                            clip = true
                        }
                        .then(sizing)
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp)
                        .selectableGroup(),
                    content = content,
                )
            },
        ) { measurables, constraints ->
            val margin = DropMargin.roundToPx()
            val spare = position.button.height + DropGap.roundToPx() + margin * 2
            val placeable = measurables.first().measure(
                constraints.copy(minWidth = 0, minHeight = 0, maxHeight = (constraints.maxHeight - spare).coerceAtLeast(0)),
            )
            card = IntSize(placeable.width, placeable.height)
            val w = maxOf(placeable.width, position.button.width) + margin * 2
            val h = placeable.height + spare
            layout(w, h) {
                placeable.place(
                    if (position.fromRight) w - margin - placeable.width else margin,
                    if (position.above) margin else h - margin - placeable.height,
                )
            }
        }
    }
}

/**
 * Where the drop is at [t]: from the [button]'s own footprint to the [card]. It falls first and widens after, so it
 * hangs from the button on the way. [t] may pass 1 a little, which is the bounce.
 */
private fun dropAt(t: Float, button: Rect, card: Rect, above: Boolean, radius: Float): RoundRect {
    val travel = t.coerceAtLeast(0f)
    val grow = ((t - DropGrowStart) / (1f - DropGrowStart)).coerceAtLeast(0f)
    val left = lerp(button.left, card.left, grow)
    val right = lerp(button.right, card.right, grow)
    val height = lerp(button.height, card.height, grow)
    val top = if (above) lerp(button.bottom, card.bottom, travel) - height else lerp(button.top, card.top, travel)
    val corner = lerp(minOf(button.width, button.height) / 2f, radius, grow.coerceAtMost(1f))
    return RoundRect(left, top, right, top + height, CornerRadius(corner))
}

private class DropShape(private val rect: RoundRect) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Rounded(rect)
}

/** Places the window over the control and the space below it, or above it where there is no room below. */
private class UnderAnchor(private val margin: Int, private val gap: Int) : PopupPositionProvider {
    /** The control, in the window's own coordinates. */
    var button by mutableStateOf(IntRect.Zero)
    /** Where this menu's window sits. */
    var window by mutableStateOf(IntOffset.Zero)
    var fromRight by mutableStateOf(false)
    var above by mutableStateOf(false)

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        fromRight = anchorBounds.left + anchorBounds.right > windowSize.width
        above = anchorBounds.top - margin + popupContentSize.height > windowSize.height &&
            anchorBounds.top + anchorBounds.bottom > windowSize.height
        val x = (if (fromRight) anchorBounds.right + margin - popupContentSize.width else anchorBounds.left - margin)
            .coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
        val y = (if (above) anchorBounds.bottom + margin - popupContentSize.height else anchorBounds.top - margin)
            .coerceIn(0, maxOf(0, windowSize.height - popupContentSize.height))
        button = anchorBounds.translate(IntOffset(-x, -y))
        window = IntOffset(x, y)
        return window
    }
}

private val DropMargin = 16.dp
private val DropGap = 8.dp
private val DropNeck = 48.dp
private val DropRadius = 24.dp
private const val DropCloseMillis = 260
private const val DropGrowStart = 0.2f
private const val DropFadeStart = 0.55f
private const val DropFadeShare = 0.35f
