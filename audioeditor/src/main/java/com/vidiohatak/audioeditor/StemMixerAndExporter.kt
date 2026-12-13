package com.vidiohatak.audioeditor

import android.content.Context
import android.net.Uri
import com.vidiohatak.core.AppResult
import com.vidiohatak.domain.AudioMetadataConfig
import com.vidiohatak.domain.AudioOutputFormat
import com.vidiohatak.domain.SeparatedStemTrack
import com.vidiohatak.storage.StorageWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

class StemMixerAndExporter(
    private val context: Context,
    private val storageManager: StorageWorkspaceManager,
    private val formatExporter: AudioFormatExporter
) {
    /**
     * Pure PCM mixing math factoring mute, solo, and per-track gain with soft peak protection.
     */
    fun mixStemBuffers(
        tracks: List<SeparatedStemTrack>,
        pcmByFilePath: Map<String, ShortArray>
    ): ShortArray {
        val anySolo = tracks.any { it.solo }
        val activeTracks = tracks.filter { track ->
            if (anySolo) track.solo && !track.muted else !track.muted
        }
        if (activeTracks.isEmpty()) return ShortArray(0)

        var maxSamples = 0
        for (t in activeTracks) {
            val len = pcmByFilePath[t.filePath]?.size ?: 0
            if (len > maxSamples) maxSamples = len
        }
        if (maxSamples == 0) return ShortArray(0)

        val floatMix = FloatArray(maxSamples)
        var peakAbs = 0f
        for (track in activeTracks) {
            val pcm = pcmByFilePath[track.filePath] ?: continue
            val g = track.gain.coerceIn(0f, 2f)
            if (g <= 0.001f) continue
            for (i in pcm.indices) {
                val v = floatMix[i] + (pcm[i] / 32768f) * g
                floatMix[i] = v
                val av = abs(v)
                if (av > peakAbs) peakAbs = av
            }
        }

        val scale = if (peakAbs > 0.99f) 0.98f / peakAbs else 1f
        return ShortArray(maxSamples) { idx ->
            val v = if (scale < 1f) floatMix[idx] * scale else floatMix[idx]
            val soft = if (abs(v) > 0.96f) tanh(v.toDouble()).toFloat() else v
            (soft * 32767f).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    suspend fun loadTrackPcmMap(tracks: List<SeparatedStemTrack>): Pair<Int, Map<String, ShortArray>> =
        withContext(Dispatchers.IO) {
            var sampleRate = 44_100
            val map = LinkedHashMap<String, ShortArray>(tracks.size)
            for (t in tracks) {
                val f = File(t.filePath)
                if (!f.exists()) continue
                val wav = readWavPcmIfValid(f)
                if (wav != null) {
                    sampleRate = wav.first
                    map[t.filePath] = wav.second
                } else {
                    val dec = runCatching {
                        AudioCapabilityInspector.decodeToStereoPcm(context, Uri.fromFile(f), targetSampleRate = 44_100)
                    }.getOrNull()
                    if (dec != null) {
                        sampleRate = dec.sampleRate
                        map[t.filePath] = dec.samplesStereo
                    }
                }
            }
            sampleRate to map
        }

    suspend fun exportMergedMix(
        tracks: List<SeparatedStemTrack>,
        format: AudioOutputFormat,
        bitrateKbps: Int = 192,
        title: String = "مزيج المسارات"
    ): AppResult<File> = withContext(Dispatchers.IO) {
        val (sr, pcmMap) = loadTrackPcmMap(tracks)
        val mixed = mixStemBuffers(tracks, pcmMap)
        if (mixed.isEmpty()) {
            return@withContext AppResult.Error("لا توجد مسارات نشطة للدمج (تحقق من عدم كتم جميع المسارات).")
        }
        formatExporter.exportStereoPcm(
            stereoPcm = mixed,
            sampleRate = sr,
            format = format,
            bitrateKbps = bitrateKbps,
            outputPrefix = "stem_mix",
            metadata = AudioMetadataConfig(title = title)
        )
    }

    suspend fun saveSingleStem(
        track: SeparatedStemTrack,
        format: AudioOutputFormat,
        bitrateKbps: Int = 192
    ): AppResult<File> = withContext(Dispatchers.IO) {
        val src = File(track.filePath)
        if (!src.exists()) return@withContext AppResult.Error("ملف المسار المؤقت غير موجود.")
        if (format == AudioOutputFormat.WAV) {
            val out = storageManager.createExportFile("stem_${track.stemType.key}", "wav")
            src.copyTo(out, overwrite = true)
            return@withContext AppResult.Success(out)
        }
        val wav = readWavPcmIfValid(src)
        val pcm = wav?.second ?: run {
            AudioCapabilityInspector.decodeToStereoPcm(context, Uri.fromFile(src)).samplesStereo
        }
        val sr = wav?.first ?: track.sampleRate
        formatExporter.exportStereoPcm(
            stereoPcm = pcm,
            sampleRate = sr,
            format = format,
            bitrateKbps = bitrateKbps,
            outputPrefix = "stem_${track.stemType.key}",
            metadata = AudioMetadataConfig(title = track.stemType.labelAr)
        )
    }

    suspend fun exportAllStemsBatch(
        tracks: List<SeparatedStemTrack>,
        format: AudioOutputFormat,
        bitrateKbps: Int = 192
    ): AppResult<List<File>> = withContext(Dispatchers.IO) {
        val exported = ArrayList<File>(tracks.size)
        for (track in tracks) {
            when (val res = saveSingleStem(track, format, bitrateKbps)) {
                is AppResult.Success -> exported.add(res.data)
                is AppResult.Error -> return@withContext AppResult.Error(res.message)
            }
        }
        if (exported.isEmpty()) AppResult.Error("لا توجد مسارات متاحة للتصدير.")
        else AppResult.Success(exported)
    }

    companion object {
        private const val MAX_DIRECT_WAV_BYTES = 64L * 1024L * 1024L

        fun readWavPcmIfValid(file: File): Pair<Int, ShortArray>? {
            if (!file.exists() || file.length() < 44L) return null
            return runCatching {
                java.io.RandomAccessFile(file, "r").use { raf ->
                    val len = raf.length()
                    val header = ByteArray(12)
                    raf.readFully(header)
                    if (String(header, 0, 4, Charsets.US_ASCII) != "RIFF") return null
                    if (String(header, 8, 4, Charsets.US_ASCII) != "WAVE") return null

                    var channels = 2
                    var sampleRate = 44_100
                    var hasFmt = false
                    val chunkHdr = ByteArray(8)
                    var pos = 12L
                    while (pos + 8L <= len) {
                        raf.seek(pos)
                        raf.readFully(chunkHdr)
                        val chunkId = String(chunkHdr, 0, 4, Charsets.US_ASCII)
                        val chunkSize = (ByteBuffer.wrap(chunkHdr, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL)
                        val payloadStart = pos + 8L
                        if (payloadStart + chunkSize > len) break

                        if (chunkId == "fmt " && chunkSize >= 16L) {
                            val fmt = ByteArray(16)
                            raf.readFully(fmt)
                            val fmtBb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)
                            channels = fmtBb.getShort(2).toInt().coerceIn(1, 2)
                            sampleRate = fmtBb.getInt(4).coerceIn(8_000, 192_000)
                            hasFmt = true
                        } else if (chunkId == "data" && hasFmt && chunkSize in 2L..MAX_DIRECT_WAV_BYTES) {
                            val totalShorts = (chunkSize / 2L).toInt()
                            val raw = ShortArray(totalShorts)
                            val ioBuf = ByteArray(32 * 1024)
                            var shortsWritten = 0
                            var remaining = totalShorts * 2L
                            while (remaining > 0L) {
                                val toRead = minOf(ioBuf.size.toLong(), remaining).toInt()
                                val n = raf.read(ioBuf, 0, toRead)
                                if (n <= 1) break
                                val evenBytes = n - (n % 2)
                                val bb = ByteBuffer.wrap(ioBuf, 0, evenBytes).order(ByteOrder.LITTLE_ENDIAN)
                                val pairs = evenBytes / 2
                                for (i in 0 until pairs) {
                                    raw[shortsWritten++] = bb.getShort()
                                }
                                remaining -= evenBytes.toLong()
                            }
                            val effectiveRaw = if (shortsWritten == raw.size) raw else raw.copyOf(shortsWritten)
                            val stereo = if (channels == 1) {
                                ShortArray(effectiveRaw.size * 2).also { s ->
                                    for (i in effectiveRaw.indices) {
                                        s[i * 2] = effectiveRaw[i]
                                        s[i * 2 + 1] = effectiveRaw[i]
                                    }
                                }
                            } else {
                                effectiveRaw
                            }
                            return sampleRate to stereo
                        }
                        pos = payloadStart + chunkSize + (chunkSize % 2L)
                    }
                    null
                }
            }.getOrNull()
        }
    }
}
