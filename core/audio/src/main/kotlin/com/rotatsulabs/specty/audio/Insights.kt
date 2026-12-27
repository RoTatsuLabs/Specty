package com.rotatsulabs.specty.audio

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/** Each band's share of the total energy, in dB below the whole. */
data class Tone(val subDb: Double, val bassDb: Double, val midDb: Double, val trebleDb: Double, val airDb: Double)

/** Mastering quality out of 100: dynamics out of 50, peak headroom and clipping out of 25 each. */
data class Mastering(val score: Int, val dynamics: Int, val peaks: Int, val clipping: Int)

/** Figures read off results that are already saved, so they need no new analysis. */
object Insights {
    private const val SCALE = (Spectrogram.MAX_DB - Spectrogram.MIN_DB) / 255.0

    /** The loudest level each bin of the mix reaches, in dB. */
    fun peakSpectrum(s: Spectrogram): FloatArray {
        val view = s.views[0]
        return FloatArray(s.bins) { k ->
            var top = 0
            for (c in 0 until s.columns) top = maxOf(top, view[c * s.bins + k].toInt() and 0xFF)
            (Spectrogram.MIN_DB + top * SCALE).toFloat()
        }
    }

    /** Sub (under 20 Hz), bass (to 250), mid (to 4k), treble (to 12k) and air, from a spectrum in dB. */
    fun tone(spectrumDb: FloatArray, sampleRate: Int): Tone {
        val binHz = sampleRate / 2.0 / (spectrumDb.size - 1).coerceAtLeast(1)
        val bands = DoubleArray(5)
        // Bin 0 is DC, not sound.
        for (k in 1 until spectrumDb.size) {
            val hz = k * binHz
            val band = when {
                hz < 20.0 -> 0
                hz < 250.0 -> 1
                hz < 4_000.0 -> 2
                hz < 12_000.0 -> 3
                else -> 4
            }
            bands[band] += 10.0.pow(spectrumDb[k] / 10.0)
        }
        val total = bands.sum()
        fun share(band: Int): Double =
            if (bands[band] <= 0.0 || total <= 0.0) Spectrogram.MIN_DB else (10.0 * log10(bands[band] / total)).coerceAtLeast(Spectrogram.MIN_DB)
        return Tone(share(0), share(1), share(2), share(3), share(4))
    }

    /** Null when the DR is unknown, as with silence. */
    fun mastering(levels: LevelStats, durationSec: Double): Mastering? {
        val dr = levels.drTt ?: return null
        // DR 4 earns nothing and DR 14 full marks.
        val dynamics = (((dr.roundToInt() - 4) / 10.0).coerceIn(0.0, 1.0) * 50).roundToInt()
        // -1 dBTP leaves room for any converter; +1.5 clips on most.
        val peaks = (((1.5 - levels.truePeakDbtp) / 2.5).coerceIn(0.0, 1.0) * 25).roundToInt()
        val runs = levels.channels.sumOf { it.detail?.clippedRuns ?: 0 }
        val minutes = (durationSec / 60.0).coerceAtLeast(0.5)
        val clipping = (25.0 - runs / minutes * 5.0).coerceIn(0.0, 25.0).roundToInt()
        return Mastering(dynamics + peaks + clipping, dynamics, peaks, clipping)
    }
}
