package com.rotatsulabs.specty.audio

/**
 * Whether the tracks of one album share the same cutoff. A common edge points at how the whole album was made, which
 * one track alone cannot show.
 */
object AlbumPattern {
    data class Found(val matching: Int, val checked: Int, val cutoffHz: Double)

    private const val MIN_TRACKS = 3
    private const val SPREAD_HZ = 400.0

    /**
     * [cutoffs] holds one entry per checked track, null where no cutoff was found. Returns the largest group within
     * [SPREAD_HZ] when it is at least [MIN_TRACKS] tracks and half of those checked, else null.
     */
    fun find(cutoffs: List<Double?>): Found? {
        val sorted = cutoffs.filterNotNull().sorted()
        var start = 0
        var best = IntRange.EMPTY
        for (end in sorted.indices) {
            while (sorted[end] - sorted[start] > SPREAD_HZ) start++
            if (end - start + 1 > best.count()) best = start..end
        }
        val matching = best.count()
        if (matching < MIN_TRACKS || matching * 2 < cutoffs.size) return null
        return Found(matching, cutoffs.size, sorted.slice(best).average())
    }
}
