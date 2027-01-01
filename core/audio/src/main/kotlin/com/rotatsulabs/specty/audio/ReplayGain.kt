package com.rotatsulabs.specty.audio

/** Compares the gain a file's tags ask for with the gain its samples call for. */
object ReplayGain {
    /** The level ReplayGain 2.0 brings every track to. */
    const val REFERENCE_LUFS = -18.0

    /** Opus tags count from -23 LUFS instead. */
    private const val R128_OFFSET_DB = 5.0

    /** A tagged gain within this of the measured one is as good as right. */
    const val CLOSE_DB = 1.0

    data class Check(val measuredDb: Double, val taggedDb: Double?, val albumDb: Double?) {
        /** Tag minus measurement; null when the file carries no track gain. */
        val differenceDb: Double? get() = taggedDb?.let { it - measuredDb }
        val matches: Boolean get() = differenceDb?.let { kotlin.math.abs(it) <= CLOSE_DB } == true
    }

    /** Null when the loudness could not be measured. */
    fun check(tags: List<Pair<String, String>>, lufs: Double?): Check? {
        lufs ?: return null
        fun tag(name: String) = tags.firstOrNull { it.first.equals(name, ignoreCase = true) }?.second
        fun decibels(name: String) = tag(name)?.trim()?.removeSuffix("dB")?.removeSuffix("db")?.trim()?.toDoubleOrNull()
        fun r128(name: String) = tag(name)?.trim()?.toIntOrNull()?.let { it / 256.0 + R128_OFFSET_DB }
        return Check(
            measuredDb = REFERENCE_LUFS - lufs,
            taggedDb = decibels("replaygain_track_gain") ?: r128("r128_track_gain"),
            albumDb = decibels("replaygain_album_gain") ?: r128("r128_album_gain"),
        )
    }
}
