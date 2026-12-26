package com.rotatsulabs.specty.ui.design

import androidx.compose.animation.core.CubicBezierEasing

/**
 * The numbers behind the back gesture, kept free of Android so they can be tested. A screen's "pose" runs from 0
 * (fully shown) to 1 (gone). The look is AOSP's cross-activity back animation: a full swipe shows the preview, the
 * first half of the pose, and letting go to commit finishes the second half from wherever the finger left it.
 */
object BackMath {
    /** How far a full swipe moves a sliding screen along its way out. */
    const val GESTURE_RANGE = 0.5f

    /** How far a full swipe closes a container transform (kept in its gentle range, see [container]). */
    const val CONTAINER_RANGE = 0.35f

    /** Below this openness a container leaves its settled pose and shrinks toward the element it grew from. */
    const val REST = 0.6f
    private const val SETTLE_SCALE = 0.9f

    /** How much smaller both screens are at a full swipe. */
    private const val SHRINK = 0.1f
    private const val SHIFT = 0.05f
    private const val LIFT_GAIN = 0.15f

    /** The screen may follow the finger up or down by at most this share of its height, less [MARGIN_DP]. */
    const val LIFT_LIMIT = 0.05f

    /** The gap left between the shrunk screen and the edge it moves toward. */
    const val MARGIN_DP = 8f

    /** How far to the side the screen underneath waits, and how far the leaving one travels once committed. */
    const val OFFSET_DP = 96f

    /** Corner radius of a screen during the swipe. */
    const val CORNER_DP = 32f

    /** How dark the screen underneath is while the finger is down. */
    const val SCRIM_DARK = 0.8f
    const val SCRIM_LIGHT = 0.2f

    /** The curve the system puts on the finger's progress, so most of the preview happens early in the swipe. */
    private val gestureEasing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)
    private const val FADE_START = 0.5f
    private const val FADE_SPAN = 0.2f
    private const val CORNER_RAMP = 3f

    /** Pose of a sliding or rising screen for a swipe [progress] of 0 to 1. */
    fun pose(progress: Float): Float = gestureEasing.transform(progress.coerceIn(0f, 1f)) * GESTURE_RANGE

    /** How much of the swipe preview a pose shows, 0 to 1. */
    fun preview(pose: Float): Float = (pose / GESTURE_RANGE).coerceIn(0f, 1f)

    /** How far a committed back has got past the preview, 0 to 1. */
    fun finish(pose: Float): Float = ((pose - GESTURE_RANGE) / (1f - GESTURE_RANGE)).coerceIn(0f, 1f)

    /** Scale of the screen underneath: matched to the leaving one, returning to full size as the back completes. */
    fun behindScale(preview: Float, finish: Float): Float = 1f - SHRINK * preview * (1f - finish)

    /** Progress of a container transform (1 fully open) for a swipe [progress]. */
    fun containerOpen(progress: Float): Float = 1f - progress.coerceIn(0f, 1f) * CONTAINER_RANGE

    /** Where a container transform sits, in pixels, for [open] (1 fully open) and the element it grows from. */
    class ContainerBox(val scaleX: Float, val scaleY: Float, val x: Float, val y: Float)

    /**
     * Near fully open the container only settles back evenly (so text is never squashed during a swipe); below
     * [REST] it shrinks on toward the origin element's size and position.
     */
    fun container(open: Float, fromLeft: Float, fromTop: Float, fromW: Float, fromH: Float, w: Float, h: Float): ContainerBox {
        if (open >= REST) {
            val s = 1f - (1f - SETTLE_SCALE) * (1f - open) / (1f - REST)
            return ContainerBox(s, s, w * (1f - s) / 2f, h * (1f - s) / 2f)
        }
        val u = (open / REST).coerceAtMost(1f)
        fun mix(a: Float, b: Float) = a + (b - a) * u
        return ContainerBox(
            mix(fromW / w, SETTLE_SCALE), mix(fromH / h, SETTLE_SCALE),
            mix(fromLeft, w * (1f - SETTLE_SCALE) / 2f), mix(fromTop, h * (1f - SETTLE_SCALE) / 2f),
        )
    }

    private const val OPEN_SHRINK = 0.06f

    /** Scale of a screen opening or closing without a swipe: it grows the last little way into place. */
    fun openScale(pose: Float): Float = 1f - OPEN_SHRINK * pose.coerceIn(0f, 1f)

    /** Scale of the leaving screen: it shrinks with the preview and stays there while it goes. */
    fun scale(pose: Float): Float = 1f - SHRINK * preview(pose)

    /** Share of its width the screen has moved away from the edge the swipe began at, before [MARGIN_DP]. */
    fun shift(pose: Float): Float = SHIFT * preview(pose)

    /** Vertical follow of the finger: a damped share of how far it moved from where the swipe began, held to [limit]. */
    fun lift(dy: Float, limit: Float): Float = (dy * LIFT_GAIN).coerceIn(-limit, limit)

    /** Opaque through the whole swipe, then gone early in the exit. */
    fun alpha(pose: Float): Float = (1f - (pose - FADE_START) / FADE_SPAN).coerceIn(0f, 1f)

    /** Share of the full corner radius: square at rest, round after a short swipe. Rest stays unclipped. */
    fun cornerShare(pose: Float): Float = (pose * CORNER_RAMP).coerceIn(0f, 1f)

    /** How far the screen underneath settles back while one is open above it. */
    fun underlayScale(depth: Float): Float = 1f - 0.05f * depth.coerceIn(0f, 1f)
}
