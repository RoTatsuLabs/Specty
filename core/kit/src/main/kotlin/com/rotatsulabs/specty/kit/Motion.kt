package com.rotatsulabs.specty.kit

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring

enum class Speed { Fast, Default, Slow }

/** Spatial springs move and resize things and may overshoot. Effects springs (colour, alpha) settle without overshoot. */
object Motion {
    fun <T> spatial(speed: Speed = Speed.Default): FiniteAnimationSpec<T> = when (speed) {
        Speed.Fast -> spring(dampingRatio = 0.6f, stiffness = 800f)
        Speed.Default -> spring(dampingRatio = 0.8f, stiffness = 380f)
        Speed.Slow -> spring(dampingRatio = 0.8f, stiffness = 200f)
    }

    /** A springy release with a visible bounce, for what answers a touch. */
    fun <T> bounce(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.42f, stiffness = 520f)

    fun <T> effects(speed: Speed = Speed.Default): FiniteAnimationSpec<T> = when (speed) {
        Speed.Fast -> spring(dampingRatio = 1f, stiffness = 3800f)
        Speed.Default -> spring(dampingRatio = 1f, stiffness = 1600f)
        Speed.Slow -> spring(dampingRatio = 1f, stiffness = 800f)
    }
}
