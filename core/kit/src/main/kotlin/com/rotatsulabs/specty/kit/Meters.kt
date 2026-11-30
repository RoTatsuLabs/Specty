package com.rotatsulabs.specty.kit

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** A progress line whose filled part is a travelling wave. */
@Composable
fun WavyProgress(progress: Float, modifier: Modifier = Modifier) {
    val active = Kit.colors.primary
    val track = Kit.colors.surfaceContainerHighest
    var target by remember { mutableStateOf(0f) }
    LaunchedEffect(progress) { target = progress.coerceIn(0f, 1f) }
    val shown by animateFloatAsState(target, Motion.spatial(Speed.Slow), label = "wavy")
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(modifier.fillMaxWidth().height(16.dp)) {
        val stroke = 6.dp.toPx()
        val mid = size.height / 2
        val start = stroke / 2
        val end = (size.width - stroke / 2) * shown.coerceIn(0f, 1f)
        val wavelength = 26.dp.toPx()
        val amplitude = 3.dp.toPx()
        if (end > start) {
            val path = Path()
            var x = start
            path.moveTo(x, mid + amplitude * sin(x / wavelength * 2 * PI.toFloat() - phase))
            while (x < end) {
                x = minOf(x + 2.dp.toPx(), end)
                path.lineTo(x, mid + amplitude * sin(x / wavelength * 2 * PI.toFloat() - phase))
            }
            drawPath(path, active, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        val rest = maxOf(end, start) + 10.dp.toPx()
        val last = size.width - stroke / 2
        if (rest < last) {
            drawLine(track, Offset(rest, mid), Offset(last, mid), stroke, StrokeCap.Round)
            drawCircle(active, 2.dp.toPx(), Offset(last, mid))
        }
    }
}

/** A read-only scale: a thick track filled up to an upright handle, with a dot at the centre. */
@Composable
fun MeterSlider(position: Float, modifier: Modifier = Modifier, accent: Color = Kit.colors.primary) {
    val track = Kit.colors.surfaceContainerHighest
    val dot = Kit.colors.onSurfaceVariant
    val shown by animateFloatAsState(position.coerceIn(0f, 1f), Motion.spatial(), label = "meterSlider")
    Canvas(modifier.fillMaxWidth().height(28.dp)) {
        val handle = 4.dp.toPx()
        val gap = 6.dp.toPx()
        val height = 16.dp.toPx()
        val top = (size.height - height) / 2
        val x = handle / 2 + (size.width - handle) * shown.coerceIn(0f, 1f)
        val radius = CornerRadius(height / 2)
        if (x - gap > 0f) drawRoundRect(accent, Offset(0f, top), Size(x - gap, height), radius)
        if (x + gap < size.width) drawRoundRect(track, Offset(x + gap, top), Size(size.width - x - gap, height), radius)
        drawCircle(dot, 2.dp.toPx(), Offset(size.width / 2, size.height / 2))
        drawRoundRect(accent, Offset(x - handle / 2, 0f), Size(handle, size.height), CornerRadius(handle / 2))
    }
}
