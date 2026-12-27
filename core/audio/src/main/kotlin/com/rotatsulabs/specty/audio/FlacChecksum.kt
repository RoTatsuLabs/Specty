package com.rotatsulabs.specty.audio

import java.security.MessageDigest
import kotlin.math.round

/**
 * A FLAC encoder stores the MD5 of the original samples (little-endian, interleaved, whole bytes per sample) in the
 * STREAMINFO block. Decoding the file and hashing the result shows whether any audio was damaged or cut.
 */
object FlacChecksum {
    class StreamInfo(val bitsPerSample: Int, val channels: Int, val md5: ByteArray) {
        /** Encoders write all zeros when they did not compute an MD5. */
        val hasMd5: Boolean get() = md5.any { it.toInt() != 0 }
    }

    enum class Result { MATCH, MISMATCH, UNAVAILABLE }

    /**
     * Reads STREAMINFO through [readAt] (offset, length; may return fewer bytes at the end of the file). Null when the
     * file does not start with FLAC, after any ID3v2 tags.
     */
    fun parseStreamInfo(readAt: (offset: Long, length: Int) -> ByteArray): StreamInfo? {
        val offset = start(readAt)
        val block = readAt(offset, 4 + 4 + STREAMINFO_BYTES)
        if (block.size < 8 + STREAMINFO_BYTES) return null
        if (String(block, 0, 4, Charsets.ISO_8859_1) != "fLaC") return null
        if ((block[4].toInt() and 0x7f) != 0) return null
        val b = block.copyOfRange(8, 8 + STREAMINFO_BYTES)
        val channels = ((b[12].toInt() shr 1) and 7) + 1
        val bits = (((b[12].toInt() and 1) shl 4) or ((b[13].toInt() and 0xff) shr 4)) + 1
        return StreamInfo(bits, channels, b.copyOfRange(18, 34))
    }

    /**
     * The encoder's name from the VORBIS_COMMENT block, such as "reference libFLAC 1.4.3 20230623". Null when the
     * file is not FLAC or names none.
     */
    fun parseEncoder(readAt: (offset: Long, length: Int) -> ByteArray): String? {
        var offset = start(readAt)
        val magic = readAt(offset, 4)
        if (magic.size < 4 || String(magic, Charsets.ISO_8859_1) != "fLaC") return null
        offset += 4
        repeat(MAX_BLOCKS) {
            val head = readAt(offset, 4)
            if (head.size < 4) return null
            val length = (head[1].toInt() and 0xff shl 16) or (head[2].toInt() and 0xff shl 8) or (head[3].toInt() and 0xff)
            if (head[0].toInt() and 0x7f == VORBIS_COMMENT) {
                val size = readAt(offset + 4, 4)
                if (size.size < 4) return null
                val count = size.foldRight(0) { byte, sum -> (sum shl 8) or (byte.toInt() and 0xff) }
                if (count <= 0 || count > length - 4) return null
                return String(readAt(offset + 8, minOf(count, MAX_ENCODER)), Charsets.UTF_8).trim().ifEmpty { null }
            }
            if (head[0].toInt() and 0x80 != 0) return null
            offset += 4 + length
        }
        return null
    }

    /** Where the FLAC stream begins, after any ID3v2 tags. */
    private fun start(readAt: (offset: Long, length: Int) -> ByteArray): Long {
        var offset = 0L
        while (true) {
            val head = readAt(offset, 10)
            if (head.size < 10 || head[0] != 'I'.code.toByte() || head[1] != 'D'.code.toByte() || head[2] != '3'.code.toByte()) return offset
            val size = (head[6].toInt() and 0x7f shl 21) or (head[7].toInt() and 0x7f shl 14) or
                (head[8].toInt() and 0x7f shl 7) or (head[9].toInt() and 0x7f)
            offset += 10 + size
        }
    }

    /**
     * Hashes [pcm], which holds the decoded samples as 32-bit float, and compares with the stored MD5. Only 16 and
     * 24-bit mono or stereo files are checked: a float holds those exactly, and the channel order of larger layouts
     * is not known to match. Anything else is unavailable, not a mismatch.
     */
    fun verify(info: StreamInfo, pcm: PcmFile): Result {
        if (!info.hasMd5 || info.channels != pcm.channels) return Result.UNAVAILABLE
        if ((info.bitsPerSample != 16 && info.bitsPerSample != 24) || info.channels > 2) return Result.UNAVAILABLE
        val scale = (1L shl (info.bitsPerSample - 1)).toDouble()
        val width = info.bitsPerSample / 8
        val digest = MessageDigest.getInstance("MD5")
        var out = ByteArray(0)
        pcm.forEachChunk { samples, frames ->
            val count = frames * pcm.channels
            if (out.size != count * width) out = ByteArray(count * width)
            for (i in 0 until count) {
                val v = round(samples[i] * scale).toInt()
                for (j in 0 until width) out[i * width + j] = (v shr (8 * j)).toByte()
            }
            digest.update(out, 0, count * width)
        }
        return if (digest.digest().contentEquals(info.md5)) Result.MATCH else Result.MISMATCH
    }

    private const val STREAMINFO_BYTES = 34
    private const val VORBIS_COMMENT = 4
    private const val MAX_BLOCKS = 64
    private const val MAX_ENCODER = 120
}
