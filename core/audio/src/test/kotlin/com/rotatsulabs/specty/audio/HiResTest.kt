package com.rotatsulabs.specty.audio

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.pow

class HiResTest {
    private val fft = AnalysisVersion.AUTH_FFT
    private val sixteenBit = 2.0.pow(-15).let { it * it / 12.0 }

    private fun assess(
        rate: Int = 96_000,
        bits: Int? = 24,
        floorDb: Double? = -10.0,
        effectiveBits: Int? = 24,
        edgeHz: Double? = null,
    ): AuthenticityReport {
        val binHz = rate.toDouble() / fft
        val whole = FloatArray(fft / 2) {
            val f = it * binHz
            // A smooth fall, so a full-band file has no edge; or the same with an 80 dB cliff at the edge.
            (-40.0 - 0.7 * f / 1000.0 - if (edgeHz != null && f >= edgeHz) 80.0 else 0.0).toFloat()
        }
        val floor = floorDb?.let { sixteenBit * 10.0.pow(it / 10.0) }
        val info = AudioInfo("t", "flac", null, rate, 2, bits, null, null, 30.0, 1000)
        return AuthenticityAnalyzer.assess(info, AuthSpectra(rate, fft, whole, List(12) { whole }, floor), effectiveBits)
    }

    @Test
    fun theSampleRateAloneDecidesWhatCountsAsHiRes() {
        for (floor in listOf(-10.0, 5.0, null)) assertEquals("floor $floor", Verdict.HI_RES, assess(floorDb = floor).verdict)
        assertEquals(Verdict.HI_RES, assess(bits = 16, effectiveBits = 16, floorDb = 8.0).verdict)
        assertEquals(Verdict.GENUINE, assess(rate = 48_000).verdict)
    }

    @Test
    fun anUpsampledCdRateSourceIsNotHiRes() {
        assertEquals(Verdict.UPSAMPLED, assess(edgeHz = 21_400.0, floorDb = 3.0).verdict)
    }
}
