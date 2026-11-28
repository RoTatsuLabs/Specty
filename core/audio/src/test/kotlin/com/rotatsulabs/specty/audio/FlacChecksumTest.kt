package com.rotatsulabs.specty.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Random

class FlacChecksumTest {
    private fun streamInfo(bits: Int, channels: Int, md5: ByteArray): ByteArray {
        val b = ByteArray(34)
        b[12] = (((channels - 1) shl 1) or ((bits - 1) shr 4)).toByte()
        b[13] = (((bits - 1) and 0xf) shl 4).toByte()
        md5.copyInto(b, 18)
        return b
    }

    private fun flac(bits: Int, channels: Int, md5: ByteArray, id3Bytes: Int = -1): ByteArray {
        val id3 = if (id3Bytes < 0) ByteArray(0) else byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 4, 0, 0,
            ((id3Bytes shr 21) and 0x7f).toByte(), ((id3Bytes shr 14) and 0x7f).toByte(),
            ((id3Bytes shr 7) and 0x7f).toByte(), (id3Bytes and 0x7f).toByte(),
        ) + ByteArray(id3Bytes)
        return id3 + "fLaC".toByteArray() + byteArrayOf(0x80.toByte(), 0, 0, 34) + streamInfo(bits, channels, md5) + ByteArray(100)
    }

    private fun parse(file: ByteArray) = FlacChecksum.parseStreamInfo { offset, length ->
        if (offset >= file.size) ByteArray(0) else file.copyOfRange(offset.toInt(), minOf(file.size, offset.toInt() + length))
    }

    private val md5 = ByteArray(16) { (it + 1).toByte() }

    @Test
    fun streamInfoIsReadWithAndWithoutAnId3Tag() {
        for (id3 in listOf(-1, 0, 5000)) {
            val s = parse(flac(24, 2, md5, id3))
            assertNotNull("id3=$id3", s)
            assertEquals(24, s!!.bitsPerSample)
            assertEquals(2, s.channels)
            assertTrue(s.md5.contentEquals(md5))
            assertTrue(s.hasMd5)
        }
        assertEquals(16, parse(flac(16, 1, md5))!!.bitsPerSample)
    }

    @Test
    fun anAllZeroMd5MeansTheEncoderStoredNone() {
        assertFalse(parse(flac(16, 2, ByteArray(16)))!!.hasMd5)
    }

    @Test
    fun otherFilesAreNotFlac() {
        assertNull(parse("RIFF0000WAVE".toByteArray() + ByteArray(80)))
        assertNull(parse(ByteArray(3)))
    }

    private fun pcmOf(ints: IntArray, bits: Int, channels: Int): PcmFile {
        val scale = (1L shl (bits - 1)).toFloat()
        val bb = ByteBuffer.allocate(ints.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        ints.forEach { bb.putFloat(it / scale) }
        val f = File.createTempFile("md5", ".f32").also { it.deleteOnExit(); it.writeBytes(bb.array()) }
        return PcmFile(f, channels, 44_100)
    }

    private fun md5Of(ints: IntArray, bits: Int): ByteArray {
        val width = bits / 8
        val bytes = ByteArray(ints.size * width) { ((ints[it / width] shr (8 * (it % width))) and 0xff).toByte() }
        return MessageDigest.getInstance("MD5").digest(bytes)
    }

    private fun samples(bits: Int, n: Int): IntArray {
        val r = Random(3)
        val limit = 1 shl (bits - 1)
        return IntArray(n) { r.nextInt(limit * 2) - limit }
    }

    @Test
    fun theDecodedAudioOfAnIntactFileMatches() {
        for (bits in listOf(16, 24)) {
            val ints = samples(bits, 200_000)
            val info = FlacChecksum.StreamInfo(bits, 2, md5Of(ints, bits))
            pcmOf(ints, bits, 2).use { assertEquals("$bits-bit", FlacChecksum.Result.MATCH, FlacChecksum.verify(info, it)) }
        }
    }

    @Test
    fun oneChangedSampleOrACutFileIsAMismatch() {
        val ints = samples(24, 200_000)
        val info = FlacChecksum.StreamInfo(24, 2, md5Of(ints, 24))
        val changed = ints.copyOf().also { it[123_456] = it[123_456] xor 1 }
        pcmOf(changed, 24, 2).use { assertEquals(FlacChecksum.Result.MISMATCH, FlacChecksum.verify(info, it)) }
        pcmOf(ints.copyOf(150_000), 24, 2).use { assertEquals(FlacChecksum.Result.MISMATCH, FlacChecksum.verify(info, it)) }
    }

    @Test
    fun whatCannotBeCheckedIsUnavailableNotDamaged() {
        val ints = samples(16, 60_000)
        val good = md5Of(ints, 16)
        pcmOf(ints, 16, 2).use {
            assertEquals(FlacChecksum.Result.UNAVAILABLE, FlacChecksum.verify(FlacChecksum.StreamInfo(16, 2, ByteArray(16)), it))
            assertEquals(FlacChecksum.Result.UNAVAILABLE, FlacChecksum.verify(FlacChecksum.StreamInfo(12, 2, good), it))
            assertEquals(FlacChecksum.Result.UNAVAILABLE, FlacChecksum.verify(FlacChecksum.StreamInfo(16, 6, good), it))
            assertEquals(FlacChecksum.Result.UNAVAILABLE, FlacChecksum.verify(FlacChecksum.StreamInfo(16, 1, good), it))
        }
    }
}
