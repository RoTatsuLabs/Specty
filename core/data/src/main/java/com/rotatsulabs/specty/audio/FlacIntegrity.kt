package com.rotatsulabs.specty.audio

import android.content.Context
import android.net.Uri
import com.rotatsulabs.specty.data.Trace
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Compares the decoded audio of a FLAC file with the MD5 its encoder stored. */
internal object FlacIntegrity {
    /** Null when the file is not FLAC, cannot be read at an offset, or has nothing to check against. */
    fun check(context: Context, uri: Uri, info: AudioInfo, pcm: PcmFile): FlacChecksum.Result? {
        if (info.codec != "flac") return null
        return reading(context, uri) { channel ->
            val stream = FlacChecksum.parseStreamInfo { offset, length -> readAt(channel, offset, length) }
            stream?.let { FlacChecksum.verify(it, pcm) }
        }
    }

    /** The encoder a FLAC file names, or null. */
    fun encoder(context: Context, uri: Uri, info: AudioInfo): String? {
        if (info.codec != "flac") return null
        return reading(context, uri) { channel -> FlacChecksum.parseEncoder { offset, length -> readAt(channel, offset, length) } }
    }

    private fun <T> reading(context: Context, uri: Uri, read: (FileChannel) -> T?): T? =
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                read(FileInputStream(pfd.fileDescriptor).channel)
            }
        } catch (e: IOException) {
            Trace.w("Checksum", e) { "Cannot read $uri" }
            null
        } catch (e: SecurityException) {
            Trace.w("Checksum", e) { "No access to $uri" }
            null
        }

    private fun readAt(channel: FileChannel, offset: Long, length: Int): ByteArray {
        val buffer = ByteBuffer.allocate(length)
        while (buffer.hasRemaining()) {
            if (channel.read(buffer, offset + buffer.position()) < 0) break
        }
        return buffer.array().copyOf(buffer.position())
    }
}
