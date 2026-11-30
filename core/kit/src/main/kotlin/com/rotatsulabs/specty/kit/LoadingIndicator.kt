package com.rotatsulabs.specty.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.morph.Morph
import com.rotatsulabs.specty.morph.ShapeSpec
import com.rotatsulabs.specty.morph.Specs
import kotlin.math.floor

private val Sequence: List<ShapeSpec> = listOf(
    Specs.Burst, Specs.Cookie, Specs.polygon(5, 0.6), Specs.polygon(4, 0.5), Specs.Sunny, Specs.Flower, Specs.Circle,
)

/**
 * A shape that turns into the next one on a spring while it rotates, for waits of unknown length. One value runs along
 * the sequence and its fraction is the blend, so the shape is the same at the end of one step and the start of the next.
 */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = Kit.colors.primary,
    size: Dp = 48.dp,
    description: String = "Loading",
) {
    val count = Sequence.size
    val morphs = remember { List(count) { Morph(Sequence[it], Sequence[(it + 1) % count]) } }
    val position = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            position.animateTo(floor(position.value) + 1f, Motion.spatial(Speed.Slow))
            if (position.value >= count) position.snapTo(position.value - count)
        }
    }
    val turn = rememberInfiniteTransition(label = "turn").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Restart),
        label = "rotation",
    )
    val path = remember { Path() }
    Canvas(
        modifier
            .size(size)
            .graphicsLayer { rotationZ = turn.value }
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
    ) {
        val value = position.value
        val step = floor(value).toInt()
        val cubics = morphs[Math.floorMod(step, count)].cubics(value - step, this.size.width, this.size.height)
        drawPath(cubics.into(path), color)
    }
}
