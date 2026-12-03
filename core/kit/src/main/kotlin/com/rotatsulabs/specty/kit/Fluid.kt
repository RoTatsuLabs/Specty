package com.rotatsulabs.specty.kit

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * The switch between sibling pages. The new page slides in on a spatial spring, so it overshoots a little and settles,
 * while it fades in without overshoot; the old one slides back and fades faster. [forward] picks the side it comes from.
 */
object Fluid {
    fun pages(forward: Boolean): ContentTransform {
        val side = if (forward) 1 else -1
        val enter = slideInHorizontally(Motion.spatial()) { side * it / 5 } +
            fadeIn(Motion.effects()) +
            scaleIn(Motion.spatial(), initialScale = 0.94f)
        val exit = slideOutHorizontally(Motion.spatial()) { -side * it / 6 } +
            fadeOut(Motion.effects(Speed.Fast)) +
            scaleOut(Motion.effects(), targetScale = 0.97f)
        return enter togetherWith exit
    }
}
