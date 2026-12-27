package com.rotatsulabs.specty.audio.tempo

import com.rotatsulabs.specty.audio.Fft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/** Magnitudes of one Hann-windowed frame held in a ring buffer. */
internal class Spectrum(private val frameSize: Int) {
    private val fft = Fft(frameSize)
    private val window = DoubleArray(frameSize) { 0.5 - 0.5 * cos(2.0 * PI * it / (frameSize - 1)) }
    private val real = DoubleArray(frameSize)
    private val imaginary = DoubleArray(frameSize)

    /** [ring] holds the last frame, the oldest sample at [start]; [magnitudes] gets frameSize / 2 + 1 values. */
    fun read(ring: FloatArray, start: Int, magnitudes: FloatArray) {
        for (i in 0 until frameSize) {
            real[i] = ring[(start + i) and (frameSize - 1)] * window[i]
            imaginary[i] = 0.0
        }
        fft.transform(real, imaginary)
        for (k in magnitudes.indices) magnitudes[k] = sqrt(real[k] * real[k] + imaginary[k] * imaginary[k]).toFloat()
    }
}
