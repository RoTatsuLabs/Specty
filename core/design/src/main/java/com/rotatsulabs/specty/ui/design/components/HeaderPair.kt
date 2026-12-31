// The split and merge of the pair is after MaterialGlass (https://github.com/Rahkeen/MaterialGlass), MIT License.
package com.rotatsulabs.specty.ui.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.kit.FluidPiece
import com.rotatsulabs.specty.kit.LocalFluid
import com.rotatsulabs.specty.kit.fluid
import com.rotatsulabs.specty.kit.fluidSupported

/**
 * Two joined header buttons. Under Fluid they behave as one: they split out of one drop when they appear,
 * and a pressed one swells into the other, then pushes it away and pinches off.
 */
@Composable
fun HeaderPair(first: @Composable () -> Unit, second: @Composable () -> Unit, modifier: Modifier = Modifier) {
    if (!fluidSupported || !LocalFluid.current) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(PairGap)) {
            first()
            second()
        }
        return
    }
    var firstDown by remember { mutableStateOf(false) }
    var secondDown by remember { mutableStateOf(false) }
    val firstPress = rememberPressSquish(firstDown)
    val secondPress = rememberPressSquish(secondDown)
    var firstWidth by remember { mutableIntStateOf(0) }
    var secondWidth by remember { mutableIntStateOf(0) }
    val apart = remember { Animatable(0f) }
    LaunchedEffect(Unit) { apart.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 140f)) }
    val colour = MaterialTheme.colorScheme.surfaceContainer

    Row(
        // Always there, so that whatever comes near can find the two buttons; it only shows where they stretch.
        modifier.fluid(true) {
            if (firstWidth == 0 || secondWidth == 0) return@fluid emptyList()
            val gap = PairGap.toPx()
            val p = apart.value
            val a = firstPress.grow.value.coerceAtLeast(0f)
            val b = secondPress.grow.value.coerceAtLeast(0f)
            val reach = maxOf(a, b, if (p < 0.98f) 1f else 0f).coerceAtMost(1f) * NeckReach.toPx()
            val push = size.height * PairGrowth / 2f
            // The same nudge and swell the buttons' own layers apply.
            fun button(centre: Float, width: Int, grow: Float): FluidPiece {
                val scale = 1f + grow * PairGrowth
                val half = Offset(width * scale / 2f, size.height * scale / 2f)
                val middle = Offset(centre, size.height / 2f)
                return FluidPiece(Rect(middle - half, middle + half), size.height * scale / 2f, colour, reach)
            }
            listOf(
                button(firstWidth / 2f + (1f - p) * (secondWidth + gap) / 2f - secondPress.shove.value * push, firstWidth, a),
                button(firstWidth + gap + secondWidth / 2f - (1f - p) * (firstWidth + gap) / 2f + firstPress.shove.value * push, secondWidth, b),
            )
        },
        horizontalArrangement = Arrangement.spacedBy(PairGap),
    ) {
        Box(
            Modifier
                .onSizeChanged { firstWidth = it.width }
                .pressWatch { firstDown = it }
                .graphicsLayer {
                    val scale = 1f + firstPress.grow.value.coerceAtLeast(0f) * PairGrowth
                    scaleX = scale
                    scaleY = scale
                    translationX = (1f - apart.value) * (secondWidth + PairGap.toPx()) / 2f -
                        secondPress.shove.value * size.height * PairGrowth / 2f
                },
        ) { first() }
        Box(
            Modifier
                .onSizeChanged { secondWidth = it.width }
                .pressWatch { secondDown = it }
                .graphicsLayer {
                    val scale = 1f + secondPress.grow.value.coerceAtLeast(0f) * PairGrowth
                    scaleX = scale
                    scaleY = scale
                    translationX = -(1f - apart.value) * (firstWidth + PairGap.toPx()) / 2f +
                        firstPress.shove.value * size.height * PairGrowth / 2f
                },
        ) { second() }
    }
}

private val PairGap = 2.dp
private val NeckReach = 24.dp
private const val PairGrowth = 0.12f
