package com.rotatsulabs.specty.ui.design.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.rotatsulabs.specty.kit.FluidPiece
import com.rotatsulabs.specty.kit.fluid
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.rotatsulabs.specty.ui.design.Spacing
import com.rotatsulabs.specty.ui.design.animateTone
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh

/** When the bar's destinations show their names. */
enum class NavLabels { Always, ActiveOnly, Never }

/** One destination of the bottom bar. [icon] is shown when it is not selected and [selectedIcon] when it is. */
class NavItem(val label: String, val icon: ImageVector, val selectedIcon: ImageVector = icon)

// Long S-curves with no initial speed spike, so the highlight leaves from rest the way fluid does.
private val FluidEasing = CubicBezierEasing(0.32f, 0f, 0.14f, 1f)
private val SettleEasing = CubicBezierEasing(0.26f, 0f, 0.12f, 1f)
private val LabelEasing = CubicBezierEasing(0.16f, 0f, 0.12f, 1f)

/** How far past the halfway point the finger must go before another destination takes over, which stops flicker. */
private const val HoverHysteresis = 0.58f
private const val HoldPickupMs = 145L
private const val DragFollowRate = 16f
private const val WallFollowRate = 14f
private val MaxWallPull = 85.dp
private val PillHeight = 64.dp
private val SearchCorner = 22.dp
private val StackedSlot = 84.dp

// Motion after MaterialGlass (https://github.com/Rahkeen/MaterialGlass), MIT License.
// Slower than MaterialGlass's own 700, so that the move can be seen.
private val LeadSpring = spring<Float>(dampingRatio = 0.75f, stiffness = 160f)
private val GrowSpring = spring<Float>(dampingRatio = 0.8f, stiffness = 200f)
private val ShoveSpring = spring<Float>(dampingRatio = 0.45f, stiffness = 60f)
private val TravelMerge = 60.dp
private val PressReach = 28.dp
private val PressedCorner = 16.dp
private const val PressReleaseAt = 0.75f
private const val SearchGrowth = 0.12f
/** The main pill is several buttons wide, so it swells less for its size. */
private const val MainGrowth = 0.04f

private fun smoothstep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * The bottom bar: floating pills with icons. Only the selected destination shows its label. The first items sit
 * together in the main pill and the last [separated] items get a pill of their own; [selected] counts across both.
 *
 * Hold the highlight, or slide from anywhere in the main pill, and it follows the finger across the bar. It eases
 * between destinations instead of jumping, stretches the bar at the ends, and settles into the one it is over when
 * released. The search button is tap only.
 */
@Composable
fun SpectyNavigationBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    separated: Int = 0,
    /** While true the last item opens up into a text field and the rest fold into one button that returns to [backTo]. */
    searching: Boolean = false,
    query: String = "",
    onQuery: (String) -> Unit = {},
    placeholder: String = "",
    focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
    backTo: Int = 0,
    labels: NavLabels = NavLabels.ActiveOnly,
    /** True when the bar sits inside another screen, where it takes no room for the keyboard or the system bars. */
    embedded: Boolean = false,
    /** While pages are moving, where they are between destinations, so the highlight travels with them; else null. */
    follow: () -> Float? = { null },
    /** The two pills and the highlight move as fluid. */
    fluid: Boolean = false,
) {
    val split = items.size - separated
    val reduced = com.rotatsulabs.specty.ui.theme.LocalReducedMotion.current
    val rects = remember { mutableStateMapOf<Int, Rect>() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(selected)

    // The highlight sits at a fractional position between destinations: 1.4 is 40% of the way from item 1 to item 2.
    val slot = remember { Animatable(selected.toFloat()) }
    val wall = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var hover by remember { mutableIntStateOf(selected) }
    var targetSlot by remember { mutableFloatStateOf(selected.toFloat()) }
    var targetWall by remember { mutableFloatStateOf(0f) }
    var settleTo by remember { mutableStateOf<Int?>(null) }
    val shown = if (dragging) hover else selected
    // Held, the highlight is picked up: it swells past the bar's rim and the icons under it grow with it.
    val magnify = remember { Animatable(0f) }
    // The name stays on the destination the highlight left until the highlight has arrived at the new one.
    var labelOwner by remember { mutableIntStateOf(selected) }
    LaunchedEffect(selected) {
        // Search keeps the name where it was, so the bar unfolds with it already in place.
        if (selected < split && !dragging && labelOwner != selected) {
            androidx.compose.runtime.snapshotFlow { abs(slot.value - selected) <= 0.1f && abs(wall.value) < 0.002f }.first { it }
            labelOwner = selected
        }
    }
    LaunchedEffect(dragging, reduced) {
        if (dragging && !reduced) {
            magnify.animateTo(1f, tween(420, easing = FluidEasing))
        } else if (reduced) {
            magnify.snapTo(0f)
        } else {
            // Let go and the pill drops back and pinches in below its resting size before it rebounds, like a droplet settling.
            if (magnify.value > 0.05f) magnify.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 420f))
        }
    }
    // 0 while the bar shows destinations, 1 once search has filled the row.
    // As fluid, the pills run past where they are going and settle back.
    val bouncy = fluid && !reduced
    val open by animateFloatAsState(
        if (searching) 1f else 0f,
        if (bouncy) spring(dampingRatio = 0.6f, stiffness = 220f) else spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "navSearch",
    )
    // Where the layout put the pills, for the fluid behind them: left of the first, then both widths.
    var placed by remember { mutableStateOf(Triple(0, 0, 0)) }
    var mainPressed by remember { mutableStateOf(false) }
    var searchPressed by remember { mutableStateOf(false) }
    val mainPress = rememberPressSquish(bouncy && mainPressed)
    val searchPress = rememberPressSquish(bouncy && searchPressed && !searching)
    val mainColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val searchColor = androidx.compose.ui.graphics.lerp(
        MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surfaceContainerHigh, open.coerceIn(0f, 1f),
    )

    val following by rememberUpdatedState(follow)
    LaunchedEffect(Unit) {
        var followed = false
        androidx.compose.runtime.snapshotFlow { following() }.collect { at ->
            if (dragging || settleTo != null) return@collect
            if (at != null) {
                slot.snapTo(at)
                followed = true
            } else if (followed) {
                // The pages stopped, perhaps back where they began: finish the last bit of the way.
                followed = false
                launch { slot.animateTo(currentSelected.toFloat(), tween(200, easing = SettleEasing)) }
            }
        }
    }
    // Also runs once a slide has settled: the selection may have changed back while the highlight was still moving.
    LaunchedEffect(selected, dragging, settleTo) {
        if (!dragging && settleTo == null && slot.targetValue != selected.toFloat()) {
            // Back from search the highlight is simply there; travelling in from the search button only delays it.
            if (slot.targetValue >= split && selected < split) {
                slot.snapTo(selected.toFloat())
            } else {
                slot.animateTo(selected.toFloat(), if (bouncy) LeadSpring else tween(400, easing = FluidEasing))
            }
        }
    }
    LaunchedEffect(dragging) {
        if (dragging) {
            var last = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                slot.snapTo(slot.value + (targetSlot - slot.value) * (1f - exp(-DragFollowRate * dt)))
                wall.snapTo(wall.value + (targetWall - wall.value) * (1f - exp(-WallFollowRate * dt)))
            }
        } else {
            launch { wall.animateTo(0f, tween(200, easing = SettleEasing)) }
            settleTo?.let { target ->
                slot.animateTo(target.toFloat(), if (bouncy) LeadSpring else spring(dampingRatio = 0.8f, stiffness = 520f))
                settleTo = null
            }
        }
    }

    val indicatorColor = MaterialTheme.colorScheme.primary
    val coveredColor = MaterialTheme.colorScheme.onPrimary
    val onIndicator = MaterialTheme.colorScheme.onPrimary
    val geo = remember { FloatArray(4) }
    // Draws the highlight in a pill's own coordinates. Every pill draws it and clips to itself, so it slips from one to the next.
    val drawIndicator: DrawScope.(Offset) -> Unit = { pillRoot ->
        val n = items.size
        val s = slot.value.coerceIn(0f, (n - 1).toFloat())
        val i0 = floor(s).toInt().coerceIn(0, n - 1)
        val i1 = (i0 + 1).coerceAtMost(n - 1)
        val r0 = rects[i0]
        val r1 = rects[i1]
        if (r0 != null && r1 != null && open < 0.5f) {
            val f = s - i0
            val eased = smoothstep(f)
            val mid = sin(f * PI.toFloat())
            val raw = magnify.value
            val mag = raw.coerceIn(0f, 1f)
            // The spring may overshoot below rest: the pill briefly tightens, then eases out to its size.
            val dip = raw.coerceIn(-0.5f, 0f)
            // The pill takes the size of the destination it is over and blends between two while crossing, like a droplet.
            val h = lerp(r0.height, r1.height, eased) - mid * 2.dp.toPx() + mag * 6.dp.toPx() + dip * 18.dp.toPx()
            val w = lerp(r0.width, r1.width, eased) + mid * 8.dp.toPx() + mag * 6.dp.toPx() + dip * 26.dp.toPx()
            val cx = lerp(r0.center.x, r1.center.x, f) - pillRoot.x + wall.value * 4.dp.toPx()
            val cy = lerp(r0.center.y, r1.center.y, eased) - pillRoot.y
            // Whichever pill the centre is over draws it, held flush inside that pill.
            val outside = if (cx < 0f) -cx else if (cx > size.width) cx - size.width else 0f
            if (outside <= Spacing.Sm.toPx() / 2f + 1f) {
                val inset = lerp(3.dp.toPx(), (-0.5f).dp.toPx(), mag)
                val left = (cx - w / 2f).coerceIn(inset, (size.width - w - inset).coerceAtLeast(inset))
                val fade = (1f - 2f * open).coerceIn(0f, 1f)
                val radius = CornerRadius(minOf(w, h) / 2f)
                if (mag > 0.005f) {
                    val pad = 2.dp.toPx() * mag
                    drawRoundRect(Color.Black.copy(alpha = 0.09f * mag * fade), Offset(left - pad, cy - h / 2f - pad), Size(w + pad * 2f, h + pad * 2f), CornerRadius(minOf(w, h) / 2f + pad))
                }
                val colour = indicatorColor.copy(alpha = indicatorColor.alpha * fade)
                drawRoundRect(colour, Offset(left, cy - h / 2f), Size(w, h), radius)
                if (mag > 0.005f) {
                    drawRoundRect(onIndicator.copy(alpha = 0.14f * mag * fade), Offset(left, cy - h / 2f), Size(w, h), radius, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                }
            }
        }
    }

    // The keyboard lifts only this bar, in step with its own animation; the screen behind stays where it is.
    val ime = WindowInsets.ime
    val navInset = WindowInsets.navigationBars
    Row(
        modifier
            .then(if (embedded) Modifier else Modifier.offset { IntOffset(0, -(ime.getBottom(this) - navInset.getBottom(this)).coerceAtLeast(0)) })
            .fillMaxWidth()
            .then(if (embedded) Modifier else Modifier.navigationBarsPadding().padding(horizontal = Spacing.Gutter, vertical = Spacing.Sm))
            .onGloballyPositioned { origin = it.positionInRoot() }
            .pointerInput(split, searching, reduced) {
                if (searching) return@pointerInput
                // Only the destinations in the main pill can be dragged between; search opens by a tap.
                val n = split
                val slop = viewConfiguration.touchSlop
                val nearPill = 36.dp.toPx()
                val maxWall = MaxWallPull.toPx()
                val out = FloatArray(2)

                fun centers(): FloatArray? {
                    val c = FloatArray(n)
                    for (i in 0 until n) c[i] = (rects[i] ?: return null).center.x
                    return c
                }
                fun nearest(x: Float): Int = rects.entries.minByOrNull { abs(it.value.center.x - x) }?.key ?: currentSelected
                // Maps where the highlight wants to be onto a fractional slot, plus how hard it is pushing past either end.
                fun project(desired: Float): Boolean {
                    val c = centers() ?: return false
                    val dir = if (c[n - 1] >= c[0]) 1f else -1f
                    val d = desired * dir
                    val lo = c[0] * dir
                    val hi = c[n - 1] * dir
                    val raw = if (d < lo) d - lo else if (d > hi) d - hi else 0f
                    out[1] = if (raw == 0f) 0f else sign(raw) * tanh(abs(raw) / maxWall) * dir
                    val x = d.coerceIn(minOf(lo, hi), maxOf(lo, hi))
                    var s = (n - 1).toFloat()
                    for (i in 0 until n - 1) {
                        val a = c[i] * dir
                        val b = c[i + 1] * dir
                        if (x <= b) { s = i + ((x - a) / (b - a).coerceAtLeast(1f)).coerceIn(0f, 1f); break }
                    }
                    out[0] = s
                    return true
                }

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (n < 2) return@awaitEachGesture
                    val downX = down.position.x + origin.x
                    val downIndex = nearest(downX)
                    if (downIndex >= n) return@awaitEachGesture
                    val startSelected = currentSelected
                    val pillCenter = centers()?.let { c ->
                        val s = slot.value.coerceIn(0f, (n - 1).toFloat())
                        val i = floor(s).toInt().coerceIn(0, n - 1)
                        lerp(c[i], c[(i + 1).coerceAtMost(n - 1)], s - i)
                    } ?: downX
                    // Holding the active destination or the highlight itself picks it up without sliding first.
                    val canHold = downIndex == startSelected || abs(downX - pillCenter) <= nearPill
                    val deadline = SystemClock.uptimeMillis() + HoldPickupMs
                    var lastX = downX
                    var slopOffset = 0f
                    var started = false
                    while (!started) {
                        val remaining = if (canHold) deadline - SystemClock.uptimeMillis() else Long.MAX_VALUE
                        if (canHold && remaining <= 0L) { started = true; break }
                        val event = (
                            if (canHold) {
                                withTimeoutOrNull(remaining.coerceAtLeast(1L)) { awaitPointerEvent(PointerEventPass.Initial) }
                            } else {
                                awaitPointerEvent(PointerEventPass.Initial)
                            }
                            ) ?: continue
                        val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                        if (!change.pressed) return@awaitEachGesture
                        lastX = change.position.x + origin.x
                        val dx = lastX - downX
                        val dy = change.position.y - down.position.y
                        if (abs(dy) > slop && abs(dy) > abs(dx)) return@awaitEachGesture
                        if (abs(dx) > slop) {
                            slopOffset = sign(dx) * slop
                            change.consume()
                            started = true
                        }
                    }

                    val dragOrigin = if (slopOffset == 0f) lastX else downX
                    val anchor = if (abs(downX - pillCenter) <= nearPill) pillCenter else rects[downIndex]?.center?.x ?: downX
                    if (project(anchor + (lastX - dragOrigin) - slopOffset)) {
                        targetSlot = out[0]; targetWall = if (reduced) 0f else out[1]
                    } else {
                        targetSlot = downIndex.toFloat(); targetWall = 0f
                    }
                    hover = downIndex
                    settleTo = null
                    dragging = true
                    if (downIndex != startSelected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    var released = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            lastX = change.position.x + origin.x
                            if (project(anchor + (lastX - dragOrigin) - slopOffset)) {
                                targetSlot = out[0]; targetWall = if (reduced) 0f else out[1]
                                val s = out[0].coerceIn(0f, (n - 1).toFloat())
                                val next = if (abs(s - hover) <= HoverHysteresis) hover else s.roundToInt().coerceIn(0, n - 1)
                                if (next != hover) {
                                    hover = next
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            if (!change.pressed) { released = true; break }
                        }
                    } finally {
                        val target = if (released) hover.coerceIn(0, n - 1) else currentSelected
                        targetWall = 0f
                        settleTo = target
                        dragging = false
                        if (target != currentSelected) current(target)
                    }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // One layout for both states: the search pill is a circle at rest and stretches across the row as it opens,
        // while the main pill shrinks into a single button. Nothing is swapped; the same two pills move.
        MorphRow(
            open,
            Modifier.fillMaxWidth().fluid(fluid) {
                // The pills reach for each other while they travel, the bar is pulled or one of them is pressed.
                val p = open.coerceIn(0f, 1f)
                val pressed = maxOf(mainPress.grow.value, searchPress.grow.value).coerceIn(0f, 1f)
                val reach = (4f * p * (1f - p) * TravelMerge.toPx() + abs(wall.value) * 24.dp.toPx() + pressed * PressReach.toPx())
                    .coerceAtMost(TravelMerge.toPx())
                val (x, mainWidth, searchWidth) = placed
                val h = size.height
                val pull = wall.value
                val resting = open < 0.01f
                // The same stretch and nudge the pills' own layers apply.
                val stretched = if (resting) abs(pull) * 22.dp.toPx() else 0f
                val squash = if (resting) 1f - abs(pull) * 0.045f else 1f
                val mainShift = if (resting) pull * 6.dp.toPx() else 0f
                val mainLeft = x + mainShift - if (pull < 0f) stretched else 0f
                val main = Rect(Offset(mainLeft, h * (1f - squash) / 2f), Size(mainWidth + stretched, h * squash))
                val searchShift = if (open > 0.01f) 0f else if (pull > 0f) pull * 28.dp.toPx() else pull * 2.1.dp.toPx()
                val searchLeft = x + mainWidth + Spacing.Sm.toPx() + searchShift
                val search = Rect(Offset(searchLeft, 0f), Size(searchWidth.toFloat(), h))
                val restCorner = androidx.compose.ui.unit.lerp(SearchCorner, PillHeight / 2, open.coerceIn(0f, 1f)).toPx()
                val mainScale = scaleOf(mainPress, MainGrowth)
                val searchScale = scaleOf(searchPress, SearchGrowth)
                // Each pill gives up the room the other one grows into.
                val mainGive = searchPress.shove.value * search.width * SearchGrowth / 2f
                val searchGive = mainPress.shove.value * main.width * MainGrowth / 2f
                val grownMain = main.scaled(mainScale).let { Rect(it.left, it.top, it.right - mainGive, it.bottom) }
                val grownSearch = search.scaled(searchScale).let { Rect(it.left + searchGive, it.top, it.right, it.bottom) }
                listOf(
                    FluidPiece(grownMain, grownMain.height / 2f, mainColor, reach),
                    FluidPiece(grownSearch, pressedCorner(restCorner, searchPress) * searchScale, searchColor, reach),
                )
            },
            overshoot = if (bouncy) 0.05f else 0f,
            onPlaced = { x, mainWidth, searchWidth -> placed = Triple(x, mainWidth, searchWidth) },
        ) {
            NavPill(
                modifier = Modifier.pressWatch { mainPressed = it }.graphicsLayer {
                    // Pulled past an end, the whole bar, icons and all, stretches that way from the opposite edge.
                    val pull = wall.value
                    val scale = scaleOf(mainPress, MainGrowth)
                    // Narrowed by the search button's press, from the side that faces it.
                    val give = if (size.width > 0f) searchPress.shove.value * size.height * SearchGrowth / 2f else 0f
                    scaleX = scale - if (size.width > 0f) give / size.width else 0f
                    scaleY = scale
                    translationX = -give / 2f
                    if (size.width > 0f && pull != 0f && open < 0.01f) {
                        val mag = abs(pull)
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (pull < 0f) 1f else 0f, 0.5f)
                        scaleX = (1f + mag * 22.dp.toPx() / size.width) * scale
                        scaleY = (1f - mag * 0.045f) * scale
                        translationX = pull * 6.dp.toPx()
                    }
                },
                color = if (fluid) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHighest,
                elevation = if (fluid) 0.dp else 6.dp,
                indicator = drawIndicator, stretch = { wall.value },
            ) {
                Box(Modifier.fillMaxHeight().clip(CircleShape), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.graphicsLayer { alpha = (1f - 2f * open).coerceIn(0f, 1f) },
                        horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (i in 0 until split) {
                            NavDestination(
                                items[i], i == selected, i == shown, { current(i) },
                                showLabel = when (labels) { NavLabels.Always -> true; NavLabels.Never -> false; NavLabels.ActiveOnly -> i == labelOwner },
                                coverage = { smoothstep(1f - (abs(slot.value - i) / 0.65f).coerceIn(0f, 1f)) },
                                magnify = { magnify.value },
                                // With every name showing, the slots are equal and nothing moves but the highlight.
                                modifier = (if (labels == NavLabels.Always) Modifier.weight(1f, fill = false).width(StackedSlot) else Modifier)
                                    .onGloballyPositioned { if (abs(wall.value) < 0.002f) rects[i] = it.boundsInRoot() },
                                stacked = labels == NavLabels.Always,
                                coveredColor = coveredColor,
                            )
                        }
                    }
                    if (open > 0.02f) {
                        Box(Modifier.graphicsLayer { alpha = (2f * open - 1f).coerceIn(0f, 1f) }) {
                            NavDestination(items[backTo], selected = false, active = false, onClick = { current(backTo) }, showLabel = false, coverage = { 0f }, magnify = { 0f })
                        }
                    }
                }
            }
            NavPill(
                modifier = Modifier.pressWatch { searchPressed = it }.graphicsLayer {
                    val scale = scaleOf(searchPress, SearchGrowth)
                    val give = mainPress.shove.value * (placed.second * MainGrowth) / 2f
                    scaleX = scale - if (size.width > 0f) give / size.width else 0f
                    scaleY = scale
                    // The search button is carried along as the bar stretches toward it.
                    val pull = wall.value
                    translationX = give / 2f +
                        if (open > 0.01f) 0f else if (pull > 0f) pull * (22.dp.toPx() + 6.dp.toPx()) else pull * 6.dp.toPx() * 0.35f
                },
                // At rest search is a squircle button in the accent; opening, it relaxes into the pill the field lives in.
                color = if (fluid) {
                    Color.Transparent
                } else {
                    androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surfaceContainerHigh, open.coerceIn(0f, 1f))
                },
                elevation = if (fluid) 0.dp else 6.dp,
                shape = RoundedCornerShape(androidx.compose.ui.unit.lerp(SearchCorner, PillHeight / 2, open.coerceIn(0f, 1f))),
                indicator = drawIndicator, stretch = { wall.value },
            ) {
                Box(Modifier.fillMaxSize().clip(CircleShape), contentAlignment = Alignment.CenterStart) {
                    Box(Modifier.graphicsLayer { alpha = (1f - 2f * open).coerceIn(0f, 1f) }.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        for (i in split until items.size) {
                            NavDestination(
                                items[i], i == selected, i == shown, { current(i) }, showLabel = false,
                                coverage = { smoothstep(1f - (abs(slot.value - i) / 0.65f).coerceIn(0f, 1f)) }, magnify = { magnify.value },
                                modifier = Modifier.onGloballyPositioned { if (abs(wall.value) < 0.002f) rects[i] = it.boundsInRoot() },
                                restColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                coveredColor = coveredColor,
                            )
                        }
                    }
                    if (open > 0.02f) {
                        SearchField(
                            query, onQuery,
                            Modifier.fillMaxWidth().graphicsLayer { alpha = (2f * open - 1f).coerceIn(0f, 1f) },
                            placeholder = placeholder, focusRequester = focusRequester,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The bar's two pills side by side, centred: the main pill takes the width its destinations need and the second is a
 * circle at progress 0. At 1 the second fills the row and the first has become a circle.
 */
@Composable
private fun MorphRow(
    progress: Float,
    modifier: Modifier = Modifier,
    /** How far past open the pills may run. */
    overshoot: Float = 0f,
    onPlaced: (x: Int, mainWidth: Int, searchWidth: Int) -> Unit = { _, _, _ -> },
    content: @Composable () -> Unit,
) {
    // The main pill is measured at the width its destinations need; that width is kept while the search field opens.
    val natural = remember { IntArray(1) }
    Layout(content, modifier) { measurables, constraints ->
        val h = PillHeight.roundToPx()
        val gap = Spacing.Sm.roundToPx()
        val w = constraints.maxWidth
        val p = progress.coerceIn(0f, 1f + overshoot)
        val a = if (p < 0.001f) {
            measurables[0].measure(Constraints(0, (w - h - gap).coerceAtLeast(0), h, h)).also { natural[0] = it.width }
        } else {
            measurables[0].measure(Constraints.fixed(lerp(natural[0].toFloat(), h.toFloat(), p).roundToInt().coerceAtLeast(0), h))
        }
        val mainW = a.width
        val searchW = lerp(h.toFloat(), (w - h - gap).toFloat(), p).roundToInt()
        val b = measurables[1].measure(Constraints.fixed(searchW.coerceAtLeast(0), h))
        val total = mainW + gap + searchW
        val x0 = (((w - total) / 2f) * (1f - p)).roundToInt()
        layout(w, h) {
            onPlaced(x0, mainW, searchW)
            a.place(x0, 0)
            b.place(x0 + mainW + gap, 0)
        }
    }
}

/** A press: [grow] is the pressed piece itself, [shove] what it pushes, which follows later and bounces. */
internal class PressSquish {
    val grow = Animatable(0f)
    val shove = Animatable(0f)
}

/**
 * Follows [pressed] the way MaterialGlass does: a quick tap still gets most of the way in before it springs back.
 */
@Composable
internal fun rememberPressSquish(pressed: Boolean): PressSquish {
    val squish = remember { PressSquish() }
    val down by rememberUpdatedState(pressed)
    LaunchedEffect(squish) {
        androidx.compose.runtime.snapshotFlow { down }.collectLatest { isDown ->
            if (isDown) {
                // In the effect's scope, so letting go does not cancel the way in.
                this@LaunchedEffect.launch { squish.grow.animateTo(1f, GrowSpring) }
                this@LaunchedEffect.launch { squish.shove.animateTo(1f, ShoveSpring) }
            } else if (squish.grow.targetValue == 1f) {
                androidx.compose.runtime.snapshotFlow { squish.grow.value }.first { it > PressReleaseAt }
                this@LaunchedEffect.launch { squish.shove.animateTo(0f, ShoveSpring) }
                squish.grow.animateTo(0f, GrowSpring)
            }
        }
    }
    return squish
}

private fun scaleOf(press: PressSquish, growth: Float): Float = 1f + press.grow.value.coerceAtLeast(0f) * growth

/** A pressed piece tightens from its [rest] corner into a small rounded square. */
private fun DrawScope.pressedCorner(rest: Float, press: PressSquish): Float =
    lerp(rest, minOf(PressedCorner.toPx(), rest), press.grow.value.coerceIn(0f, 1f))

/** Reports a finger resting on this element without taking the touch from it. */
internal fun Modifier.pressWatch(onPressed: (Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onPressed(true)
        try {
            while (awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }) Unit
        } finally {
            onPressed(false)
        }
    }
}

private fun Rect.scaled(by: Float): Rect {
    val grownX = width * (by - 1f) / 2f
    val grownY = height * (by - 1f) / 2f
    return Rect(left - grownX, top - grownY, right + grownX, bottom + grownY)
}

/** A floating pill with its own shadow, and the selection highlight drawn inside it. */
@Composable
private fun NavPill(
    color: Color,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    indicator: (DrawScope.(Offset) -> Unit)? = null,
    elevation: Dp = 6.dp,
    /** How far the pill is stretched, so its resting position is kept while it is. */
    stretch: () -> Float = { 0f },
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    var root by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier
            .shadow(elevation, shape, clip = false)
            .background(color, shape)
            .onGloballyPositioned { if (abs(stretch()) < 0.002f) root = it.positionInRoot() }
            .drawBehind { if (indicator != null) indicator(root) }
            .padding(Spacing.Xs),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** An icon that also shows its label while it is the selected destination, the label growing out beside it. */
@Composable
private fun NavDestination(
    item: NavItem,
    selected: Boolean,
    active: Boolean,
    onClick: () -> Unit,
    showLabel: Boolean,
    coverage: () -> Float,
    magnify: () -> Float,
    modifier: Modifier = Modifier,
    stacked: Boolean = false,
    /** The icon's colour while the highlight is elsewhere. */
    restColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    /** The icon's colour with the highlight under it. */
    coveredColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val label by animateFloatAsState(if (showLabel) 1f else 0f, tween(330, easing = LabelEasing), label = "navLabel")
    // The icon takes the highlight's colour as the highlight passes under it, and swells with it while it is held.
    val content = androidx.compose.ui.graphics.lerp(restColor, coveredColor, coverage())
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val icon = @Composable {
        Icon(if (active) item.selectedIcon else item.icon, contentDescription = null, tint = content, modifier = Modifier.requiredSize(24.dp))
    }
    Box(
        modifier
            .height(Spacing.MinTarget + Spacing.Sm)
            .clip(CircleShape)
            // The moving highlight is the feedback; a ripple would flash a second, lighter one over it.
            .selectable(selected = selected, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClick, role = Role.Tab)
            .graphicsLayer {
                val s = 1f + 0.13f * magnify() * coverage()
                scaleX = s
                scaleY = s
            }
            .padding(horizontal = if (stacked) 4.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (stacked) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                icon()
                Text(item.label, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Text(
                item.label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .alpha(label)
                    .clipToBounds()
                    .layout { measurable, _ ->
                        val p = measurable.measure(Constraints())
                        val w = ((p.width + gap) * label).roundToInt()
                        layout(w, p.height) { p.place((gap * label).roundToInt(), 0) }
                    },
            )
            }
        }
    }
}
