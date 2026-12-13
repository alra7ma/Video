package com.vidiohatak.projects

import com.vidiohatak.core.Formatters
import com.vidiohatak.domain.AppStatisticsSnapshot
import com.vidiohatak.domain.DownloadStatus
import com.vidiohatak.domain.EnrichedMediaItem
import com.vidiohatak.domain.LinkPlatform
import com.vidiohatak.domain.MediaType
import com.vidiohatak.domain.OperationLogRecord
import com.vidiohatak.domain.OperationLogRepository
import com.vidiohatak.domain.OperationLogType
import com.vidiohatak.domain.OperationResultStatus
import com.vidiohatak.domain.PlatformUsageStat
import com.vidiohatak.domain.StatsPeriodFilter
import com.vidiohatak.domain.StorageSummary
import com.vidiohatak.domain.StudioProject
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class OperationLogManager(
    private val repository: OperationLogRepository
) {
    val logs: Flow<List<OperationLogRecord>> = repository.logs

    suspend fun recordOperation(
        operationType: OperationLogType,
        fileName: String,
        settingsSummary: String,
        resultStatus: OperationResultStatus,
        errorMessage: String? = null,
        durationMs: Long = 0L,
        bytesSaved: Long = 0L,
        mediaWatchMs: Long = 0L
    ) {
        val cleanName = sanitizeFileNameOnly(fileName)
        val cleanSettings = sanitizeSensitiveText(settingsSummary)
        val cleanErr = errorMessage?.let { sanitizeSensitiveText(it) }
        repository.insertLog(
            OperationLogRecord(
                id = UUID.randomUUID().toString(),
                timestampMs = System.currentTimeMillis(),
                operationType = operationType,
                fileName = cleanName,
                settingsSummary = cleanSettings,
                resultStatus = resultStatus,
                errorMessage = cleanErr,
                durationMs = durationMs.coerceAtLeast(0L),
                bytesSaved = bytesSaved.coerceAtLeast(0L),
                mediaWatchMs = mediaWatchMs.coerceAtLeast(0L)
            )
        )
    }

    suspend fun clearLogs() {
        repository.clearAll()
    }

    fun buildSanitizedTechnicalReport(
        logs: List<OperationLogRecord>,
        stats: AppStatisticsSnapshot?,
        appVersionLabel: String,
        deviceLabel: String
    ): String = buildString {
        appendLine("=== التقرير التقني لتطبيق Vidiohatak ULTRA MAX – INFINITY ===")
        appendLine("الإصدار: $appVersionLabel")
        appendLine("بيئة الجهاز: ${sanitizeSensitiveText(deviceLabel)}")
        appendLine("ملاحظة الخصوصية: هذا التقرير مُنقّى تلقائياً ولا يحتوي على مسارات شخصية أو روابط خاصة أو بيانات خزنة.")
        appendLine()
        if (stats != null) {
            appendLine("--- الإحصاءات (${stats.period.labelAr}) ---")
            appendLine("الفيديوهات: ${stats.videosCount} | الصوتيات: ${stats.audiosCount} | الصور: ${stats.imagesCount}")
            appendLine("التنزيلات الناجحة: ${stats.successfulDownloads} | الفاشلة: ${stats.failedDownloads}")
            appendLine("متوسط سرعة التنزيل: ${Formatters.formatBytes(stats.averageDownloadSpeedBytesPerSec)}/ث")
            appendLine("المشروعات: ${stats.projectsCount} | المعالجات الناجحة: ${stats.processedVideosCount}")
            appendLine("الترجمات: ${stats.subtitlesCount} | مدة المشاهدة: ${Formatters.formatDurationMs(stats.totalWatchDurationMs)}")
            appendLine("المساحة الموفرة من الضغط: ${Formatters.formatBytes(stats.spaceSavedByCompressionBytes)}")
            appendLine()
        }
        appendLine("--- سجل العمليات (آخر ${logs.take(60).size} عملية) ---")
        if (logs.isEmpty()) {
            appendLine("لا توجد عمليات مسجلة بعد.")
        } else {
            logs.take(60).forEach { entry ->
                append("[${entry.timestampMs}] ")
                append("${entry.operationType.labelAr} | ${entry.resultStatus.labelAr} | ")
                append("ملف: ${sanitizeFileNameOnly(entry.fileName)} | ")
                append("إعدادات: ${sanitizeSensitiveText(entry.settingsSummary)}")
                if (entry.durationMs > 0L) append(" | زمن: ${entry.durationMs}ms")
                if (entry.bytesSaved > 0L) append(" | توفير: ${Formatters.formatBytes(entry.bytesSaved)}")
                entry.errorMessage?.takeIf { it.isNotBlank() }?.let { errMsg ->
                    append(" | خطأ: ${sanitizeSensitiveText(errMsg)}")
                }
                appendLine()
            }
        }
    }

    companion object {
        fun sanitizeFileNameOnly(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return "عنصر غير مسمى"
            if (trimmed.contains("private_vault", ignoreCase = true) || trimmed.endsWith(".vhvault", ignoreCase = true)) {
                return "[عنصر محمي]"
            }
            val afterSlash = trimmed.substringAfterLast('/').substringAfterLast('\\')
            val withoutQuery = afterSlash.substringBefore('?').substringBefore('#')
            return withoutQuery.take(80).ifBlank { "ملف" }
        }

        fun sanitizeSensitiveText(raw: String): String {
            return raw
                .replace(Regex("https?://\\S+"), "[رابط محجوب للخصوصية]")
                .replace(Regex("/(?:storage|sdcard|data|mnt|Users)/[^\\s,;|]+"), "[مسار محلي]")
                .replace(Regex("file://[^\\s,;|]+"), "[مسار محلي]")
                .replace(Regex("content://[^\\s,;|]+"), "[مورد نظام]")
                .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[بريد محجوب]")
                .trim()
        }
    }
}

object AppStatisticsCalculator {
    fun compute(
        period: StatsPeriodFilter,
        nowMs: Long = System.currentTimeMillis(),
        media: List<EnrichedMediaItem>,
        downloads: List<com.vidiohatak.domain.DownloadTask>,
        projects: List<StudioProject>,
        subtitlesCount: Int,
        storageSummary: StorageSummary?,
        operationLogs: List<OperationLogRecord>
    ): AppStatisticsSnapshot {
        val cutoff = period.windowMs?.let { nowMs - it } ?: Long.MIN_VALUE

        val filteredMedia = media.filter { it.media.dateAddedMs >= cutoff }
        val filteredDownloads = downloads.filter { it.updatedAtMs >= cutoff }
        val filteredProjects = projects.filter { it.updatedAtMs >= cutoff }
        val filteredLogs = operationLogs.filter { it.timestampMs >= cutoff }

        val videosCount = filteredMedia.count { it.media.mediaType == MediaType.VIDEO }
        val audiosCount = filteredMedia.count { it.media.mediaType == MediaType.AUDIO }
        val imagesCount = filteredMedia.count { it.media.mediaType == MediaType.IMAGE }

        val successfulDownloads = filteredDownloads.count { it.status == DownloadStatus.COMPLETED }
        val failedDownloads = filteredDownloads.count { it.status == DownloadStatus.FAILED }
        val speedSamples = filteredDownloads
            .filter { it.status == DownloadStatus.COMPLETED && it.averageSpeedBytesPerSec > 0L }
            .map { it.averageSpeedBytesPerSec }
        val avgSpeed = if (speedSamples.isEmpty()) 0L else speedSamples.sum() / speedSamples.size

        val platformCounts = mutableMapOf<LinkPlatform, Int>()
        filteredDownloads.forEach { task ->
            platformCounts[task.platform] = (platformCounts[task.platform] ?: 0) + 1
        }
        filteredMedia.forEach { item ->
            item.sourcePlatform?.let { p ->
                platformCounts[p] = (platformCounts[p] ?: 0) + 1
            }
        }
        val topPlatforms = platformCounts.entries
            .sortedByDescending { it.value }
            .map { PlatformUsageStat(it.key, it.value) }
            .take(5)

        val processingTypes = setOf(
            OperationLogType.VIDEO_EDIT,
            OperationLogType.PROXY_GENERATION,
            OperationLogType.AUDIO_EDIT,
            OperationLogType.PHOTO_EDIT
        )
        val processedFromLogs = filteredLogs.count {
            it.operationType in processingTypes && it.resultStatus == OperationResultStatus.SUCCESS
        }
        val processedFromMedia = filteredMedia.count { it.isProcessed }
        val processedCount = maxOf(processedFromLogs, processedFromMedia)

        val watchMsFromLogs = filteredLogs.sumOf { it.mediaWatchMs }
        val watchMsFallback = filteredMedia.sumOf { it.metadata.lastPositionMs }
        val totalWatchMs = if (watchMsFromLogs > 0L) watchMsFromLogs else watchMsFallback

        val subtitleLogsCount = filteredLogs.count {
            it.operationType == OperationLogType.SUBTITLE_TASK && it.resultStatus == OperationResultStatus.SUCCESS
        }
        val effectiveSubtitles = maxOf(
            if (period == StatsPeriodFilter.ALL) subtitlesCount else subtitleLogsCount,
            filteredMedia.count { it.metadata.subtitleText.isNotBlank() }
        )

        val spaceSaved = filteredLogs.sumOf { it.bytesSaved }
        val totalBytes = storageSummary?.totalDeviceBytes ?: 0L
        val usedBytes = storageSummary?.usedDeviceBytes ?: 0L
        val freeBytes = storageSummary?.freeDeviceBytes ?: 0L
        val appBytes = (storageSummary?.appDownloadsBytes ?: 0L) +
            (storageSummary?.appExportsBytes ?: 0L) +
            (storageSummary?.appCacheBytes ?: 0L)

        return AppStatisticsSnapshot(
            period = period,
            videosCount = videosCount,
            audiosCount = audiosCount,
            imagesCount = imagesCount,
            totalDeviceBytes = totalBytes,
            usedDeviceBytes = usedBytes,
            freeDeviceBytes = freeBytes,
            appWorkspaceBytes = appBytes,
            successfulDownloads = successfulDownloads,
            failedDownloads = failedDownloads,
            averageDownloadSpeedBytesPerSec = avgSpeed,
            topPlatforms = topPlatforms,
            projectsCount = filteredProjects.size,
            processedVideosCount = processedCount,
            totalWatchDurationMs = totalWatchMs,
            subtitlesCount = effectiveSubtitles,
            spaceSavedByCompressionBytes = spaceSaved
        )
    }
}
