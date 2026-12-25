package com.vidiohatak.downloader

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vidiohatak.domain.DownloadRepository
import com.vidiohatak.domain.DownloadSchedulerConfig
import com.vidiohatak.domain.PreferencesRepository
import com.vidiohatak.notifications.AppNotificationManager
import com.vidiohatak.platform.MediaStorePublisher
import com.vidiohatak.storage.StorageWorkspaceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

object DownloaderDependencies {
    lateinit var okHttpClient: OkHttpClient
    lateinit var downloadRepository: DownloadRepository
    lateinit var preferencesRepository: PreferencesRepository
    lateinit var storageManager: StorageWorkspaceManager
    lateinit var notificationManager: AppNotificationManager
    lateinit var downloadController: DownloadController
    var mediaStorePublisher: MediaStorePublisher? = null

    fun isInitialized(): Boolean =
        ::okHttpClient.isInitialized &&
            ::downloadRepository.isInitialized &&
            ::preferencesRepository.isInitialized &&
            ::storageManager.isInitialized &&
            ::notificationManager.isInitialized &&
            ::downloadController.isInitialized
}

class DownloadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (!DownloaderDependencies.isInitialized()) {
            return@withContext Result.failure()
        }
        val taskId = inputData.getString(KEY_TASK_ID) ?: return@withContext Result.failure()
        try {
            val config = runCatching {
                DownloaderDependencies.preferencesRepository.preferences.first().schedulerConfig
            }.getOrDefault(DownloadSchedulerConfig())

            val executor = DownloadTransferExecutor(
                okHttpClient = DownloaderDependencies.okHttpClient,
                downloadRepository = DownloaderDependencies.downloadRepository,
                availableFreeBytesProvider = { DownloaderDependencies.storageManager.getAvailableFreeBytes() }
            )

            val outcome = executor.execute(
                taskId = taskId,
                tempDir = DownloaderDependencies.storageManager.tempDir,
                schedulerConfig = config,
                isStoppedCheck = { isStopped }
            )

            when (outcome) {
                is TransferOutcome.Completed -> {
                    val completedTask = runCatching {
                        DownloaderDependencies.downloadRepository.getDownloadById(taskId)
                    }.getOrNull()
                    if (completedTask != null) {
                        try {
                            DownloaderDependencies.mediaStorePublisher?.publishFile(
                                sourceFile = outcome.destFile,
                                mediaType = completedTask.mediaType,
                                mimeType = completedTask.mimeType,
                                subFolderName = "Vidiohatak"
                            )
                        } catch (t: Throwable) {
                            com.vidiohatak.core.AppLogger.w("DownloadWorker", "Failed to publish completed download to MediaStore", t)
                        }
                    }
                    try {
                        DownloaderDependencies.notificationManager.postNotification(
                            title = "اكتمل التنزيل بنجاح",
                            message = "تم حفظ ${outcome.destFile.name} في Movies/Vidiohatak والتحقق من سلامته.",
                            channelId = AppNotificationManager.CHANNEL_DOWNLOADS,
                            category = "التنزيلات"
                        )
                    } catch (t: Throwable) {
                        com.vidiohatak.core.AppLogger.w("DownloadWorker", "Failed to post completion notification", t)
                    }
                    try {
                        DownloaderDependencies.downloadController.dispatchNextQueuedTasks()
                    } catch (t: Throwable) {
                        com.vidiohatak.core.AppLogger.w("DownloadWorker", "Failed to dispatch next queued download", t)
                    }
                    Result.success()
                }
                is TransferOutcome.RetryScheduled -> {
                    runCatching {
                        DownloaderDependencies.downloadController.scheduleRetryWorker(taskId, outcome.delaySeconds, config)
                    }
                    Result.success()
                }
                is TransferOutcome.Paused, TransferOutcome.Cancelled -> {
                    runCatching { DownloaderDependencies.downloadController.dispatchNextQueuedTasks() }
                    Result.success()
                }
                is TransferOutcome.Failed -> {
                    val taskTitle = runCatching {
                        DownloaderDependencies.downloadRepository.getDownloadById(taskId)?.title
                    }.getOrNull() ?: "مهمة تنزيل"
                    runCatching {
                        DownloaderDependencies.notificationManager.postNotification(
                            title = "تعذر إكمال التنزيل",
                            message = "$taskTitle: ${outcome.reason}",
                            channelId = AppNotificationManager.CHANNEL_DOWNLOADS,
                            category = "التنزيلات"
                        )
                    }
                    runCatching { DownloaderDependencies.downloadController.dispatchNextQueuedTasks() }
                    Result.failure()
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            com.vidiohatak.core.AppLogger.e("DownloadWorker", "Unexpected failure while executing download task", t)
            Result.failure()
        }
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
    }
}
