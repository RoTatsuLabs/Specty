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
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val channel = FileInputStream(pfd.fileDescriptor).channel
                val stream = FlacChecksum.parseStreamInfo { offset, length -> readAt(channel, offset, length) }
                stream?.let { FlacChecksum.verify(it, pcm) }
            }
        } catch (e: IOException) {
            Trace.w("Checksum", e) { "Cannot read $uri to verify its checksum" }
            null
        } catch (e: SecurityException) {
            Trace.w("Checksum", e) { "No access to $uri to verify its checksum" }
            null
        }
    }

    private fun readAt(channel: FileChannel, offset: Long, length: Int): ByteArray {
        val buffer = ByteBuffer.allocate(length)
        while (buffer.hasRemaining()) {
            if (channel.read(buffer, offset + buffer.position()) < 0) break
        }
        return buffer.array().copyOf(buffer.position())
    }
}
