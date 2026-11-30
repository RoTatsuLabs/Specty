package com.rotatsulabs.specty.kit

import kotlin.math.max

/** Stiffness for each edge of a tab indicator. The edge it moves toward is the stiff one, so it leads and the other trails. */
class EdgeStiffness(val left: Float, val right: Float)

object TabMath {
    private const val LEADING = 700f
    private const val TRAILING = 260f
    private const val STEADY = 400f

    fun stiffness(from: Int, to: Int): EdgeStiffness = when {
        to > from -> EdgeStiffness(left = TRAILING, right = LEADING)
        to < from -> EdgeStiffness(left = LEADING, right = TRAILING)
        else -> EdgeStiffness(STEADY, STEADY)
    }

    /** Start and width in pixels of an indicator between two edges given in tabs, never negative. */
    fun span(left: Float, right: Float, tabWidth: Float): Pair<Float, Float> = left * tabWidth to max(0f, (right - left) * tabWidth)
}
