package com.vidiohatak.audioeditor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import com.vidiohatak.core.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AudioPcmPreviewPlayer(
    private val context: Context? = null
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )
    private var playJob: Job? = null
    private var activeTrack: AudioTrack? = null
    private var focusRequest: Any? = null
    private var noisyReceiver: BroadcastReceiver? = null

    private val audioManager: AudioManager? =
        context?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> stop()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { activeTrack?.setVolume(0.25f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { activeTrack?.setVolume(1.0f) }
            }
        }
    }

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    val playbackProgress: StateFlow<Float> = _playbackProgress.asStateFlow()

    private fun requestFocusAndNoisyReceiver(): Boolean {
        val am = audioManager ?: return true
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(focusChangeListener)
                .build()
            focusRequest = req
            am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                focusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        val appCtx = context?.applicationContext
        if (granted && appCtx != null && noisyReceiver == null) {
            val rx = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                        stop()
                    }
                }
            }
            noisyReceiver = rx
            runCatching {
                appCtx.registerReceiver(rx, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            }
        }
        return granted
    }

    private fun abandonFocusAndNoisyReceiver() {
        noisyReceiver?.let { rx ->
            runCatching { context?.applicationContext?.unregisterReceiver(rx) }
            noisyReceiver = null
        }
        val am = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (focusRequest as? AudioFocusRequest)?.let { req ->
                runCatching { am.abandonAudioFocusRequest(req) }
            }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(focusChangeListener) }
        }
    }

    fun playStereoPcm(stereoPcm: ShortArray, sampleRate: Int, startFraction: Float = 0f) {
        stop()
        if (stereoPcm.isEmpty()) return
        if (!requestFocusAndNoisyReceiver()) return
        val safeRate = sampleRate.coerceIn(8_000, 192_000)

        playJob = scope.launch {
            var track: AudioTrack? = null
            try {
                val minBufBytes = AudioTrack.getMinBufferSize(
                    safeRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(8192)

                val created = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(safeRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (created.state != AudioTrack.STATE_INITIALIZED) {
                    runCatching { created.release() }
                    return@launch
                }

                track = created
                activeTrack = created
                _isPlaying.value = true
                created.play()
                val totalShorts = stereoPcm.size
                var offset = ((startFraction.coerceIn(0f, 0.99f) * (totalShorts / 2)).toInt()) * 2
                val chunkShorts = (minBufBytes / 2).and(1.inv()).coerceAtLeast(1024)

                while (isActive && offset < totalShorts) {
                    val toWrite = minOf(chunkShorts, totalShorts - offset)
                    val written = created.write(stereoPcm, offset, toWrite)
                    if (written <= 0) break
                    offset += written
                    _playbackProgress.value = (offset.toFloat() / totalShorts.toFloat()).coerceIn(0f, 1f)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.w("AudioPcmPreviewPlayer", "تعذر تشغيل معاينة الصوت PCM", e)
            } finally {
                _isPlaying.value = false
                runCatching { track?.pause() }
                runCatching { track?.flush() }
                runCatching { track?.release() }
                if (activeTrack === track) activeTrack = null
                abandonFocusAndNoisyReceiver()
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        val t = activeTrack
        activeTrack = null
        _isPlaying.value = false
        _playbackProgress.value = 0f
        if (t != null) {
            runCatching { t.pause() }
            runCatching { t.flush() }
            runCatching { t.release() }
        }
        abandonFocusAndNoisyReceiver()
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
