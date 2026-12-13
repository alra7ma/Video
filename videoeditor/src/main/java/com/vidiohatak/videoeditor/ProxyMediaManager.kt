package com.vidiohatak.videoeditor

import android.content.Context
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
import com.vidiohatak.storage.StorageWorkspaceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class ProxyMediaEntry(
    val originalUri: String,
    val proxyUri: String,
    val proxyFile: File,
    val targetHeight: Int,
    val createdAtMs: Long = System.currentTimeMillis()
)

@OptIn(UnstableApi::class)
class ProxyMediaManager(
    private val context: Context,
    private val storageManager: StorageWorkspaceManager
) {
    private val originalToProxy = ConcurrentHashMap<String, ProxyMediaEntry>()
    private val proxyToOriginal = ConcurrentHashMap<String, String>()

    val proxiesDir: File
        get() = File(storageManager.tempDir, "proxies").apply { mkdirs() }

    fun hasSufficientFreeSpace(minRequiredBytes: Long = 150L * 1024L * 1024L): Boolean {
        val avail = storageManager.getAvailableFreeBytes()
        return avail <= 0L || avail >= minRequiredBytes
    }

    fun getProxyEntry(originalUri: String): ProxyMediaEntry? {
        val existing = originalToProxy[originalUri] ?: return null
        return if (existing.proxyFile.exists() && existing.proxyFile.length() > 0L) existing else null
    }

    fun resolvePreviewUri(uri: String, proxyEditingEnabled: Boolean): String {
        if (!proxyEditingEnabled) return resolveOriginalUri(uri)
        val orig = resolveOriginalUri(uri)
        return getProxyEntry(orig)?.proxyUri ?: uri
    }

    fun resolveOriginalUri(uri: String): String {
        return proxyToOriginal[uri] ?: uri
    }

    fun registerProxyMapping(originalUri: String, proxyFile: File, targetHeight: Int = 540): ProxyMediaEntry {
        val proxyUri = Uri.fromFile(proxyFile).toString()
        val entry = ProxyMediaEntry(
            originalUri = originalUri,
            proxyUri = proxyUri,
            proxyFile = proxyFile,
            targetHeight = targetHeight
        )
        originalToProxy[originalUri] = entry
        proxyToOriginal[proxyUri] = originalUri
        return entry
    }

    suspend fun generateProxy(
        originalUriString: String,
        targetHeight: Int = 540,
        onProgress: (Float) -> Unit = {}
    ): AppResult<ProxyMediaEntry> {
        val cleanOrig = resolveOriginalUri(originalUriString)
        getProxyEntry(cleanOrig)?.let { cached ->
            onProgress(1f)
            return AppResult.Success(cached)
        }
        if (!hasSufficientFreeSpace(120L * 1024L * 1024L)) {
            return AppResult.Error("المساحة المتاحة غير كافية لتوليد نسخة بروكسي خفيفة بأمان.")
        }

        val safeHash = cleanOrig.hashCode().toUInt().toString(16)
        val outFile = File(proxiesDir, "proxy_${safeHash}_${targetHeight}p.mp4")

        return withContext(Dispatchers.Main) {
            var finished = false
            val holderResult = arrayOfNulls<AppResult<ProxyMediaEntry>>(1)
            var transformer: Transformer? = null
            try {
                val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(cleanOrig)))
                    .setEffects(
                        Effects(
                            emptyList(),
                            listOf<Effect>(Presentation.createForHeight(targetHeight.coerceIn(360, 720)))
                        )
                    )
                    .build()
                val composition = Composition.Builder(
                    listOf(EditedMediaItemSequence.Builder(listOf(item)).build())
                ).build()

                val created = Transformer.Builder(context)
                    .setLooper(Looper.getMainLooper())
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            finished = true
                            val entry = registerProxyMapping(cleanOrig, outFile, targetHeight)
                            holderResult[0] = AppResult.Success(entry)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            finished = true
                            runCatching { outFile.delete() }
                            holderResult[0] = AppResult.Error(
                                exportException.localizedMessage ?: "تعذر إنشاء نسخة البروكسي الخفيفة",
                                exportException
                            )
                        }
                    })
                    .build()
                transformer = created
                created.start(composition, outFile.absolutePath)
                val progressHolder = ProgressHolder()
                while (!finished && isActive) {
                    val state = created.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                    }
                    delay(120L)
                }
                if (!isActive && !finished) {
                    runCatching { created.cancel() }
                    runCatching { outFile.delete() }
                    return@withContext AppResult.Error("تم إلغاء توليد نسخة البروكسي.")
                }
                onProgress(1f)
                holderResult[0] ?: AppResult.Error("لم يكتمل توليد نسخة البروكسي")
            } catch (t: Throwable) {
                runCatching { transformer?.cancel() }
                runCatching { outFile.delete() }
                AppResult.Error("تعذر توليد نسخة البروكسي: ${t.localizedMessage ?: "خطأ"}", t)
            }
        }
    }

    suspend fun clearAllProxies(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        proxiesDir.listFiles()?.forEach { f ->
            freed += f.length()
            f.deleteRecursively()
        }
        originalToProxy.clear()
        proxyToOriginal.clear()
        freed
    }
}
