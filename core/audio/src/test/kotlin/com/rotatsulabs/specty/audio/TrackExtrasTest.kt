package com.rotatsulabs.specty.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class TrackExtrasTest {
    @Test
    fun replayGainTagsAreComparedWithTheMeasuredLoudness() {
        val right = ReplayGain.check(listOf("REPLAYGAIN_TRACK_GAIN" to "-8.40 dB"), -9.5)!!
        assertEquals(-8.5, right.measuredDb, 1e-9)
        assertTrue(right.matches)
        val wrong = ReplayGain.check(listOf("replaygain_track_gain" to "+2.0 dB"), -9.5)!!
        assertEquals(10.5, wrong.differenceDb!!, 1e-9)
        assertFalse(wrong.matches)
        val opus = ReplayGain.check(listOf("R128_TRACK_GAIN" to "-3456"), -9.5)!!
        assertEquals(-8.5, opus.taggedDb!!, 1e-9)
        assertNull(ReplayGain.check(emptyList(), -9.5)!!.taggedDb)
        assertNull(ReplayGain.check(emptyList(), null))
    }

    @Test
    fun packetSizesBecomeABitrateCurve() {
        val lines = (0 until 400).asSequence().map { "${it * 0.025},${if (it < 200) 400 else 800}" }
        val curve = BitrateTimeline.kbps(lines, 10.0)!!
        assertEquals(100, curve.size)
        assertEquals(128f, curve.first(), 1f)
        assertEquals(256f, curve.last(), 1f)
        assertNull(BitrateTimeline.kbps(sequenceOf("N/A,10"), 10.0))
    }

    @Test
    fun anotherCopyOfASongIsRecognised() {
        assertTrue(SameSong.matches("I Want to See", "Hori", 200_000, "08. I Want to See [E]", "hori", 201_500))
        assertFalse(SameSong.matches("I Want to See", "Hori", 200_000, "I Want to See (Live)", "Hori", 200_000))
        assertFalse(SameSong.matches("Home", "A", 200_000, "Home", "B", 200_000))
        assertFalse(SameSong.matches("Home", null, 200_000, "Home", null, 260_000))
    }

    @Test
    fun clippedStretchesAndGapsAreLocated() {
        val rate = 8000
        // Tone, half a second pinned at full scale from 1 s, then 2 s of silence from 2 s, then tone again.
        val samples = FloatArray(rate * 5) { i ->
            when (i) {
                in rate until rate + rate / 2 -> 1f
                in rate * 2 until rate * 4 -> 0f
                else -> (0.5 * sin(2 * PI * 440.0 * i / rate)).toFloat()
            }
        }
        val bytes = ByteBuffer.allocate(samples.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { bytes.putFloat(it) }
        val file = File.createTempFile("spots", ".f32").also { it.deleteOnExit(); it.writeBytes(bytes.array()) }
        val levels = PcmFile(file, 1, rate).use { LevelAnalyzer.analyze(it) }
        val clip = levels.clipSpots.single()
        assertEquals(1.0, clip.atSec, 0.01)
        assertEquals(0.5, clip.lengthSec, 0.01)
        val gap = levels.silence!!.gapSpots.single()
        assertEquals(2.0, gap.atSec, 0.1)
        assertEquals(2.0, gap.lengthSec, 0.1)
    }
}
