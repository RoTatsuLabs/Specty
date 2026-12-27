// Ported from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
package com.rotatsulabs.specty.audio.tempo

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** a tiny network that hears beats and bar starts in 48 sound bands, plain kotlin so nothing big ships with the app */
internal class BeatNet private constructor(
    private val frontOne: Conv2,
    private val frontTwo: Conv2,
    private val mix: Conv1,
    private val layers: List<Layer>,
    private val head: Conv1,
    private val bandScale: FloatArray,
    private val bandShift: FloatArray,
) {
    /** how likely each frame is a beat, and the first beat of a bar, both 0..1 */
    class Heard(val beat: FloatArray, val bar: FloatArray)

    private class Layer(val dilation: Int, val listen: Conv1, val back: Conv1)

    /** weights laid out as [out][in][tap] */
    private class Conv1(val inputs: Int, val outputs: Int, val taps: Int, val weights: FloatArray, val bias: FloatArray)

    /** weights laid out as [out][in][time tap][band tap] */
    private class Conv2(val inputs: Int, val outputs: Int, val bandTaps: Int, val weights: FloatArray, val bias: FloatArray)

    /** bands holds Bands values per frame, one frame after the other */
    fun listen(bands: FloatArray, frames: Int): Heard {
        if (frames <= 0) return Heard(FloatArray(0), FloatArray(0))
        var state = front(bands, frames)
        val heard = Array(state.size) { FloatArray(frames) }
        val back = Array(state.size) { FloatArray(frames) }
        for (layer in layers) {
            convolve(layer.listen, state, heard, layer.dilation, frames)
            rectify(heard)
            convolve(layer.back, heard, back, 1, frames)
            for (c in state.indices) {
                val into = state[c]
                val add = back[c]
                for (t in 0 until frames) into[t] += add[t]
            }
        }
        rectify(state)
        val out = Array(2) { FloatArray(frames) }
        convolve(head, state, out, 1, frames)
        for (row in out) for (t in 0 until frames) row[t] = 1f / (1f + exp(-row[t]))
        return Heard(out[0], out[1])
    }

    // the first layers hold hundreds of values per frame, so they run a stretch at a time: a long song would need 100 mb at once
    private fun front(bands: FloatArray, frames: Int): Array<FloatArray> {
        val out = Array(mix.outputs) { FloatArray(frames) }
        for (from in 0 until frames step Stretch) {
            val until = min(from + Stretch, frames)
            // two frames either side, that's as far as these layers look
            val first = max(from - 2, 0)
            val part = frontPart(bands, first, min(until + 2, frames) - first)
            for (c in out.indices) System.arraycopy(part[c], from - first, out[c], from, until - from)
        }
        return out
    }

    // looks at small patches of time and pitch, then folds everything into a few channels
    private fun frontPart(bands: FloatArray, first: Int, frames: Int): Array<FloatArray> {
        val planes = Array(Bands) { b ->
            FloatArray(frames) { t -> bands[(first + t) * Bands + b] * bandScale[b] + bandShift[b] }
        }
        val patches = patch(frontTwo, patch(frontOne, arrayOf(planes), frames), frames)
        val flat = Array(patches.size * patches[0].size) { patches[it / patches[0].size][it % patches[0].size] }
        val out = Array(mix.outputs) { FloatArray(frames) }
        convolve(mix, flat, out, 1, frames)
        rectify(out)
        return out
    }

    // a 3-frame wide patch over the bands, stepping two bands at a time so each layer halves them
    private fun patch(conv: Conv2, input: Array<Array<FloatArray>>, frames: Int): Array<Array<FloatArray>> {
        val bandsIn = input[0].size
        val half = conv.bandTaps / 2
        return Array(conv.outputs) { o ->
            Array(bandsIn / 2) { band ->
                val row = FloatArray(frames)
                row.fill(conv.bias[o])
                for (i in 0 until conv.inputs) {
                    for (tap in 0 until conv.bandTaps) {
                        val from = band * 2 + tap - half
                        if (from !in 0 until bandsIn) continue
                        val source = input[i][from]
                        val at = ((o * conv.inputs + i) * 3) * conv.bandTaps + tap
                        addThree(row, source, conv.weights[at], conv.weights[at + conv.bandTaps], conv.weights[at + 2 * conv.bandTaps], 1, frames)
                    }
                }
                for (t in 0 until frames) if (row[t] < 0f) row[t] = 0f
                row
            }
        }
    }

    private fun convolve(conv: Conv1, input: Array<FloatArray>, output: Array<FloatArray>, dilation: Int, frames: Int) {
        for (o in 0 until conv.outputs) {
            val row = output[o]
            row.fill(conv.bias[o])
            for (i in 0 until conv.inputs) {
                val at = (o * conv.inputs + i) * conv.taps
                val source = input[i]
                if (conv.taps == 1) {
                    val w = conv.weights[at]
                    for (t in 0 until frames) row[t] += w * source[t]
                } else {
                    addFive(row, source, conv.weights, at, dilation, frames)
                }
            }
        }
    }

    // the middle runs with all taps in one simple loop the phone can do four at a time, the ends skip what falls outside the song
    private fun addFive(row: FloatArray, source: FloatArray, weights: FloatArray, at: Int, step: Int, frames: Int) {
        val a = weights[at]; val b = weights[at + 1]; val c = weights[at + 2]; val d = weights[at + 3]; val e = weights[at + 4]
        val far = 2 * step
        val from = min(far, frames)
        val until = max(from, frames - far)
        for (t in from until until) {
            row[t] += a * source[t - far] + b * source[t - step] + c * source[t] + d * source[t + step] + e * source[t + far]
        }
        for (t in 0 until from) row[t] += edge(source, weights, at, 5, t, step, frames)
        for (t in until until frames) row[t] += edge(source, weights, at, 5, t, step, frames)
    }

    private fun addThree(row: FloatArray, source: FloatArray, a: Float, b: Float, c: Float, step: Int, frames: Int) {
        for (t in step until frames - step) row[t] += a * source[t - step] + b * source[t] + c * source[t + step]
        row[0] += b * source[0] + if (frames > 1) c * source[1] else 0f
        if (frames > 1) row[frames - 1] += a * source[frames - 2] + b * source[frames - 1]
    }

    private fun edge(source: FloatArray, weights: FloatArray, at: Int, taps: Int, t: Int, step: Int, frames: Int): Float {
        var sum = 0f
        for (tap in 0 until taps) {
            val from = t + (tap - taps / 2) * step
            if (from in 0 until frames) sum += weights[at + tap] * source[from]
        }
        return sum
    }

    private fun rectify(rows: Array<FloatArray>) {
        for (row in rows) for (t in row.indices) if (row[t] < 0f) row[t] = 0f
    }

    companion object {
        const val Bands = 48
        private const val Magic = 0x4D424E31
        private const val Stretch = 1_024

        /** the file is a header, then each layer's weights as one byte each with a scale per output */
        fun read(stream: InputStream): BeatNet = DataInputStream(stream.buffered()).use { input ->
            require(input.readInt() == Magic) { "not a beat listener file" }
            val scale = FloatArray(Bands) { input.readFloat() }
            val shift = FloatArray(Bands) { input.readFloat() }
            val one = input.conv2()
            val two = input.conv2()
            val mix = input.conv1()
            val layers = List(input.readUnsignedByte()) { Layer(input.readUnsignedShort(), input.conv1(), input.conv1()) }
            BeatNet(one, two, mix, layers, input.conv1(), scale, shift)
        }

        private fun DataInputStream.conv1(): Conv1 {
            val inputs = readUnsignedShort()
            val outputs = readUnsignedShort()
            val taps = readUnsignedByte()
            return Conv1(inputs, outputs, taps, weights(outputs, inputs * taps), FloatArray(outputs) { readFloat() })
        }

        private fun DataInputStream.conv2(): Conv2 {
            val inputs = readUnsignedShort()
            val outputs = readUnsignedShort()
            val taps = readUnsignedByte()
            return Conv2(inputs, outputs, taps, weights(outputs, inputs * 3 * taps), FloatArray(outputs) { readFloat() })
        }

        private fun DataInputStream.weights(outputs: Int, each: Int): FloatArray {
            val all = FloatArray(outputs * each)
            for (o in 0 until outputs) {
                val scale = readFloat()
                for (k in 0 until each) all[o * each + k] = readByte() * scale
            }
            return all
        }
    }
}

/** the 48 bands the network listens to: triangles spaced the way ears hear pitch, 30 hz to 10.5 khz */
internal class BeatBands(frameSize: Int, sampleRate: Int) {
    private val from = IntArray(BeatNet.Bands)
    private val weights: Array<FloatArray>
    private val level = 1f / kotlin.math.sqrt(frameSize.toFloat())

    init {
        val edges = DoubleArray(BeatNet.Bands + 2) { hz(mel(30.0) + (mel(10_500.0) - mel(30.0)) * it / (BeatNet.Bands + 1)) }
        val bins = frameSize / 2 + 1
        weights = Array(BeatNet.Bands) { b ->
            val shape = DoubleArray(bins) { bin ->
                val f = bin * sampleRate.toDouble() / frameSize
                min((f - edges[b]) / (edges[b + 1] - edges[b]), (edges[b + 2] - f) / (edges[b + 2] - edges[b + 1])).coerceAtLeast(0.0)
            }
            val first = shape.indexOfFirst { it > 0.0 }.coerceAtLeast(0)
            val last = shape.indexOfLast { it > 0.0 }.coerceAtLeast(first)
            from[b] = first
            FloatArray(last - first + 1) { shape[first + it].toFloat() }
        }
    }

    fun write(magnitudes: FloatArray, into: FloatArray, at: Int) {
        for (b in weights.indices) {
            val shape = weights[b]
            var sum = 0f
            for (k in shape.indices) sum += shape[k] * magnitudes[from[b] + k]
            into[at + b] = ln(1f + 1_000f * level * sum)
        }
    }

    private fun mel(hz: Double) = if (hz >= 1_000.0) 15.0 + ln(hz / 1_000.0) / (ln(6.4) / 27.0) else hz * 3.0 / 200.0
    private fun hz(mel: Double) = if (mel >= 15.0) 1_000.0 * exp(ln(6.4) / 27.0 * (mel - 15.0)) else mel * 200.0 / 3.0
}
