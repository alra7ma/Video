package com.vidiohatak.videoeditor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.vidiohatak.core.AppResult
import com.vidiohatak.domain.FrameInterpolationTarget
import com.vidiohatak.domain.MotionTrackPath
import com.vidiohatak.domain.ParsedCubeLut
import com.vidiohatak.domain.PrivacyRegionTrack
import com.vidiohatak.domain.StabilizationAnalysisResult
import com.vidiohatak.domain.TextOverlayItem
import com.vidiohatak.domain.VideoEnhancementConfig
import com.vidiohatak.domain.VideoUpscaleTarget
import com.vidiohatak.domain.VisualIsolationConfig
import com.vidiohatak.domain.VisualIsolationMode
import com.vidiohatak.storage.StorageWorkspaceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(UnstableApi::class)
class VideoEnhancementLabExporter(
    private val context: Context,
    private val storageManager: StorageWorkspaceManager
) {
    private val frameInterpolator = FrameInterpolationProcessor(context, storageManager)

    suspend fun exportVideo(
        sourceUri: Uri,
        enhancementConfig: VideoEnhancementConfig,
        stabilization: StabilizationAnalysisResult?,
        parsedLut: ParsedCubeLut?,
        isolationConfig: VisualIsolationConfig,
        subjectTrackPath: MotionTrackPath?,
        privacyRegions: List<PrivacyRegionTrack>,
        trackedCallouts: List<MotionTrackPath>,
        onProgress: (Float) -> Unit = {}
    ): AppResult<File> = withContext(Dispatchers.Main) {
        val intermediateOut = storageManager.createExportFile("vlab", "mp4")
        var manualMaskBmp: Bitmap? = null
        var customBgBmp: Bitmap? = null
        var transformer: Transformer? = null

        try {
            val effects = mutableListOf<Effect>()

            val enhanceFx = VideoEnhancementGlEffect(enhancementConfig, stabilization, parsedLut)
            if (!enhanceFx.isNoOp(1280, 720)) {
                effects.add(enhanceFx)
            }

            if (isolationConfig.mode != VisualIsolationMode.NONE || isolationConfig.manualStrokes.isNotEmpty()) {
                manualMaskBmp = FrameInterpolationMath.buildManualMaskBitmap(
                    width = 360,
                    height = 360,
                    strokes = isolationConfig.manualStrokes,
                    defaultAlphaKeep = isolationConfig.mode != VisualIsolationMode.MANUAL_MASK
                )
                customBgBmp = isolationConfig.backgroundImageUri?.let { bgUriStr ->
                    withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(Uri.parse(bgUriStr))?.use {
                                BitmapFactory.decodeStream(it)
                            }
                        }.getOrNull()
                    }
                }
                effects.add(
                    VisualIsolationGlEffect(
                        config = isolationConfig,
                        manualMaskBitmap = manualMaskBmp,
                        customBgBitmap = customBgBmp,
                        subjectTrackPath = subjectTrackPath
                    )
                )
            }

            if (privacyRegions.isNotEmpty()) {
                effects.add(VisualPrivacyAndTrackGlEffect(privacyRegions))
            }

            // Optional tracked text callouts overlaid at average/seed positions
            val overlayItems = trackedCallouts.mapNotNull { path ->
                val text = path.attachOverlayText?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val kf = path.keyframes.firstOrNull() ?: return@mapNotNull null
                TextOverlayItem(
                    id = path.id,
                    text = text,
                    positionX = kf.centerX,
                    positionY = kf.centerY,
                    startMs = kf.timeMs,
                    endMs = path.keyframes.lastOrNull()?.timeMs?.coerceAtLeast(kf.timeMs + 1000L) ?: 60_000L
                )
            }
            if (overlayItems.isNotEmpty()) {
                StudioOverlayBuilder.buildOverlayEffectOrNull(
                    context = context,
                    canvasWidth = 1280,
                    canvasHeight = 720,
                    textOverlays = overlayItems,
                    watermark = com.vidiohatak.domain.WatermarkConfig(enabled = false)
                )?.let { effects.add(it) }
            }

            if (enhancementConfig.upscaleTarget != VideoUpscaleTarget.ORIGINAL) {
                effects.add(Presentation.createForHeight(enhancementConfig.upscaleTarget.maxHeightPx))
            }

            val edited = EditedMediaItem.Builder(MediaItem.fromUri(sourceUri))
                .setEffects(Effects(emptyList(), effects))
                .build()
            val seq = EditedMediaItemSequence.Builder(listOf(edited)).build()
            val composition = Composition.Builder(listOf(seq)).build()

            var finished = false
            var exportError: String? = null
            val created = Transformer.Builder(context)
                .setLooper(Looper.getMainLooper())
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        finished = true
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        finished = true
                        exportError = exportException.localizedMessage ?: "تعذر معالجة الفيديو"
                    }
                })
                .build()
            transformer = created
            created.start(composition, intermediateOut.absolutePath)
            val holder = ProgressHolder()
            val hasInterp = enhancementConfig.frameInterpolation != FrameInterpolationTarget.ORIGINAL
            val maxPhase1 = if (hasInterp) 0.55f else 0.99f

            while (!finished && isActive) {
                if (created.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(((holder.progress / 100f) * maxPhase1).coerceIn(0f, maxPhase1))
                }
                delay(140L)
            }

            if (!isActive && !finished) {
                runCatching { created.cancel() }
                runCatching { intermediateOut.delete() }
                return@withContext AppResult.Error("تم إلغاء معالجة الفيديو.")
            }

            exportError?.let { err ->
                runCatching { intermediateOut.delete() }
                return@withContext AppResult.Error(err)
            }

            if (hasInterp) {
                val interpResult = frameInterpolator.interpolateVideo(
                    sourceFile = intermediateOut,
                    targetMode = enhancementConfig.frameInterpolation,
                    outputPrefix = "vlab_interp",
                    onProgress = { p -> onProgress((0.55f + p * 0.45f).coerceIn(0.55f, 1f)) }
                )
                runCatching { intermediateOut.delete() }
                interpResult
            } else {
                onProgress(1f)
                AppResult.Success(intermediateOut)
            }
        } catch (ce: CancellationException) {
            runCatching { transformer?.cancel() }
            runCatching { intermediateOut.delete() }
            throw ce
        } catch (t: Throwable) {
            runCatching { transformer?.cancel() }
            runCatching { intermediateOut.delete() }
            AppResult.Error("فشلت معالجة الفيديو: ${t.localizedMessage ?: "خطأ"}", t)
        } finally {
            runCatching { manualMaskBmp?.takeUnless { it.isRecycled }?.recycle() }
            runCatching { customBgBmp?.takeUnless { it.isRecycled }?.recycle() }
        }
    }
}
