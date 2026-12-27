// The framing follows Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
package com.rotatsulabs.specty.audio.tempo

import com.rotatsulabs.specty.audio.Music

/**
 * Hears tempo and key from the mono mix: brought down to 22.05 kHz, the key from long frames and the beats from a
 * small network over short ones. Only the first ten minutes are listened to.
 */
internal class MusicMeter(private val channels: Int, sampleRate: Int) {
    private val resampler = MonoResampler(sampleRate, SAMPLE_RATE, ::hear)
    private var framesLeft = sampleRate.toLong() * MAX_SECONDS

    private val ring = FloatArray(FRAME)
    private var writeIndex = 0
    private var heard = 0L
    private var sinceHop = 0
    private var frameCount = 0

    private val spectrum = Spectrum(FRAME)
    private val magnitudes = FloatArray(FRAME / 2 + 1)
    private val beatBands = BeatBands(FRAME, SAMPLE_RATE)
    private var bands = FloatArray(BeatNet.Bands * 1024)
    private var bandCount = 0
    private val keyFinder = KeyFinder(SAMPLE_RATE)

    fun process(samples: FloatArray, n: Int) {
        val use = minOf(n.toLong(), framesLeft).toInt()
        framesLeft -= use
        for (f in 0 until use) {
            var sum = 0f
            for (c in 0 until channels) sum += samples[f * channels + c]
            resampler.push(sum / channels)
        }
    }

    private fun hear(samples: FloatArray, count: Int) {
        for (i in 0 until count) {
            ring[writeIndex] = samples[i]
            keyFinder.feed(samples[i])
            writeIndex = (writeIndex + 1) and (FRAME - 1)
            heard++
            if (heard >= FRAME && ++sinceHop >= HOP) {
                sinceHop = 0
                // The network listens to every other frame, which is as fine as beats need.
                if (frameCount++ % LISTEN_EVERY == 0) addBands()
            }
        }
    }

    private fun addBands() {
        spectrum.read(ring, writeIndex, magnitudes)
        if (bandCount + BeatNet.Bands > bands.size) bands = bands.copyOf(bands.size * 2)
        beatBands.write(magnitudes, bands, bandCount)
        bandCount += BeatNet.Bands
    }

    /** Null for audio under 8 s, or when neither a steady beat nor a clear key is there. */
    fun finish(): Music? {
        resampler.finish()
        if (heard < SAMPLE_RATE * MIN_SECONDS) return null
        val network = MusicMeter::class.java.getResourceAsStream("/tempo/beats.weights")?.use(BeatNet::read)
        val bpm = network?.let { tempo(it) }
        val key = keyFinder.find()?.takeIf { it.confidence >= MIN_KEY_CONFIDENCE }
        if (bpm == null && key == null) return null
        return Music(bpm = bpm, pitchClass = key?.pitchClass, minor = key?.minor == true)
    }

    private fun tempo(network: BeatNet): Double? {
        val perSecond = SAMPLE_RATE.toFloat() / HOP / LISTEN_EVERY
        val found = BeatTracker.find(network.listen(bands.copyOf(bandCount), bandCount / BeatNet.Bands), perSecond)
        if (found.frames.size < MIN_BEATS || found.confidence < MIN_BEAT_CONFIDENCE) return null
        // The middle half of the gaps, averaged, so one long or short beat cannot move it.
        val gaps = FloatArray(found.frames.size - 1) { found.frames[it + 1] - found.frames[it] }.apply { sort() }
        val middle = gaps.copyOfRange(gaps.size / 4, gaps.size - gaps.size / 4)
        return 60.0 * perSecond / middle.average()
    }

    private companion object {
        const val SAMPLE_RATE = 22_050
        const val FRAME = 1_024
        const val HOP = 256
        const val LISTEN_EVERY = 2
        const val MIN_SECONDS = 8
        const val MAX_SECONDS = 600
        const val MIN_BEATS = 16
        const val MIN_BEAT_CONFIDENCE = 0.5f
        const val MIN_KEY_CONFIDENCE = 0.3f
    }
}
