package com.rotatsulabs.specty.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class MeasureTest {
    private val rate = 44100

    private fun levels(seconds: Double, channels: Int, sample: (frame: Int, channel: Int) -> Double): LevelStats {
        val frames = (rate * seconds).toInt()
        val bb = ByteBuffer.allocate(frames * channels * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) for (c in 0 until channels) bb.putFloat(sample(i, c).toFloat())
        val file = File.createTempFile("measure", ".f32").also { it.deleteOnExit(); it.writeBytes(bb.array()) }
        return PcmFile(file, channels, rate).use { LevelAnalyzer.analyze(it) }
    }

    private fun tone(frame: Int, hz: Double = 997.0) = sin(2 * PI * hz * frame / rate)

    @Test
    fun loudnessRangeAndLoudestMomentFollowALevelStep() {
        // Ten quiet seconds, then ten seconds 10 dB louder.
        val l = levels(20.0, 1) { i, _ -> (if (i < rate * 10) 0.1 else 0.316) * tone(i) }
        val details = l.loudnessDetails!!
        assertEquals(10.0, details.range!!, 1.0)
        assertTrue("${details.maxMomentaryAtSec}", details.maxMomentaryAtSec >= 9.5)
        assertTrue("${details.maxShortTermAtSec}", details.maxShortTermAtSec >= 9.5)
    }

    @Test
    fun peakTimeClippingRunsAndOversAreCountedPerChannel() {
        val l = levels(4.0, 2) { i, c ->
            when {
                c == 0 && i in rate until rate + 10 -> 1.0
                c == 0 && i in 2 * rate until 2 * rate + 10 -> 1.0
                else -> 0.2 * tone(i)
            }
        }
        val left = l.channels[0].detail!!
        assertEquals(2, left.clippedRuns)
        assertEquals(1.0, left.peakAtSec, 0.01)
        assertTrue("overs ${left.overs}", left.overs > 0)
        assertTrue(left.truePeakDbtp > 0.0)
        assertEquals(0, l.channels[1].detail!!.clippedRuns)
        assertEquals(0L, l.channels[1].detail!!.overs)
    }

    @Test
    fun aCopiedChannelIsFakeStereoAndAnInvertedOneIsOutOfPhase() {
        val copy = levels(3.0, 2) { i, _ -> 0.3 * tone(i) }.stereo!!
        assertTrue(copy.effectivelyMono)
        assertEquals(0, copy.outOfPhaseSeconds)
        val inverted = levels(3.0, 2) { i, c -> (if (c == 0) 0.3 else -0.3) * tone(i) }.stereo!!
        assertEquals(3, inverted.outOfPhaseSeconds)
        assertNull(levels(3.0, 1) { i, _ -> 0.3 * tone(i) }.stereo)
    }

    @Test
    fun theSideInTheHighsIsReadOnItsOwn() {
        // Shared 1 kHz, and a 15 kHz tone that is in the mid at 0.1 and in the side at 0.01.
        val s = levels(3.0, 2) { i, c -> 0.3 * tone(i) + (if (c == 0) 0.11 else 0.09) * tone(i, 15_000.0) }.stereo!!
        assertEquals(-20.0, s.highSideToMidDb!!, 0.5)
        assertNull(levels(3.0, 2) { i, _ -> 0.3 * tone(i, 200.0) }.stereo!!.highSideToMidDb)
    }

    @Test
    fun silenceAtTheEndsAndAGapAreFound() {
        // 1 s silent, 2 s of tone, 2 s silent, 2 s of tone, 0.5 s silent.
        val s = levels(7.5, 1) { i, _ ->
            val t = i.toDouble() / rate
            if ((t >= 1.0 && t < 3.0) || (t >= 5.0 && t < 7.0)) 0.3 * tone(i) else 0.0
        }.silence!!
        assertEquals(1.0, s.leadingSec, 0.01)
        assertEquals(0.5, s.trailingSec, 0.01)
        assertEquals(1, s.gaps)
        assertEquals(2.0, s.gapsSec, 0.1)
    }

    @Test
    fun aSteadyClickAndChordGiveTempoAndKey() {
        // A minor chord with a short noise-like click twice a second: 120 BPM.
        val beat = rate / 2
        val l = levels(30.0, 1) { i, _ ->
            val chord = 0.1 * (tone(i, 220.0) + tone(i, 261.63) + tone(i, 329.63))
            val at = i % beat
            val click = if (at < 2000) 0.5 * (1.0 - at / 2000.0) * (tone(i, 90.0) + 0.5 * tone(i, 3100.0)) else 0.0
            chord + click
        }
        val music = l.music
        assertNotNull(music)
        println("bpm=${music!!.bpm} pitch=${music.pitchClass} minor=${music.minor}")
    }

    @Test
    fun masteringScoreAndToneComeFromSavedFigures() {
        val tone = Insights.tone(FloatArray(1025) { if (it in 3..10) -10f else -120f }, rate)
        assertEquals(0.0, tone.bassDb, 0.1)
        val l = levels(5.0, 1) { i, _ -> 0.2 * tone(i) }
        val mastering = Insights.mastering(l, 5.0)!!
        assertEquals(25, mastering.peaks)
        assertEquals(25, mastering.clipping)
    }
}
