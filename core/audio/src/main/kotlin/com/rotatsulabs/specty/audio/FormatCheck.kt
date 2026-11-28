package com.rotatsulabs.specty.audio

/**
 * A file name is a claim; the codec the probe finds in the bytes is the fact. Only the extensions that name one codec
 * are checked, because containers such as MP4, WAV and Ogg hold several.
 */
object FormatCheck {
    private val EXPECTED = mapOf(
        "flac" to setOf("flac"),
        "alac" to setOf("alac"),
        "wv" to setOf("wavpack"),
        "ape" to setOf("ape"),
        "mp3" to setOf("mp3"),
        "opus" to setOf("opus"),
    )

    /** The extension as written when it names a codec the file does not hold, else null. */
    fun wrongExtension(fileName: String, codec: String): String? {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        val expected = EXPECTED[extension] ?: return null
        return extension.takeIf { codec.lowercase() !in expected }
    }
}
