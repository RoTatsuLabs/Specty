package com.rotatsulabs.specty.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Streaming look at the stereo image (side against mid, stretches where the channels cancel) and at silence before,
 * after and inside the audio.
 */
class SoundMeter(private val channels: Int, private val sampleRate: Int) {
    private var frames = 0L

    private var leftSquares = 0.0
    private var rightSquares = 0.0
    private var cross = 0.0
    private val midHighs = if (sampleRate >= MIN_RATE_FOR_HIGHS) HighPass(HIGHS_HZ, sampleRate) else null
    private val sideHighs = if (sampleRate >= MIN_RATE_FOR_HIGHS) HighPass(HIGHS_HZ, sampleRate) else null
    private var midHighSquares = 0.0
    private var sideHighSquares = 0.0
    private var secondLeft = 0.0
    private var secondRight = 0.0
    private var secondCross = 0.0
    private var secondFill = 0
    private var outOfPhaseSeconds = 0

    private val window = (sampleRate / 20).coerceAtLeast(1)
    private var windowFill = 0
    private var windowPeak = 0f
    private var quietWindows = 0
    private var firstLoud = -1L
    private var lastLoud = -1L
    private var gaps = 0
    private var gapFrames = 0L
    private val gapSpots = ArrayList<Spot>()

    fun process(samples: FloatArray, n: Int) {
        for (f in 0 until n) {
            val base = f * channels
            var loudest = 0f
            for (c in 0 until channels) loudest = maxOf(loudest, abs(samples[base + c]))
            if (loudest > SILENCE_LEVEL) {
                if (firstLoud < 0) firstLoud = frames
                lastLoud = frames
            }
            frames++
            if (loudest > windowPeak) windowPeak = loudest
            if (++windowFill == window) closeWindow()
            if (channels < 2) continue
            val l = samples[base].toDouble()
            val r = samples[base + 1].toDouble()
            secondLeft += l * l
            secondRight += r * r
            secondCross += l * r
            if (midHighs != null && sideHighs != null) {
                val mid = midHighs.next((l + r) / 2)
                val side = sideHighs.next((l - r) / 2)
                midHighSquares += mid * mid
                sideHighSquares += side * side
            }
            if (++secondFill == sampleRate) closeSecond()
        }
    }

    private fun closeSecond() {
        // Only seconds loud enough to hear (above -50 dBFS) can count against the image.
        val energy = (secondLeft + secondRight) / (2.0 * secondFill)
        if (energy > 1e-5 && secondLeft > 0.0 && secondRight > 0.0 && secondCross / sqrt(secondLeft * secondRight) < -0.2) {
            outOfPhaseSeconds++
        }
        leftSquares += secondLeft
        rightSquares += secondRight
        cross += secondCross
        secondLeft = 0.0
        secondRight = 0.0
        secondCross = 0.0
        secondFill = 0
    }

    /** A quiet run of 1.5 s or more with sound on both sides is a gap. */
    private fun closeWindow() {
        if (windowPeak > SILENCE_LEVEL) {
            if (quietWindows.toLong() * window >= sampleRate * 3L / 2) {
                gaps++
                val length = quietWindows.toLong() * window
                gapFrames += length
                if (gapSpots.size < MAX_SPOTS) gapSpots += Spot((frames - window - length).toDouble() / sampleRate, length.toDouble() / sampleRate)
            }
            quietWindows = 0
        } else if (firstLoud >= 0) {
            quietWindows++
        }
        windowPeak = 0f
        windowFill = 0
    }

    /** Null for mono or silence. */
    fun stereo(): StereoDetail? {
        if (channels < 2) return null
        val left = leftSquares + secondLeft
        val right = rightSquares + secondRight
        val both = cross + secondCross
        val mid = left + right + 2 * both
        val side = (left + right - 2 * both).coerceAtLeast(0.0)
        if (left + right <= 0.0) return null
        val sideToMid = if (mid > 0.0 && side > 0.0) (10.0 * log10(side / mid)).coerceAtLeast(FLOOR_DB) else FLOOR_DB
        return StereoDetail(sideToMidDb = sideToMid, outOfPhaseSeconds = outOfPhaseSeconds, highSideToMidDb = highSideToMid())
    }

    /** Null when there is next to nothing up there to compare. */
    private fun highSideToMid(): Double? {
        if (midHighs == null || midHighSquares / frames.coerceAtLeast(1) < QUIET_HIGHS) return null
        return if (sideHighSquares > 0.0) (10.0 * log10(sideHighSquares / midHighSquares)).coerceAtLeast(FLOOR_DB) else FLOOR_DB
    }

    /** Two second-order Butterworth high-passes in a row, 24 dB per octave. */
    private class HighPass(hz: Double, sampleRate: Int) {
        private val w = 2 * PI * hz / sampleRate
        private val alpha = sin(w) / sqrt(2.0)
        private val b0 = (1 + cos(w)) / 2 / (1 + alpha)
        private val a1 = -2 * cos(w) / (1 + alpha)
        private val a2 = (1 - alpha) / (1 + alpha)
        private val first = DoubleArray(2)
        private val second = DoubleArray(2)

        fun next(x: Double): Double = step(step(x, first), second)

        private fun step(x: Double, z: DoubleArray): Double {
            val y = b0 * x + z[0]
            z[0] = -2 * b0 * x - a1 * y + z[1]
            z[1] = b0 * x - a2 * y
            return y
        }
    }

    fun silence(): Silence {
        val rate = sampleRate.toDouble()
        if (firstLoud < 0) return Silence(leadingSec = frames / rate, trailingSec = 0.0, gaps = 0, gapsSec = 0.0)
        return Silence(
            leadingSec = firstLoud / rate,
            trailingSec = (frames - 1 - lastLoud) / rate,
            gaps = gaps,
            gapsSec = gapFrames / rate,
            gapSpots = gapSpots,
        )
    }

    private companion object {
        /** -60 dBFS: quieter than this is silence, not a fade. */
        const val SILENCE_LEVEL = 0.001f
        const val FLOOR_DB = -120.0
        const val HIGHS_HZ = 10_000.0
        const val MIN_RATE_FOR_HIGHS = 32_000

        /** -80 dBFS as mean power. */
        const val QUIET_HIGHS = 1e-8
    }
}
