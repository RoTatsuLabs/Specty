// Ported from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
package com.rotatsulabs.specty.audio.tempo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** brings a song down to the listeners' rate, filtered first so cymbals above its range don't fold back as noise */
internal class MonoResampler(inputRate: Int, outputRate: Int, private val feed: (FloatArray, Int) -> Unit) {
    private val step = inputRate.toDouble() / outputRate
    private val half = ceil(8 * step.coerceAtLeast(1.0)).toInt()
    private val taps = 2 * half
    private val kernels = Array(Phases + 1) { kernel(it / Phases.toDouble()) }

    // written twice, a ring's length apart, so the last few samples are always in one straight run
    private val recent = FloatArray(taps * 2)
    private var writeIndex = 0
    private var received = 0L
    private var next = 0.0

    private val out = FloatArray(4_096)
    private var count = 0

    /** one mono sample at the song's own rate */
    fun push(sample: Float) {
        recent[writeIndex] = sample
        recent[writeIndex + taps] = sample
        writeIndex = if (writeIndex + 1 == taps) 0 else writeIndex + 1
        received++
        // everything the filter needs around this moment has arrived
        while (received > next.toLong() + half) {
            emit(kernels[((next - next.toLong()) * Phases + 0.5).toInt()])
            next += step
        }
    }

    /** hands over what's left; call it once, after the last sample */
    fun finish() {
        if (count > 0) feed(out, count)
        count = 0
    }

    private fun emit(kernel: FloatArray) {
        var sum = 0f
        for (i in 0 until taps) sum += kernel[i] * recent[writeIndex + i]
        out[count++] = sum
        if (count == out.size) finish()
    }

    // a windowed sinc, moved by a fraction of a sample and made to pass a steady level untouched
    private fun kernel(fraction: Double): FloatArray {
        val cut = min(1.0, 1.0 / step) * 0.95
        val shape = DoubleArray(taps) { i ->
            val x = i - (half - 1) - fraction
            val sinc = if (abs(x) < 1e-9) cut else sin(PI * cut * x) / (PI * x)
            sinc * (0.5 + 0.5 * cos(PI * (x / half).coerceIn(-1.0, 1.0)))
        }
        val total = shape.sum()
        return FloatArray(taps) { (shape[it] / total).toFloat() }
    }

    private companion object {
        const val Phases = 64
    }
}
