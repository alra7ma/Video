package com.vidiohatak.audioeditor

import com.vidiohatak.domain.AudioMetadataConfig
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

object WavAndMetadataWriter {

    fun buildWavBytes(
        stereoPcm: ShortArray,
        sampleRate: Int,
        metadata: AudioMetadataConfig = AudioMetadataConfig()
    ): ByteArray {
        val out = ByteArrayOutputStream(44 + stereoPcm.size * 2)
        writeWavToStream(out, stereoPcm, sampleRate, metadata)
        return out.toByteArray()
    }

    fun writeWavFile(
        targetFile: File,
        stereoPcm: ShortArray,
        sampleRate: Int,
        metadata: AudioMetadataConfig = AudioMetadataConfig()
    ) {
        BufferedOutputStream(FileOutputStream(targetFile), 64 * 1024).use { bos ->
            writeWavToStream(bos, stereoPcm, sampleRate, metadata)
            bos.flush()
        }
    }

    private fun writeWavToStream(
        out: OutputStream,
        stereoPcm: ShortArray,
        sampleRate: Int,
        metadata: AudioMetadataConfig
    ) {
        val channels = 2
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val dataBytesLen = stereoPcm.size * 2

        val infoChunk = buildInfoChunkOrEmpty(metadata)
        val riffPayloadSize = 4 + (8 + 16) + (8 + dataBytesLen) + infoChunk.size

        out.writeAscii("RIFF")
        out.writeIntLE(riffPayloadSize)
        out.writeAscii("WAVE")

        out.writeAscii("fmt ")
        out.writeIntLE(16)
        out.writeShortLE(1) // PCM
        out.writeShortLE(channels)
        out.writeIntLE(sampleRate)
        out.writeIntLE(byteRate)
        out.writeShortLE(channels * bitsPerSample / 8)
        out.writeShortLE(bitsPerSample)

        out.writeAscii("data")
        out.writeIntLE(dataBytesLen)
        val chunkSamples = 8192
        val chunkBuf = ByteArray(chunkSamples * 2)
        var offset = 0
        while (offset < stereoPcm.size) {
            val count = minOf(chunkSamples, stereoPcm.size - offset)
            var b = 0
            for (i in 0 until count) {
                val s = stereoPcm[offset + i].toInt()
                chunkBuf[b++] = (s and 0xFF).toByte()
                chunkBuf[b++] = ((s ushr 8) and 0xFF).toByte()
            }
            out.write(chunkBuf, 0, count * 2)
            offset += count
        }

        if (infoChunk.isNotEmpty()) out.write(infoChunk)
    }

    private fun buildInfoChunkOrEmpty(meta: AudioMetadataConfig): ByteArray {
        val subChunks = ByteArrayOutputStream()
        fun addTag(fourCc: String, value: String) {
            if (value.isBlank()) return
            val strBytes = (value.trim() + "\u0000").toByteArray(Charsets.UTF_8)
            subChunks.writeAscii(fourCc)
            subChunks.writeIntLE(strBytes.size)
            subChunks.write(strBytes)
            if (strBytes.size % 2 != 0) subChunks.write(0)
        }
        addTag("INAM", meta.title)
        addTag("IART", meta.artist)
        addTag("IPRD", meta.album)
        addTag("ICMT", meta.comment)
        val inner = subChunks.toByteArray()
        if (inner.isEmpty()) return ByteArray(0)

        val list = ByteArrayOutputStream(12 + inner.size)
        list.writeAscii("LIST")
        list.writeIntLE(4 + inner.size)
        list.writeAscii("INFO")
        list.write(inner)
        return list.toByteArray()
    }

    private fun OutputStream.writeAscii(s: String) {
        write(s.toByteArray(Charsets.US_ASCII))
    }

    private fun OutputStream.writeIntLE(v: Int) {
        write(v and 0xFF)
        write((v ushr 8) and 0xFF)
        write((v ushr 16) and 0xFF)
        write((v ushr 24) and 0xFF)
    }

    private fun OutputStream.writeShortLE(v: Int) {
        write(v and 0xFF)
        write((v ushr 8) and 0xFF)
    }
}

object Mp4MetadataInjector {

    /**
     * Injects iTunes-compatible `udta/meta/ilst` metadata & optional JPEG cover art into an `.m4a` file.
     * Safely adjusts `stco` chunk offsets if `moov` appears before `mdat`, or appends atom cleanly when `moov` trails `mdat`.
     */
    fun injectMetadataAndCover(
        m4aFile: File,
        metadata: AudioMetadataConfig,
        coverJpegBytes: ByteArray?
    ) {
        val hasTags = metadata.title.isNotBlank() || metadata.artist.isNotBlank() ||
            metadata.album.isNotBlank() || metadata.comment.isNotBlank() ||
            (coverJpegBytes != null && coverJpegBytes.isNotEmpty())
        if (!hasTags || !m4aFile.exists()) return

        val tmpOut = File(m4aFile.parentFile ?: return, "${m4aFile.name}.meta.tmp")
        try {
            val udtaBox = buildUdtaAtom(metadata, coverJpegBytes)
            var wroteSafely = false
            RandomAccessFile(m4aFile, "r").use { raf ->
                val boxes = parseTopLevelBoxes(raf)
                val moov = boxes.firstOrNull { it.type == "moov" } ?: return
                if (moov.size !in 9..(32L * 1024L * 1024L)) return
                val mdat = boxes.firstOrNull { it.type == "mdat" }

                val moovPayloadLen = (moov.size - 8L).toInt()
                val existingMoovPayload = ByteArray(moovPayloadLen)
                raf.seek(moov.offset + 8L)
                raf.readFully(existingMoovPayload)

                val newMoov = wrapBox("moov", existingMoovPayload + udtaBox)
                val patchedMoov = if (mdat != null && moov.offset < mdat.offset) {
                    shiftChunkOffsetsInBox(newMoov, udtaBox.size)
                } else {
                    newMoov
                }

                BufferedOutputStream(FileOutputStream(tmpOut), 64 * 1024).use { bos ->
                    val copyBuf = ByteArray(64 * 1024)
                    for (b in boxes) {
                        if (b.type == "moov") {
                            bos.write(patchedMoov)
                        } else {
                            raf.seek(b.offset)
                            var remaining = b.size
                            while (remaining > 0L) {
                                val toRead = minOf(copyBuf.size.toLong(), remaining).toInt()
                                val r = raf.read(copyBuf, 0, toRead)
                                if (r <= 0) break
                                bos.write(copyBuf, 0, r)
                                remaining -= r
                            }
                        }
                    }
                    bos.flush()
                }
                wroteSafely = true
            }
            if (wroteSafely && tmpOut.exists() && tmpOut.length() > 0L) {
                if (!tmpOut.renameTo(m4aFile)) {
                    tmpOut.copyTo(m4aFile, overwrite = true)
                    runCatching { tmpOut.delete() }
                }
            }
        } finally {
            runCatching { if (tmpOut.exists()) tmpOut.delete() }
        }
    }

    private data class Mp4Box(val type: String, val offset: Long, val size: Long)

    private fun parseTopLevelBoxes(raf: RandomAccessFile): List<Mp4Box> {
        val list = mutableListOf<Mp4Box>()
        val fileLen = raf.length()
        val hdr = ByteArray(8)
        var pos = 0L
        while (pos + 8L <= fileLen) {
            raf.seek(pos)
            raf.readFully(hdr)
            val size32 = ByteBuffer.wrap(hdr, 0, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
            val type = String(hdr, 4, 4, Charsets.ISO_8859_1)
            val boxSize = when (size32) {
                0L -> fileLen - pos
                1L -> {
                    if (pos + 16L > fileLen) break
                    val ext = ByteArray(8)
                    raf.readFully(ext)
                    ByteBuffer.wrap(ext).order(ByteOrder.BIG_ENDIAN).long
                }
                else -> size32
            }
            if (boxSize < 8L || pos + boxSize > fileLen) break
            list.add(Mp4Box(type, pos, boxSize))
            pos += boxSize
        }
        return list
    }

    private fun buildUdtaAtom(meta: AudioMetadataConfig, coverJpeg: ByteArray?): ByteArray {
        val items = ByteArrayOutputStream()
        fun addTextTag(atom4cc: String, value: String) {
            if (value.isBlank()) return
            val utf8 = value.trim().toByteArray(Charsets.UTF_8)
            val dataBody = ByteArrayOutputStream(8 + utf8.size).apply {
                write(byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0)) // UTF-8 flag + locale
                write(utf8)
            }.toByteArray()
            val dataAtom = wrapBox("data", dataBody)
            items.write(wrapBox(atom4cc, dataAtom))
        }
        addTextTag("\u00A9nam", meta.title)
        addTextTag("\u00A9ART", meta.artist)
        addTextTag("\u00A9alb", meta.album)
        addTextTag("\u00A9cmt", meta.comment)
        if (coverJpeg != null && coverJpeg.isNotEmpty()) {
            val dataBody = ByteArrayOutputStream(8 + coverJpeg.size).apply {
                write(byteArrayOf(0, 0, 0, 13, 0, 0, 0, 0)) // type 13 = JPEG
                write(coverJpeg)
            }.toByteArray()
            items.write(wrapBox("covr", wrapBox("data", dataBody)))
        }
        val ilst = wrapBox("ilst", items.toByteArray())
        val hdlr = wrapBox(
            "hdlr",
            byteArrayOf(
                0, 0, 0, 0,
                0, 0, 0, 0,
                'm'.code.toByte(), 'd'.code.toByte(), 'i'.code.toByte(), 'r'.code.toByte(),
                'a'.code.toByte(), 'p'.code.toByte(), 'p'.code.toByte(), 'l'.code.toByte(),
                0, 0, 0, 0,
                0, 0, 0, 0,
                0
            )
        )
        val metaBody = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 0)) // FullBox version/flags
            write(hdlr)
            write(ilst)
        }.toByteArray()
        return wrapBox("udta", wrapBox("meta", metaBody))
    }

    private fun shiftChunkOffsetsInBox(boxBytes: ByteArray, delta: Int): ByteArray {
        val copy = boxBytes.clone()
        val containers = setOf("moov", "trak", "mdia", "minf", "stbl")
        fun walk(start: Int, end: Int) {
            var pos = start + 8
            while (pos + 8 <= end) {
                val sz = ByteBuffer.wrap(copy, pos, 4).order(ByteOrder.BIG_ENDIAN).int
                if (sz < 8 || pos + sz > end) break
                val type = String(copy, pos + 4, 4, Charsets.ISO_8859_1)
                when {
                    type == "stco" && pos + 16 <= end -> {
                        val count = ByteBuffer.wrap(copy, pos + 12, 4).order(ByteOrder.BIG_ENDIAN).int
                        for (i in 0 until count) {
                            val offPos = pos + 16 + i * 4
                            if (offPos + 4 <= pos + sz) {
                                val oldVal = ByteBuffer.wrap(copy, offPos, 4).order(ByteOrder.BIG_ENDIAN).int
                                ByteBuffer.wrap(copy, offPos, 4).order(ByteOrder.BIG_ENDIAN).putInt(oldVal + delta)
                            }
                        }
                    }
                    type in containers -> walk(pos, pos + sz)
                }
                pos += sz
            }
        }
        walk(0, copy.size)
        return copy
    }

    private fun wrapBox(type4cc: String, payload: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(8 + payload.size)
        buf.put(type4cc.toByteArray(Charsets.ISO_8859_1).copyOf(4))
        buf.put(payload)
        return buf.array()
    }
}
