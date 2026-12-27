// Ported from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
package com.rotatsulabs.specty.audio.tempo

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

/** hears a song's key through a long window that can tell low notes apart, the short one the drums need can't */
internal class KeyFinder(private val sampleRate: Int) {
    private val ring = FloatArray(FrameSize)
    private var writeIndex = 0
    private var untilFrame = FrameSize
    private val magnitude = FloatArray(FrameSize / 2 + 1)
    private val spectrum = Spectrum(FrameSize)
    private val lowBin = (LowHz / sampleRate * FrameSize).toInt()
    private val highBin = (HighHz / sampleRate * FrameSize).toInt()

    // how much of the song sits on each tenth of a semitone, so a song tuned a little sharp still folds onto its own notes
    private val pitches = DoubleArray(Steps)
    private val frame = FloatArray(Steps)

    class Found(val pitchClass: Int, val minor: Boolean, val confidence: Float)

    fun feed(sample: Float) {
        ring[writeIndex] = sample
        writeIndex = (writeIndex + 1) and (FrameSize - 1)
        if (--untilFrame == 0) {
            untilFrame = FrameSize / 2
            readFrame()
        }
    }

    private fun readFrame() {
        spectrum.read(ring, writeIndex, magnitude)
        frame.fill(0f)
        var total = 0f
        for (bin in lowBin..highBin) {
            val here = magnitude[bin]
            if (here <= magnitude[bin - 1] || here < magnitude[bin + 1] || here < QuietPeak) continue
            // the note sits between bins, a curve through the three nearest says where
            val a = ln(magnitude[bin - 1] + 1e-9f)
            val b = ln(here + 1e-9f)
            val c = ln(magnitude[bin + 1] + 1e-9f)
            val shift = (0.5f * (a - c) / (a - 2f * b + c - 1e-12f)).coerceIn(-0.5f, 0.5f)
            val note = 12.0 * ln((bin + shift) * sampleRate / FrameSize / 440.0) / ln(2.0) + 69.0
            // square roots, so one loud bass note can't outweigh a whole chord
            val weight = sqrt(here)
            frame[Math.floorMod(floor(note * StepsPerNote + 0.5).toInt(), Steps)] += weight
            total += weight
        }
        // every moment counts the same, however loud it is
        if (total > 0f) for (i in frame.indices) pitches[i] += (frame[i] / total).toDouble()
    }

    /** the key (0 is C) and how sure it is, 0..1; under about 0.3 it's a guess */
    fun find(): Found? {
        val notes = notes() ?: return null
        val scores = DoubleArray(24)
        for (root in 0 until 12) {
            for (i in 0 until 12) {
                val level = notes[(i + root) % 12]
                scores[root] += level * MajorShape[i]
                scores[root + 12] += level * MinorShape[i]
            }
            scores[root + 12] += MinorLean
        }
        val best = scores.indices.maxBy { scores[it] }
        val share = 1.0 / scores.sumOf { exp(it - scores[best]) }
        return Found(best % 12, minor = best >= 12, confidence = (share * 2.5).toFloat().coerceIn(0f, 1f))
    }

    // the twelve notes, averaging 1 each, once the song's own tuning is taken out
    private fun notes(): DoubleArray? {
        if (pitches.sum() <= 0.0) return null
        var x = 0.0
        var y = 0.0
        for (i in pitches.indices) {
            val angle = 2.0 * PI * i / StepsPerNote
            x += pitches[i] * cos(angle)
            y += pitches[i] * sin(angle)
        }
        val tuning = atan2(y, x) / (2.0 * PI)
        val notes = DoubleArray(12)
        for (i in pitches.indices) {
            val at = i / StepsPerNote.toDouble() - tuning
            val nearest = Math.rint(at)
            notes[Math.floorMod(nearest.toInt(), 12)] += pitches[i] * exp(-0.5 * ((at - nearest) / 0.18).let { it * it })
        }
        val scale = 12.0 / notes.sum().coerceAtLeast(1e-9)
        return DoubleArray(12) { notes[it] * scale }
    }

    private companion object {
        const val FrameSize = 8_192
        const val StepsPerNote = 10
        const val Steps = 12 * StepsPerNote
        const val LowHz = 65f
        const val HighHz = 2_000f
        const val QuietPeak = 1e-3f
        // what each note of the scale says about a key, learnt from songs people had written the key down for
        val MajorShape = doubleArrayOf(1.987, -1.139, 0.392, -1.063, 1.028, -0.203, -0.924, 1.709, -1.011, 0.153, -1.162, 0.208)
        val MinorShape = doubleArrayOf(2.101, -0.737, -0.055, 0.133, -0.399, -0.357, -0.572, 1.664, -0.565, -0.989, 0.149, -0.348)
        const val MinorLean = 0.558
    }
}
