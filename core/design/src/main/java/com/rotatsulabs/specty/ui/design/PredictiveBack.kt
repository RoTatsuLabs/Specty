package com.rotatsulabs.specty.ui.design

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.ui.theme.Motion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** State of one back swipe, shared between the handler that receives it and the screen that follows it. */
@Stable
class BackGesture {
    /** 0 at rest to 1 for a full swipe. Only meaningful while [active]. */
    var progress by mutableFloatStateOf(0f)
        private set

    var active by mutableStateOf(false)
        private set

    /** True when the swipe began at the right edge, so a sliding screen leaves to the left. */
    var fromRight by mutableStateOf(false)
        private set

    /** True once the swipe was released as a back, false when it was cancelled. */
    var committed by mutableStateOf(false)
        private set

    /** Vertical distance the finger has moved since the swipe began, in pixels. */
    var dy by mutableFloatStateOf(0f)
        private set

    private var startY = 0f

    internal fun update(event: BackEventCompat) {
        if (!active) startY = event.touchY
        dy = event.touchY - startY
        committed = false
        active = true
        progress = event.progress
        fromRight = event.swipeEdge == BackEventCompat.EDGE_RIGHT
    }

    /** Forgets a finished swipe, so the next close by button is not mistaken for it. */
    fun forget() {
        if (!active) committed = false
    }

    internal fun finish(commit: Boolean) {
        committed = commit
        active = false
    }
}

/**
 * Back handling that reports the swipe to [gesture] as it happens, then calls [onBack] on release. Without a
 * gesture (button navigation, or before Android 14) there are no events and [onBack] simply runs.
 */
@Composable
fun PredictiveBack(gesture: BackGesture, enabled: Boolean = true, onBack: () -> Unit) {
    val current by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { gesture.update(it) }
            gesture.finish(commit = true)
            current()
        } catch (e: CancellationException) {
            gesture.finish(commit = false)
            throw e
        }
    }
}

/** A back swipe in progress on one screen, for the screens under it to answer. */
internal data class BackPreview(val preview: Float, val finish: Float, val direction: Float)

/** Which of the screens that cover the library are open, so the library can ease back while one is. */
@Stable
class OverlayDepth {
    private val levels = mutableStateMapOf<String, Float>()
    private val backs = mutableStateMapOf<String, BackPreview>()

    /** The screens from the bottom of the stack to the top, in the order they were composed. */
    private val order = mutableStateListOf<String>()

    /** 0 with nothing open, up to 1 with a screen fully open. */
    val level: Float get() = levels.values.maxOrNull() ?: 0f

    /** Like [level], counting only the screens stacked over [id]. */
    internal fun above(id: String): Float {
        var top = 0f
        for (i in order.indexOf(id) + 1 until order.size) top = maxOf(top, levels[order[i]] ?: 0f)
        return top
    }

    /** The swipe of the highest screen over [id] being swiped away, or of any screen when [id] is null. */
    internal fun backAbove(id: String?): BackPreview? {
        val from = if (id == null) 0 else order.indexOf(id) + 1
        for (i in order.lastIndex downTo from) backs[order[i]]?.let { return it }
        return null
    }

    internal fun reportBack(id: String, back: BackPreview?) {
        if (back == null) backs.remove(id) else backs[id] = back
    }

    internal fun add(id: String) {
        if (id !in order) order.add(id)
    }

    internal fun report(id: String, shown: Float) {
        levels[id] = shown
    }

    internal fun clear(id: String) {
        levels.remove(id)
        backs.remove(id)
        order.remove(id)
    }
}

/**
 * The screen underneath settles back a little as another opens over it, and returns as it leaves. While the one above
 * is swiped away it takes the system's place for the screen being returned to.
 */
fun Modifier.underlay(depth: OverlayDepth): Modifier = graphicsLayer {
    val back = depth.backAbove(null)
    if (back != null) {
        behind(back)
    } else {
        val s = BackMath.underlayScale(depth.level)
        scaleX = s
        scaleY = s
    }
}

/** The screen being returned to: the size of the one leaving, set to the side it comes from, sliding home on commit. */
private fun GraphicsLayerScope.behind(back: BackPreview) {
    val s = BackMath.behindScale(back.preview, back.finish)
    scaleX = s
    scaleY = s
    translationX = -back.direction * BackMath.OFFSET_DP.dp.toPx() * (1f - back.finish)
    val corner = back.preview * (1f - back.finish)
    if (corner > 0f) {
        shape = RoundedCornerShape((BackMath.CORNER_DP.dp * corner).toPx())
        clip = true
    }
}

/**
 * Where an [OverlayScreen] stood on its last frame: how far it was scaled and moved. Something that has to leave with
 * the screen, like a cover flying home, reads it to start exactly where the screen's own cover was drawn.
 */
class OverlayPose {
    var scale = 1f
    var tx = 0f
    var ty = 0f
    var width = 0f
    var height = 0f

    fun map(r: androidx.compose.ui.geometry.Rect): androidx.compose.ui.geometry.Rect {
        val cx = width / 2f
        val cy = height / 2f
        val l = cx + (r.left - cx) * scale + tx
        val t = cy + (r.top - cy) * scale + ty
        return androidx.compose.ui.geometry.Rect(l, t, l + r.width * scale, t + r.height * scale)
    }
}

/**
 * A full screen that opens over the one below it and follows the back swipe. One [Animatable] pose drives
 * everything: opening and closing are springs, and the swipe writes to the same value, so releasing continues from
 * the exact place the finger left instead of jumping to a canned exit.
 */
@Composable
fun OverlayScreen(
    visible: Boolean,
    gesture: BackGesture,
    depth: OverlayDepth,
    id: String,
    modifier: Modifier = Modifier,
    exit: AnimationSpec<Float> = Motion.spatial(),
    backdrop: Color = Color.Transparent,
    readout: OverlayPose? = null,
    content: @Composable () -> Unit,
) {
    val pose = remember { Animatable(if (visible) 0f else 1f) }
    val lift = remember { Animatable(0f) }
    var composed by remember { mutableStateOf(visible) }
    var direction by remember { mutableFloatStateOf(1f) }
    // Every screen opens and closes the same way, growing into place as it fades, until the finger takes hold of it
    // and gives it the system's back preview.
    var swiped by remember { mutableStateOf(false) }
    val isVisible by rememberUpdatedState(visible)

    LaunchedEffect(visible) {
        if (visible) {
            direction = 1f
            swiped = false
            composed = true
            lift.snapTo(0f)
            pose.animateTo(0f, Motion.spatial())
        } else {
            pose.animateTo(1f, exit)
            composed = false
        }
    }

    LaunchedEffect(gesture) {
        val scope = this
        var following = false
        snapshotFlow { Triple(gesture.active, gesture.progress, gesture.fromRight) }.collect { (active, progress, fromRight) ->
            if (active) {
                following = true
                swiped = true
                if (isVisible) {
                    direction = if (fromRight) -1f else 1f
                    val at = BackMath.pose(progress)
                    pose.snapTo(at)
                    lift.snapTo(gesture.dy)
                }
            } else if (following) {
                following = false
                // A cancelled swipe springs back. A committed one is closed by `visible` turning false.
                if (!gesture.committed && isVisible) {
                    scope.launch {
                        pose.animateTo(0f, Motion.spatial())
                        // At rest again, so a later close by button is not drawn as a swipe.
                        swiped = false
                    }
                    scope.launch { lift.animateTo(0f, Motion.spatial()) }
                } else if (gesture.committed) {
                    // A committed swipe that leaves the screen open (a page back to the page under it) must not stay
                    // shrunk. When the screen does close, `visible` is already false by then.
                    scope.launch {
                        androidx.compose.runtime.withFrameNanos { }
                        androidx.compose.runtime.withFrameNanos { }
                        if (isVisible) {
                            launch {
                                pose.animateTo(0f, Motion.spatial())
                                swiped = false
                            }
                            launch { lift.animateTo(0f, Motion.spatial()) }
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(id) {
        depth.add(id)
        onDispose { depth.clear(id) }
    }
    LaunchedEffect(depth, id) {
        snapshotFlow { 1f - pose.value.coerceIn(0f, 1f) }.collect { depth.report(id, it) }
    }

    LaunchedEffect(depth, id) {
        snapshotFlow {
            val p = pose.value
            if (swiped && p > 0f && p < 1f) BackPreview(BackMath.preview(p), BackMath.finish(p), direction) else null
        }.collect { depth.reportBack(id, it) }
    }

    if (!composed) return
    val scrim = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) BackMath.SCRIM_DARK else BackMath.SCRIM_LIGHT
    Box(
        Modifier.fillMaxSize().drawBehind {
            val p = pose.value
            if (swiped && p > 0f) drawRect(Color.Black, alpha = scrim * (1f - BackMath.finish(p)))
        },
    )
    // A swiped screen shrinks, rounds its corners and moves away from the edge, with the screen below showing around
    // it. Any screen with another over it eases back, as the library does.
    Box(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = pose.value
                val under = depth.backAbove(id)
                if (under != null) {
                    behind(under)
                    return@graphicsLayer
                }
                val back = BackMath.underlayScale(depth.above(id))
                if (!swiped) {
                    val s = BackMath.openScale(p) * back
                    scaleX = s
                    scaleY = s
                    alpha = (1f - p).coerceIn(0f, 1f)
                    readout?.let { it.scale = s; it.tx = 0f; it.ty = 0f; it.width = size.width; it.height = size.height }
                    return@graphicsLayer
                }
                val s = BackMath.scale(p) * back
                scaleX = s
                scaleY = s
                val margin = BackMath.MARGIN_DP.dp.toPx()
                translationX = direction * (
                    size.width * BackMath.shift(p) - margin * BackMath.preview(p) +
                        BackMath.OFFSET_DP.dp.toPx() * BackMath.finish(p)
                    )
                translationY = BackMath.lift(lift.value, (size.height * BackMath.LIFT_LIMIT - margin).coerceAtLeast(0f))
                readout?.let { it.scale = s; it.tx = translationX; it.ty = translationY; it.width = size.width; it.height = size.height }
                transformOrigin = TransformOrigin.Center
                alpha = BackMath.alpha(p)
                val corner = BackMath.cornerShare(p)
                if (corner > 0f) {
                    shape = RoundedCornerShape((BackMath.CORNER_DP.dp * corner).toPx())
                    clip = true
                }
            }
            .then(if (backdrop != Color.Transparent) Modifier.background(backdrop) else Modifier),
    ) { content() }
}
