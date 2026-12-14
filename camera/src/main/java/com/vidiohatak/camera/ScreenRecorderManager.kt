package com.vidiohatak.camera

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.vidiohatak.core.AppLogger
import com.vidiohatak.core.AppResult
import com.vidiohatak.domain.ScreenRecordAudioSource
import com.vidiohatak.domain.ScreenRecordResolution
import com.vidiohatak.domain.ScreenRecordStatus
import com.vidiohatak.domain.ScreenRecorderConfig
import com.vidiohatak.storage.StorageWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Official Android MediaProjection screen recorder supporting:
 * - Official user-consented screen capture prompt
 * - Resolution & FPS selection matched to display & encoder capabilities
 * - Pause & Resume (API 24+ MediaRecorder + paused PCM loop)
 * - Microphone, Internal Playback Audio (Android 10+ AudioPlaybackCapture), or both mixed
 * - Respects OS protected windows (FLAG_SECURE) & app opt-outs without circumvention
 */
class ScreenRecorderManager(
    private val context: Context,
    private val storageManager: StorageWorkspaceManager
) {
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var videoOnlyFile: File? = null
    private var pcmMixFile: File? = null
    private var finalOutputFile: File? = null

    private var internalAudioRecord: AudioRecord? = null
    private var micAudioRecord: AudioRecord? = null
    private var audioCaptureThread: Thread? = null

    @Volatile
    private var isCapturing = false

    @Volatile
    private var isPaused = false

    @Volatile
    private var currentStatus = ScreenRecordStatus.IDLE

    private var currentConfig = ScreenRecorderConfig()

    fun createCaptureApprovalIntent(): Intent {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        return mgr.createScreenCaptureIntent()
    }

    fun getStatus(): ScreenRecordStatus = currentStatus

    fun resolveSupportedAudioSources(): List<ScreenRecordAudioSource> = buildList {
        add(ScreenRecordAudioSource.NONE)
        add(ScreenRecordAudioSource.MICROPHONE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(ScreenRecordAudioSource.INTERNAL_SYSTEM)
            add(ScreenRecordAudioSource.MIC_AND_INTERNAL)
        }
    }

    fun probeSupportedFps(): List<Int> {
        val candidates = listOf(24, 30, 60)
        val encoders = try {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .filter { it.isEncoder && it.supportedTypes.any { t -> t.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) } }
        } catch (t: Throwable) {
            AppLogger.w("ScreenRecorderManager", "Failed to enumerate AVC encoders", t)
            emptyList()
        }
        if (encoders.isEmpty()) return listOf(24, 30)
        return candidates.filter { fps ->
            fps <= 30 || encoders.any { info ->
                try {
                    info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
                        .videoCapabilities?.areSizeAndRateSupported(1280, 720, fps.toDouble()) == true
                } catch (t: Throwable) {
                    AppLogger.w("ScreenRecorderManager", "Failed querying encoder FPS capability for ${info.name}", t)
                    false
                }
            }
        }.ifEmpty { listOf(24, 30) }
    }

    fun computeTargetDisplaySize(resolution: ScreenRecordResolution): Triple<Int, Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val rawW: Int
        val rawH: Int
        val densityDpi: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            rawW = bounds.width().coerceAtLeast(360)
            rawH = bounds.height().coerceAtLeast(640)
            densityDpi = context.resources.configuration.densityDpi
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            rawW = dm.widthPixels.coerceAtLeast(360)
            rawH = dm.heightPixels.coerceAtLeast(640)
            densityDpi = dm.densityDpi
        }
        val targetShort = resolution.maxShortSidePx
        if (targetShort <= 0 || min(rawW, rawH) <= targetShort) {
            return Triple(even(rawW), even(rawH), densityDpi)
        }
        val scale = targetShort.toFloat() / min(rawW, rawH).toFloat()
        return Triple(
            even((rawW * scale).roundToInt().coerceAtLeast(360)),
            even((rawH * scale).roundToInt().coerceAtLeast(360)),
            densityDpi
        )
    }

    fun startWithProjectionResult(
        resultCode: Int,
        resultData: Intent,
        config: ScreenRecorderConfig,
        onStarted: () -> Unit,
        onError: (String) -> Unit,
        onSystemProjectionStopped: () -> Unit
    ) {
        if (resultCode != Activity.RESULT_OK) {
            onError("لم يوافق المستخدم على صلاحية تسجيل الشاشة.")
            return
        }
        if (isCapturing) {
            onError("تسجيل الشاشة قيد التشغيل بالفعل.")
            return
        }
        currentConfig = config
        val hasMicPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if ((config.audioSource.requiresMic || config.audioSource.requiresAndroid10) && !hasMicPerm) {
            onError("مطلوب إذن الميكروفون لتسجيل الصوت أثناء تسجيل الشاشة.")
            return
        }

        val includeMicFgs = config.audioSource.requiresMic && hasMicPerm
        ScreenRecordForegroundService.onForegroundReady = {
            ScreenRecordForegroundService.onForegroundReady = null
            beginProjectionSession(resultData, config, onStarted, onError, onSystemProjectionStopped)
        }
        val fgsIntent = Intent(context, ScreenRecordForegroundService::class.java).apply {
            action = ScreenRecordForegroundService.ACTION_START
            putExtra(ScreenRecordForegroundService.EXTRA_INCLUDE_MIC_FGS, includeMicFgs)
        }
        try {
            ContextCompat.startForegroundService(context, fgsIntent)
        } catch (t: Throwable) {
            ScreenRecordForegroundService.onForegroundReady = null
            onError("تعذر بدء خدمة تسجيل الشاشة في المقدمة: ${t.localizedMessage ?: "خطأ في النظام"}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun beginProjectionSession(
        resultData: Intent,
        config: ScreenRecorderConfig,
        onStarted: () -> Unit,
        onError: (String) -> Unit,
        onSystemProjectionStopped: () -> Unit
    ) {
        try {
            val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mgr.getMediaProjection(Activity.RESULT_OK, resultData)
            if (projection == null) {
                stopForegroundService()
                onError("تعذر الحصول على جلسة MediaProjection من النظام.")
                return
            }
            mediaProjection = projection
            projection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    if (isCapturing) {
                        onSystemProjectionStopped()
                    }
                }
            }, Handler(Looper.getMainLooper()))

            val (w, h, dpi) = computeTargetDisplaySize(config.resolution)
            val usePlaybackCapture = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                (config.audioSource == ScreenRecordAudioSource.INTERNAL_SYSTEM ||
                    config.audioSource == ScreenRecordAudioSource.MIC_AND_INTERNAL)

            val outputTarget = if (usePlaybackCapture) {
                File(storageManager.tempDir, "screen_vid_${System.currentTimeMillis()}.mp4").also {
                    videoOnlyFile = it
                    finalOutputFile = storageManager.createExportFile("screen_rec", "mp4")
                }
            } else {
                storageManager.createExportFile("screen_rec", "mp4").also {
                    videoOnlyFile = null
                    finalOutputFile = it
                }
            }

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            val recordMicNatively = !usePlaybackCapture && config.audioSource == ScreenRecordAudioSource.MICROPHONE
            recorder.apply {
                if (recordMicNatively) {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                }
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(outputTarget.absolutePath)
                setVideoSize(w, h)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoEncodingBitRate(config.resolution.bitrateBps)
                setVideoFrameRate(config.fps.coerceIn(15, 60))
                if (recordMicNatively) {
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioEncodingBitRate(128_000)
                    setAudioSamplingRate(44_100)
                }
                prepare()
            }

            val vd = projection.createVirtualDisplay(
                "VidiohatakScreenRecorder",
                w,
                h,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null
            )

            mediaRecorder = recorder
            virtualDisplay = vd
            isPaused = false
            isCapturing = true
            currentStatus = ScreenRecordStatus.RECORDING
            recorder.start()

            if (usePlaybackCapture) {
                startInternalAndOptionalMicPcmCapture(projection, includeMic = config.audioSource.requiresMic)
            }
            onStarted()
        } catch (t: Throwable) {
            cleanupResources()
            stopForegroundService()
            onError("فشل بدء تسجيل الشاشة: ${t.localizedMessage ?: "خطأ"}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun startInternalAndOptionalMicPcmCapture(
        projection: MediaProjection,
        includeMic: Boolean
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val sampleRate = 44_100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val playbackConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        val audioFormat = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val sysRec = AudioRecord.Builder()
            .setAudioFormat(audioFormat)
            .setBufferSizeInBytes(minBuf * 2)
            .setAudioPlaybackCaptureConfig(playbackConfig)
            .build()

        if (sysRec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { sysRec.release() }
            AppLogger.e("ScreenRecorderManager", "System playback AudioRecord failed to initialize (state=${sysRec.state})")
            throw IllegalStateException("تعذر تهيئة مسجل صوت النظام الداخلي.")
        }

        val micRec = if (includeMic) {
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(minBuf * 2)
                .build()
        } else null

        if (micRec != null && micRec.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { sysRec.release() }
            runCatching { micRec.release() }
            AppLogger.e("ScreenRecorderManager", "Microphone AudioRecord failed to initialize (state=${micRec.state})")
            throw IllegalStateException("تعذر تهيئة مسجل الميكروفون.")
        }

        val pcmOut = File(storageManager.tempDir, "screen_audio_${System.currentTimeMillis()}.pcm")
        pcmMixFile = pcmOut
        internalAudioRecord = sysRec
        micAudioRecord = micRec

        sysRec.startRecording()
        micRec?.startRecording()

        audioCaptureThread = Thread {
            val sysBuf = ShortArray(minBuf / 2)
            val micBuf = ShortArray(minBuf / 2)
            val mixedBytes = ByteArray(minBuf)
            try {
                FileOutputStream(pcmOut).use { fos ->
                    while (isCapturing) {
                        if (isPaused) {
                            Thread.sleep(40)
                            continue
                        }
                        val sRead = sysRec.read(sysBuf, 0, sysBuf.size)
                        val mRead = micRec?.read(micBuf, 0, micBuf.size) ?: 0
                        val count = if (micRec != null) maxOf(sRead, mRead).coerceAtLeast(0) else sRead.coerceAtLeast(0)
                        if (count <= 0) continue
                        for (i in 0 until count) {
                            val sVal = if (i < sRead) sysBuf[i].toInt() else 0
                            val mVal = if (micRec != null && i < mRead) micBuf[i].toInt() else 0
                            val sum = (sVal + mVal).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                            mixedBytes[i * 2] = (sum.toInt() and 0xFF).toByte()
                            mixedBytes[i * 2 + 1] = ((sum.toInt() shr 8) and 0xFF).toByte()
                        }
                        fos.write(mixedBytes, 0, count * 2)
                    }
                }
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            } catch (t: Throwable) {
                AppLogger.e("ScreenRecorderManager", "Audio mix capture thread failed", t)
            }
        }.apply {
            name = "ScreenAudioMixThread"
            start()
        }
    }

    fun pauseRecording(): Boolean {
        if (!isCapturing || isPaused) return false
        return try {
            mediaRecorder?.pause()
            isPaused = true
            currentStatus = ScreenRecordStatus.PAUSED
            true
        } catch (t: Throwable) {
            AppLogger.w("ScreenRecorderManager", "Failed to pause screen recording", t)
            false
        }
    }

    fun resumeRecording(): Boolean {
        if (!isCapturing || !isPaused) return false
        return try {
            mediaRecorder?.resume()
            isPaused = false
            currentStatus = ScreenRecordStatus.RECORDING
            true
        } catch (t: Throwable) {
            AppLogger.w("ScreenRecorderManager", "Failed to resume screen recording", t)
            false
        }
    }

    suspend fun stopAndSaveRecording(): AppResult<File> = withContext(Dispatchers.IO) {
        if (!isCapturing && mediaRecorder == null) {
            return@withContext AppResult.Error("لا يوجد تسجيل شاشة نشط.")
        }
        currentStatus = ScreenRecordStatus.FINALIZING
        isCapturing = false
        isPaused = false

        try {
            runCatching { audioCaptureThread?.join(1500) }
            runCatching { internalAudioRecord?.stop() }
            runCatching { internalAudioRecord?.release() }
            runCatching { micAudioRecord?.stop() }
            runCatching { micAudioRecord?.release() }
            internalAudioRecord = null
            micAudioRecord = null
            audioCaptureThread = null

            runCatching { mediaRecorder?.stop() }
            runCatching { mediaRecorder?.release() }
            mediaRecorder = null
            runCatching { virtualDisplay?.release() }
            virtualDisplay = null
            runCatching { mediaProjection?.stop() }
            mediaProjection = null
            stopForegroundService()

            val finalFile = finalOutputFile
            val rawVideoFile = videoOnlyFile
            val rawPcm = pcmMixFile

            if (rawVideoFile != null && finalFile != null && rawPcm != null && rawPcm.exists() && rawPcm.length() > 1024L) {
                muxVideoWithPcmAudioToAacMp4(rawVideoFile, rawPcm, finalFile)
                runCatching { rawVideoFile.delete() }
                runCatching { rawPcm.delete() }
            } else if (rawVideoFile != null && finalFile != null && rawVideoFile.exists()) {
                rawVideoFile.copyTo(finalFile, overwrite = true)
                runCatching { rawVideoFile.delete() }
                runCatching { rawPcm?.delete() }
            }

            currentStatus = ScreenRecordStatus.IDLE
            if (finalFile != null && finalFile.exists() && finalFile.length() > 0L) {
                AppResult.Success(finalFile)
            } else {
                AppResult.Error("لم ينتج ملف فيديو صالح عن تسجيل الشاشة.")
            }
        } catch (t: Throwable) {
            cleanupResources()
            stopForegroundService()
            currentStatus = ScreenRecordStatus.IDLE
            AppResult.Error("حدث خطأ أثناء إنهاء وحفظ تسجيل الشاشة: ${t.localizedMessage ?: "خطأ"}", t)
        }
    }

    private fun muxVideoWithPcmAudioToAacMp4(
        videoFile: File,
        pcmFile: File,
        outFile: File
    ) {
        val sampleRate = 44_100
        val extractor = MediaExtractor()
        val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var aacCodec: MediaCodec? = null
        val aacTempFile = File(storageManager.tempDir, "aac_frames_${System.currentTimeMillis()}.bin")
        try {
            extractor.setDataSource(videoFile.absolutePath)
            var srcVideoTrack = -1
            var videoFmt: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    srcVideoTrack = i
                    videoFmt = fmt
                    break
                }
            }
            if (srcVideoTrack < 0 || videoFmt == null) {
                videoFile.copyTo(outFile, overwrite = true)
                return
            }

            val audioFmt = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1).apply {
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            aacCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            val dstVideoTrack = muxer.addTrack(videoFmt)
            var dstAudioTrack = -1
            var muxerStarted = false

            // Stream PCM -> AAC frames directly into a temp binary file to keep heap bounded
            var eosSent = false
            var eosOut = false
            val bufInfo = MediaCodec.BufferInfo()
            var encodedAudioFormat: MediaFormat = audioFmt
            var presentationUs = 0L
            var encodedFrameCount = 0
            var scratchIn = ByteArray(16_384)
            var scratchOut = ByteArray(16_384)

            BufferedInputStream(FileInputStream(pcmFile), 64 * 1024).use { pcmIn ->
                DataOutputStream(BufferedOutputStream(FileOutputStream(aacTempFile), 64 * 1024)).use { aacOut ->
                    while (!eosOut) {
                        if (!eosSent) {
                            val inIdx = aacCodec.dequeueInputBuffer(5_000)
                            if (inIdx >= 0) {
                                val inBuf = aacCodec.getInputBuffer(inIdx)
                                if (inBuf != null) {
                                    inBuf.clear()
                                    val cap = inBuf.remaining().coerceAtLeast(1)
                                    if (scratchIn.size < cap) scratchIn = ByteArray(cap)
                                    val readCount = pcmIn.read(scratchIn, 0, cap)
                                    if (readCount <= 0) {
                                        aacCodec.queueInputBuffer(
                                            inIdx,
                                            0,
                                            0,
                                            presentationUs,
                                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                        )
                                        eosSent = true
                                    } else {
                                        val aligned = readCount - (readCount % 2)
                                        if (aligned > 0) {
                                            inBuf.put(scratchIn, 0, aligned)
                                            val samplesCount = aligned / 2L
                                            aacCodec.queueInputBuffer(inIdx, 0, aligned, presentationUs, 0)
                                            presentationUs += (samplesCount * 1_000_000L) / sampleRate
                                        } else {
                                            aacCodec.queueInputBuffer(inIdx, 0, 0, presentationUs, 0)
                                        }
                                    }
                                }
                            }
                        }
                        val outIdx = aacCodec.dequeueOutputBuffer(bufInfo, 5_000)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                encodedAudioFormat = aacCodec.outputFormat
                            }
                            outIdx >= 0 -> {
                                val outBuf = aacCodec.getOutputBuffer(outIdx)
                                if (outBuf != null && (bufInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufInfo.size > 0) {
                                    outBuf.position(bufInfo.offset)
                                    outBuf.limit(bufInfo.offset + bufInfo.size)
                                    if (scratchOut.size < bufInfo.size) scratchOut = ByteArray(bufInfo.size)
                                    outBuf.get(scratchOut, 0, bufInfo.size)
                                    aacOut.writeInt(bufInfo.size)
                                    aacOut.writeLong(bufInfo.presentationTimeUs)
                                    aacOut.writeInt(bufInfo.flags)
                                    aacOut.write(scratchOut, 0, bufInfo.size)
                                    encodedFrameCount++
                                }
                                if ((bufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) eosOut = true
                                aacCodec.releaseOutputBuffer(outIdx, false)
                            }
                        }
                    }
                    aacOut.flush()
                }
            }

            dstAudioTrack = muxer.addTrack(encodedAudioFormat)
            muxer.start()
            muxerStarted = true

            // Copy video samples
            extractor.selectTrack(srcVideoTrack)
            val vBuf = ByteBuffer.allocate(512 * 1024).order(ByteOrder.nativeOrder())
            val vInfo = MediaCodec.BufferInfo()
            while (true) {
                vInfo.offset = 0
                vInfo.size = extractor.readSampleData(vBuf, 0)
                if (vInfo.size < 0) break
                vInfo.presentationTimeUs = extractor.sampleTime
                vInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(dstVideoTrack, vBuf, vInfo)
                extractor.advance()
            }

            // Stream AAC samples back from disk
            if (encodedFrameCount > 0 && aacTempFile.exists()) {
                DataInputStream(BufferedInputStream(FileInputStream(aacTempFile), 64 * 1024)).use { aacIn ->
                    var aReadBuf = ByteArray(16_384)
                    val aInfo = MediaCodec.BufferInfo()
                    repeat(encodedFrameCount) {
                        val size = aacIn.readInt()
                        val ptsUs = aacIn.readLong()
                        val flags = aacIn.readInt()
                        if (size <= 0 || size > 4 * 1024 * 1024) return@repeat
                        if (aReadBuf.size < size) aReadBuf = ByteArray(size)
                        aacIn.readFully(aReadBuf, 0, size)
                        aInfo.set(0, size, ptsUs, flags)
                        muxer.writeSampleData(dstAudioTrack, ByteBuffer.wrap(aReadBuf, 0, size), aInfo)
                    }
                }
            }
            if (!muxerStarted) muxer.start()
        } finally {
            runCatching { aacTempFile.delete() }
            runCatching { aacCodec?.stop() }
            runCatching { aacCodec?.release() }
            runCatching { extractor.release() }
            runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    private fun stopForegroundService() {
        ScreenRecordForegroundService.onForegroundReady = null
        val stopIntent = Intent(context, ScreenRecordForegroundService::class.java).apply {
            action = ScreenRecordForegroundService.ACTION_STOP
        }
        try {
            context.startService(stopIntent)
        } catch (t: Throwable) {
            AppLogger.w("ScreenRecorderManager", "Failed to stop ScreenRecordForegroundService", t)
        }
    }

    fun release() {
        cleanupResources()
        stopForegroundService()
        currentStatus = ScreenRecordStatus.IDLE
    }

    private fun cleanupResources() {
        isCapturing = false
        isPaused = false
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        runCatching { internalAudioRecord?.release() }
        internalAudioRecord = null
        runCatching { micAudioRecord?.release() }
        micAudioRecord = null
    }

    private fun even(v: Int): Int = if (v % 2 == 0) v else v + 1
}
