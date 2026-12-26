package com.rotatsulabs.specty.morph

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Samples of [ShapeSpec.radius] at evenly spaced angles, and the smooth closed curve through them. */
object Contour {
    const val SAMPLES = 128

    /** Floats in the array [cubics] fills: the start point, then six per segment. */
    const val CUBIC_SIZE = 2 + 6 * SAMPLES

    /** A blend that overshoots (a spring) never folds the shape through its centre. */
    private const val MIN_RADIUS = 0.05

    fun sample(spec: ShapeSpec, width: Double, height: Double, out: DoubleArray = DoubleArray(SAMPLES)): DoubleArray {
        for (i in 0 until SAMPLES) out[i] = spec.radius(angle(i), width, height)
        return out
    }

    /** [t] 0 gives [from], 1 gives [to]; it may leave that range. */
    fun blend(from: DoubleArray, to: DoubleArray, t: Double, out: DoubleArray = DoubleArray(SAMPLES)): DoubleArray {
        for (i in 0 until SAMPLES) out[i] = max(MIN_RADIUS, from[i] + (to[i] - from[i]) * t)
        return out
    }

    /** A Catmull-Rom curve through the points, as cubic segments (x1, y1, x2, y2, x3, y3) after the start point. */
    fun cubics(radii: DoubleArray, width: Double, height: Double, out: FloatArray = FloatArray(CUBIC_SIZE)): FloatArray {
        fun x(i: Int): Double = width / 2 * (1 + radii[Math.floorMod(i, SAMPLES)] * cos(angle(Math.floorMod(i, SAMPLES))))
        fun y(i: Int): Double = height / 2 * (1 + radii[Math.floorMod(i, SAMPLES)] * sin(angle(Math.floorMod(i, SAMPLES))))
        out[0] = x(0).toFloat()
        out[1] = y(0).toFloat()
        for (i in 0 until SAMPLES) {
            val base = 2 + i * 6
            out[base] = (x(i) + (x(i + 1) - x(i - 1)) / 6).toFloat()
            out[base + 1] = (y(i) + (y(i + 1) - y(i - 1)) / 6).toFloat()
            out[base + 2] = (x(i + 1) - (x(i + 2) - x(i)) / 6).toFloat()
            out[base + 3] = (y(i + 1) - (y(i + 2) - y(i)) / 6).toFloat()
            out[base + 4] = x(i + 1).toFloat()
            out[base + 5] = y(i + 1).toFloat()
        }
        return out
    }

    fun angle(i: Int): Double = 2 * PI * i / SAMPLES
}

/** Blends one shape into another at the size it is drawn at. Not thread safe: it reuses its arrays. */
class Morph(private val from: ShapeSpec, private val to: ShapeSpec) {
    private val a = DoubleArray(Contour.SAMPLES)
    private val b = DoubleArray(Contour.SAMPLES)
    private val mixed = DoubleArray(Contour.SAMPLES)
    private val path = FloatArray(Contour.CUBIC_SIZE)

    /** The cubic segments of the shape [progress] of the way from one to the other in a box of this size. */
    fun cubics(progress: Float, width: Float, height: Float): FloatArray {
        Contour.sample(from, width.toDouble(), height.toDouble(), a)
        Contour.sample(to, width.toDouble(), height.toDouble(), b)
        Contour.blend(a, b, progress.toDouble(), mixed)
        return Contour.cubics(mixed, width.toDouble(), height.toDouble(), path)
    }
}
