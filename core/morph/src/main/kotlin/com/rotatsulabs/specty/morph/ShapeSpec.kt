package com.rotatsulabs.specty.morph

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A closed shape that can be seen from its centre, described by how far its edge lies along each direction.
 *
 * [radius] is measured in normalised space, where the box spans -1..1 on both axes, along the direction
 * (cos [phi], sin [phi]); y grows downward and [phi] runs clockwise from the right. A point of the edge in pixels is
 * (w/2 * (1 + radius * cos phi), h/2 * (1 + radius * sin phi)). Two shapes drawn in the same box can be blended by
 * blending their radii, whatever their corner counts.
 */
fun interface ShapeSpec {
    fun radius(phi: Double, width: Double, height: Double): Double
}

object Specs {
    val Circle = ShapeSpec { _, _, _ -> 1.0 }

    /** |x|^n + |y|^n = 1. n = 2 is a circle, 4 a squircle, large n approaches a square. */
    fun squircle(n: Double = 4.0) = ShapeSpec { phi, _, _ ->
        (abs(cos(phi)).pow(n) + abs(sin(phi)).pow(n)).pow(-1.0 / n)
    }

    /** Corner radii in pixels, clockwise from the top left. A radius larger than half the short side is clamped. */
    fun roundedRect(topStart: Double, topEnd: Double, bottomEnd: Double, bottomStart: Double) =
        ShapeSpec { phi, w, h -> roundedRectRadius(phi, w, h, topStart, topEnd, bottomEnd, bottomStart) }

    fun roundedRect(radius: Double) = roundedRect(radius, radius, radius, radius)

    /** A stadium: the corner radius is half the short side. */
    val Pill = ShapeSpec { phi, w, h ->
        val r = min(w, h) / 2
        roundedRectRadius(phi, w, h, r, r, r, r)
    }

    /**
     * A regular polygon of [sides] corners, rounded by averaging its radius over [softness] of the angle between two
     * corners (0 sharp, 1 as round as it gets), and scaled so its corners touch the box.
     */
    fun polygon(sides: Int, softness: Double = 0.5, rotation: Double = -PI / 2): ShapeSpec {
        val step = 2 * PI / sides
        fun sharp(phi: Double): Double {
            val local = Math.floorMod(((phi - rotation) / step * 1e9).toLong(), 1_000_000_000L) / 1e9 * step
            return cos(PI / sides) / cos(local - step / 2)
        }
        val window = softness.coerceIn(0.0, 1.0) * step
        val taps = 24
        fun soft(phi: Double): Double {
            if (window == 0.0) return sharp(phi)
            var sum = 0.0
            for (i in 0 until taps) sum += sharp(phi + (i / (taps - 1.0) - 0.5) * window)
            return sum / taps
        }
        val peak = (0 until sides * 8).maxOf { soft(rotation + it * step / 8) }
        return ShapeSpec { phi, _, _ -> soft(phi) / peak }
    }

    /**
     * An outline with [lobes] bumps. [depth] is how far the valleys sink (0 a circle), [sharpness] narrows the bumps
     * (1 round, above 1 pointed).
     */
    fun scalloped(lobes: Int, depth: Double, sharpness: Double = 1.0, rotation: Double = -PI / 2) =
        ShapeSpec { phi, _, _ ->
            val bump = (0.5 + 0.5 * cos(lobes * (phi - rotation))).pow(sharpness)
            (1 - depth) + depth * bump
        }

    val Cookie = scalloped(9, 0.09)
    val Sunny = scalloped(8, 0.16, 2.0)
    val Flower = scalloped(5, 0.22, 0.8)
    val Burst = scalloped(12, 0.12, 1.6)
}

internal fun roundedRectRadius(
    phi: Double, w: Double, h: Double,
    topStart: Double, topEnd: Double, bottomEnd: Double, bottomStart: Double,
): Double {
    val dx = cos(phi)
    val dy = sin(phi)
    val limit = min(w, h) / 2
    val px = w / 2
    val py = h / 2
    val tEdge = min(if (abs(dx) < EPS) Double.MAX_VALUE else 1 / abs(dx), if (abs(dy) < EPS) Double.MAX_VALUE else 1 / abs(dy))
    val hx = tEdge * dx
    val hy = tEdge * dy
    val corner = when {
        hx < 0 && hy < 0 -> topStart
        hx >= 0 && hy < 0 -> topEnd
        hx >= 0 -> bottomEnd
        else -> bottomStart
    }.coerceIn(0.0, limit)
    if (corner == 0.0) return tEdge
    val rx = corner / px
    val ry = corner / py
    if (abs(hx) <= 1 - rx || abs(hy) <= 1 - ry) return tEdge
    val cx = if (hx < 0) -(1 - rx) else 1 - rx
    val cy = if (hy < 0) -(1 - ry) else 1 - ry
    val a = (dx / rx).pow(2) + (dy / ry).pow(2)
    val b = -2 * (cx * dx / (rx * rx) + cy * dy / (ry * ry))
    val c = (cx / rx).pow(2) + (cy / ry).pow(2) - 1
    return (-b + sqrt(max(0.0, b * b - 4 * a * c))) / (2 * a)
}

private const val EPS = 1e-12
