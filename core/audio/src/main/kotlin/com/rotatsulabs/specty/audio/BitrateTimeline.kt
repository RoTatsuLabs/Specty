package com.rotatsulabs.specty.audio

/** How many bits each part of a file spends, from the size and time of its packets. */
object BitrateTimeline {
    private const val POINTS = 120
    private const val PACKETS_PER_POINT = 4

    /**
     * [lines] are "time,size" rows as FFprobe writes them. Returns kbit/s for equal slices of the track, or null when
     * there is too little to draw.
     */
    fun kbps(lines: Sequence<String>, durationSec: Double): FloatArray? {
        if (durationSec <= 0.0) return null
        val packets = lines.mapNotNull { line ->
            val parts = line.split(',')
            val at = parts.getOrNull(0)?.toDoubleOrNull() ?: return@mapNotNull null
            val size = parts.getOrNull(1)?.trim()?.toLongOrNull() ?: return@mapNotNull null
            at to size
        }.toList()
        val points = minOf(POINTS, packets.size / PACKETS_PER_POINT)
        if (points < 2) return null
        val first = packets.first().first
        val bytes = LongArray(points)
        for ((at, size) in packets) bytes[((at - first) / durationSec * points).toInt().coerceIn(0, points - 1)] += size
        val slice = durationSec / points
        return FloatArray(points) { (bytes[it] * 8 / slice / 1000).toFloat() }
    }
}
