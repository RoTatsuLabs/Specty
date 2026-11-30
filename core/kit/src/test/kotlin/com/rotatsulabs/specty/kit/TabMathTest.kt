package com.rotatsulabs.specty.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabMathTest {
    @Test
    fun theEdgeMovedTowardIsTheStiffOne() {
        val right = TabMath.stiffness(0, 2)
        assertTrue(right.right > right.left)
        val left = TabMath.stiffness(2, 0)
        assertTrue(left.left > left.right)
    }

    @Test
    fun aTabThatStaysPutUsesOneSteadyStiffness() {
        val same = TabMath.stiffness(1, 1)
        assertEquals(same.left, same.right, 0f)
    }

    @Test
    fun theIndicatorStretchesWhileTheEdgesPartAndNeverGoesNegative() {
        assertEquals(100f to 100f, TabMath.span(1f, 2f, 100f))
        assertEquals(50f to 250f, TabMath.span(0.5f, 3f, 100f))
        assertEquals(300f to 0f, TabMath.span(3f, 2.9f, 100f))
    }
}
