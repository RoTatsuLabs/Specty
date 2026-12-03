package com.rotatsulabs.specty.kit

object PressMath {
    /** How much a pressed control shrinks: 8 % at full press. */
    const val DEPTH = 0.08f

    /** The scale for a press of 0 at rest and 1 held. A bouncy release takes [press] below 0 and the control briefly swells. */
    fun scale(press: Float): Float = 1f - DEPTH * press
}
