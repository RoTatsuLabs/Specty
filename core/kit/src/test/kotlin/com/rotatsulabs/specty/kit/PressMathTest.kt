package com.rotatsulabs.specty.kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PressMathTest {
    @Test
    fun aControlShrinksEightPercentWhenHeld() {
        assertEquals(1f, PressMath.scale(0f), 0f)
        assertEquals(0.92f, PressMath.scale(1f), 1e-6f)
    }

    @Test
    fun aBouncyReleaseMakesItSwellPastItsRestingSize() {
        assertTrue(PressMath.scale(-0.3f) > 1f)
    }
}
