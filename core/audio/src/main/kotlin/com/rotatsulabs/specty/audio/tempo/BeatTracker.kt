// Ported from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
package com.rotatsulabs.specty.audio.tempo

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** turns what the network heard into a steady run of beats and bars, filling in the ones a break or a fill hides */
internal object BeatTracker {

    /** frames: where each beat falls, in network frames. strength: how clearly each was heard. ones: how much each sounded like the start of a bar */
    class Found(val frames: FloatArray, val strength: FloatArray, val ones: FloatArray, val confidence: Float)

    val None = Found(FloatArray(0), FloatArray(0), FloatArray(0), 0f)

    fun find(heard: BeatNet.Heard, framesPerSecond: Float): Found {
        val beats = beats(heard.beat, framesPerSecond)
        if (beats.size < 8) return None
        val strength = FloatArray(beats.size) { peakNear(heard.beat, beats[it], 2) }
        val placed = FloatArray(beats.size) { settle(heard.beat, beats[it]) }
        val ones = FloatArray(beats.size) { peakNear(heard.bar, beats[it], 2) }
        return Found(placed, strength, ones, strength.average().toFloat())
    }

    // the best chain of beats through the whole song: each step's gap may only drift a little from the last, so one odd hit can't pull it off the pulse
    private fun beats(heard: FloatArray, framesPerSecond: Float): IntArray {
        val fine = FloatArray(heard.size * Fine) { i ->
            val at = i / Fine
            val part = (i % Fine) / Fine.toFloat()
            heard[at] * (1f - part) + heard[min(at + 1, heard.lastIndex)] * part
        }
        val frames = fine.size
        val rate = framesPerSecond * Fine
        val shortest = (60f / MaxBpm * rate).roundToInt()
        val longest = (60f / MinBpm * rate).roundToInt()
        val gaps = longest - shortest + 1
        if (frames < longest * 4) return IntArray(0)

        // a beat is rewarded where the network heard one, and every frame between beats where it heard nothing
        val on = FloatArray(frames) { ln(fine[it].coerceIn(Floor, 1f - Floor)) }
        val off = DoubleArray(frames + 1)
        for (t in 0 until frames) off[t + 1] = off[t] + ln((1f - fine[t]).coerceAtLeast(Floor) / QuietShare)

        val drift = Array(gaps) { to ->
            val reach = ((shortest + to) * MaxDrift).roundToInt().coerceAtLeast(1)
            FloatArray(2 * reach + 1) { k ->
                val from = shortest + to + k - reach
                -DriftCost * abs((shortest + to) / from.toFloat() - 1f)
            }
        }
        // a slight lean towards everyday tempos, enough to settle a coin toss between a count and its double
        val lean = FloatArray(gaps) { g ->
            val octaves = ln(60f * rate / (shortest + g) / EverydayBpm) / ln(2f)
            TempoLean * octaves * octaves
        }
        val score = Array(longest + 1) { FloatArray(gaps) }
        val cameFrom = ByteArray(frames * gaps)
        for (t in 0 until frames) {
            val now = score[t % (longest + 1)]
            for (g in 0 until gaps) {
                val gap = shortest + g
                val before = t - gap
                if (before < 0) {
                    // the song may open anywhere in a beat, what came before it costs only its quiet
                    now[g] = off[t].toFloat() + on[t]
                    cameFrom[t * gaps + g] = Start
                    continue
                }
                val previous = score[before % (longest + 1)]
                val costs = drift[g]
                val reach = costs.size / 2
                var best = Float.NEGATIVE_INFINITY
                var from = g
                for (k in max(0, g - reach)..min(gaps - 1, g + reach)) {
                    val value = previous[k] + costs[k - g + reach]
                    if (value > best) { best = value; from = k }
                }
                now[g] = best + (off[t] - off[before + 1]).toFloat() + on[t] - lean[g]
                cameFrom[t * gaps + g] = from.toByte()
            }
        }

        var end = frames - 1
        var gap = 0
        var best = Float.NEGATIVE_INFINITY
        for (t in frames - longest until frames) {
            val tail = (off[frames] - off[t + 1]).toFloat()
            val row = score[t % (longest + 1)]
            for (g in 0 until gaps) if (row[g] + tail > best) { best = row[g] + tail; end = t; gap = g }
        }
        val found = ArrayList<Int>()
        var at = end
        while (at >= 0) {
            found += at
            val from = cameFrom[at * gaps + gap]
            if (from == Start) break
            at -= shortest + gap
            gap = from.toInt()
        }
        found.reverse()
        return IntArray(found.size) { found[it] }
    }

    // the chain counts in whole steps, the hit itself sits between them: where the network was surest, to a fraction of a frame
    private fun settle(heard: FloatArray, at: Int): Float {
        val near = (at / Fine.toFloat()).roundToInt()
        var top = near.coerceIn(0, heard.lastIndex)
        for (f in max(0, near - 1)..min(heard.lastIndex, near + 1)) if (heard[f] > heard[top]) top = f
        if (heard[top] < SettleFloor || top == 0 || top == heard.lastIndex) return at / Fine.toFloat()
        val before = ln(heard[top - 1] + 1e-4f)
        val peak = ln(heard[top] + 1e-4f)
        val after = ln(heard[top + 1] + 1e-4f)
        val bend = before - 2 * peak + after
        return top + if (bend < 0f) (0.5f * (before - after) / bend).coerceIn(-0.5f, 0.5f) else 0f
    }

    private fun peakNear(heard: FloatArray, at: Int, reach: Int): Float {
        val near = (at / Fine.toFloat()).roundToInt()
        var best = 0f
        for (f in max(0, near - reach)..min(heard.lastIndex, near + reach)) best = max(best, heard[f])
        return best
    }

    // the network hears 43 frames a second, the chain steps twice as fine so a tempo isn't rounded away
    private const val Fine = 2
    private const val MinBpm = 55f
    private const val MaxBpm = 215f
    private const val Floor = 0.002f
    // how many quiet frames one beat is worth
    private const val QuietShare = 1f
    private const val EverydayBpm = 110f
    private const val TempoLean = 0.2f
    private const val MaxDrift = 0.08f
    private const val DriftCost = 60f
    private const val Start: Byte = -1
    private const val SettleFloor = 0.05f
}
