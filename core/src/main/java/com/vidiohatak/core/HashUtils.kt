package com.vidiohatak.core

import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

object HashUtils {
    private const val BUFFER_SIZE_BYTES = 16 * 1024

    fun computeSha256(file: File, maxBytes: Long = Long.MAX_VALUE): String {
        FileInputStream(file).use { input ->
            return computeSha256(input, maxBytes)
        }
    }

    fun computeSha256(input: InputStream, maxBytes: Long = Long.MAX_VALUE): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE_BYTES)
        var totalRead = 0L
        while (totalRead < maxBytes) {
            val remaining = maxBytes - totalRead
            val toRead = if (remaining < buffer.size) remaining.toInt() else buffer.size
            val read = input.read(buffer, 0, toRead)
            if (read <= 0) break
            digest.update(buffer, 0, read)
            totalRead += read
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
