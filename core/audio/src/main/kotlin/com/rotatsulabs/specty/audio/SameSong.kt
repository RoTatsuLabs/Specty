package com.rotatsulabs.specty.audio

import kotlin.math.abs

/** Whether two files are likely the same recording in another copy or format, judged by name and length. */
object SameSong {
    private const val LENGTH_SLACK_MS = 3000L
    private val TRACK_NUMBER = Regex("""^\s*\d{1,3}\s*[._-]\s*""")
    private val EXPLICIT = Regex("""[\[(]\s*(explicit|e)\s*[\])]""", RegexOption.IGNORE_CASE)

    private fun key(text: String): String =
        text.replace(TRACK_NUMBER, "").replace(EXPLICIT, "").lowercase().filter { it.isLetterOrDigit() }

    fun matches(title: String, artist: String?, durationMs: Long, otherTitle: String, otherArtist: String?, otherDurationMs: Long): Boolean {
        val name = key(title)
        if (name.isEmpty() || name != key(otherTitle)) return false
        val a = artist?.let(::key).orEmpty()
        val b = otherArtist?.let(::key).orEmpty()
        if (a.isNotEmpty() && b.isNotEmpty() && a != b) return false
        // Without a length there is only the name to go on, which is not enough unless the artists agree.
        if (durationMs <= 0 || otherDurationMs <= 0) return a.isNotEmpty() && a == b
        return abs(durationMs - otherDurationMs) <= LENGTH_SLACK_MS
    }
}
