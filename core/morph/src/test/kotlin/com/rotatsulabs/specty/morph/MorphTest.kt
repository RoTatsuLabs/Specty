package com.rotatsulabs.specty.morph

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

class MorphTest {
    private fun radii(spec: ShapeSpec, w: Double = 100.0, h: Double = 100.0) = Contour.sample(spec, w, h)

    private fun point(r: Double, i: Int, w: Double, h: Double) =
        (w / 2 * (1 + r * cos(Contour.angle(i)))) to (h / 2 * (1 + r * sin(Contour.angle(i))))

    /** Distance from a point to the stadium of a w x h box. */
    private fun stadiumDistance(x: Double, y: Double, w: Double, h: Double): Double {
        val r = h / 2
        val cx = (x - w / 2).coerceIn(-(w / 2 - r), w / 2 - r)
        return hypot(x - w / 2 - cx, y - h / 2) - r
    }

    @Test
    fun aCircleIsOneEverywhere() {
        assertTrue(radii(Specs.Circle).all { abs(it - 1.0) < 1e-12 })
    }

    @Test
    fun aSquircleReachesTheEdgesAndBulgesAtTheCorners() {
        val r = radii(Specs.squircle(4.0))
        assertEquals(1.0, r[0], 1e-9)
        assertEquals(Math.pow(0.5, -0.25), r[Contour.SAMPLES / 8], 1e-9)
    }

    @Test
    fun aSharpRectangleReachesItsCorners() {
        val r = radii(Specs.roundedRect(0.0), 100.0, 50.0)
        assertEquals(1.0, r[0], 1e-9)
        assertEquals(1.0, r[Contour.SAMPLES / 4], 1e-9)
        assertEquals(Math.sqrt(2.0), r[Contour.SAMPLES / 8], 1e-9)
    }

    @Test
    fun aPillLiesOnItsStadium() {
        val w = 200.0
        val h = 56.0
        val r = radii(Specs.Pill, w, h)
        for (i in 0 until Contour.SAMPLES) {
            val (x, y) = point(r[i], i, w, h)
            assertEquals("sample $i", 0.0, stadiumDistance(x, y, w, h), 1e-6)
        }
    }

    @Test
    fun aRoundedRectWithUnevenCornersIsRoundOnlyWhereAsked() {
        val r = radii(Specs.roundedRect(0.0, 24.0, 0.0, 24.0), 100.0, 100.0)
        val topLeft = r[Contour.SAMPLES * 5 / 8]
        val topRight = r[Contour.SAMPLES * 7 / 8]
        assertEquals(Math.sqrt(2.0), topLeft, 1e-9)
        assertTrue(topRight < Math.sqrt(2.0) - 0.1)
    }

    @Test
    fun polygonsAndScallopsRepeatEveryLobe() {
        for ((spec, n) in listOf(Specs.polygon(5) to 5, Specs.Cookie to 9, Specs.Sunny to 8, Specs.polygon(3, 0.3) to 3)) {
            val r = radii(spec)
            val shift = Contour.SAMPLES / n.toDouble()
            for (i in 0 until Contour.SAMPLES) {
                val j = i + shift
                if (abs(j - Math.round(j)) > 1e-9) continue
                assertEquals(r[i], r[Math.floorMod(Math.round(j).toInt(), Contour.SAMPLES)], 1e-6)
            }
        }
    }

    @Test
    fun aPolygonFillsTheBoxButNeverLeavesIt() {
        for (n in 3..8) for (soft in listOf(0.0, 0.5, 1.0)) {
            val r = radii(Specs.polygon(n, soft))
            assertEquals("n=$n soft=$soft", 1.0, r.max(), 0.02)
            assertTrue(r.min() > 0.3)
        }
    }

    @Test
    fun aBlendStartsAndEndsOnItsShapes() {
        val a = radii(Specs.Circle)
        val b = radii(Specs.Cookie)
        assertTrue(Contour.blend(a, b, 0.0).contentEquals(a))
        assertTrue(Contour.blend(a, b, 1.0).contentEquals(b))
        val mid = Contour.blend(a, b, 0.5)
        for (i in a.indices) assertEquals((a[i] + b[i]) / 2, mid[i], 1e-12)
    }

    @Test
    fun aSpringThatOvershootsNeverFoldsTheShape() {
        val a = radii(Specs.Circle)
        val b = radii(Specs.Flower)
        for (t in listOf(-3.0, -0.5, 1.4, 4.0)) assertTrue(Contour.blend(a, b, t).all { it > 0.0 })
    }

    @Test
    fun theCurveIsClosedAndMoves() {
        val c = Contour.cubics(radii(Specs.Cookie), 100.0, 100.0)
        val last = Contour.CUBIC_SIZE
        assertEquals(c[0], c[last - 2], 1e-3f)
        assertEquals(c[1], c[last - 1], 1e-3f)
        assertTrue(c.all { it.isFinite() })
    }

    @Test
    fun theCurveStaysSmoothBetweenTwoShapesOfDifferentSizes() {
        val morph = Morph(Specs.Pill, Specs.Cookie)
        var previous: FloatArray? = null
        for (step in 0..20) {
            val t = step / 20f
            val w = 220f - 120f * t
            val h = 56f + 44f * t
            val c = morph.cubics(t, w, h).copyOf()
            assertTrue(c.all { it.isFinite() })
            previous?.let { p ->
                var worst = 0f
                for (i in c.indices) worst = max(worst, abs(c[i] - p[i]))
                assertTrue("step $step jumped $worst", worst < 40f)
            }
            previous = c
        }
    }
}
