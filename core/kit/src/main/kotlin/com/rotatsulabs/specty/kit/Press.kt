package com.rotatsulabs.specty.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import kotlin.math.max

/** 0 at rest and 1 while pressed: it goes down fast and comes back on a bounce, so a release overshoots. */
@Composable
internal fun rememberPress(source: InteractionSource): Float {
    val pressed by source.collectIsPressedAsState()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(pressed) {
        progress.animateTo(if (pressed) 1f else 0f, if (pressed) Motion.spatial(Speed.Fast) else Motion.bounce())
    }
    return progress.value
}

/** Shrinks on a press and swells back with a bounce, for content that is not a button shape of its own. */
@Composable
internal fun Modifier.pressBounce(source: InteractionSource): Modifier {
    val press = rememberPress(source)
    return graphicsLayer {
        val scale = PressMath.scale(press)
        scaleX = scale
        scaleY = scale
    }
}

/** Grows what is measured to at least 48 dp each way, keeping it centred, so small controls stay easy to hit. */
internal fun Modifier.minTouchTarget(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val minSide = 48.dp.roundToPx()
    val width = max(placeable.width, minSide)
    val height = max(placeable.height, minSide)
    layout(width, height) { placeable.placeRelative((width - placeable.width) / 2, (height - placeable.height) / 2) }
}
