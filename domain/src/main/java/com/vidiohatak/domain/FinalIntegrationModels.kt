package com.vidiohatak.domain

import kotlinx.coroutines.flow.Flow

data class SubtitleRecord(
    val id: String,
    val videoId: String,
    val language: String,
    val fileUri: String,
    val format: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class VideoTranscriptRecord(
    val id: String,
    val videoId: String,
    val language: String,
    val text: String,
    val timestampData: String,
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class TagRecord(
    val id: String,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class OperationLogType(val labelAr: String) {
    LINK_ANALYSIS("تحليل رابط"),
    DOWNLOAD("تنزيل"),
    VIDEO_EDIT("تحرير فيديو"),
    PROXY_GENERATION("توليد نسخة بروكسي"),
    AUDIO_EDIT("معالجة صوت"),
    AUDIO_SEPARATION("فصل الصوت"),
    PHOTO_EDIT("تعديل صورة"),
    AI_TASK("ذكاء اصطناعي"),
    SUBTITLE_TASK("ترجمة وتفريغ"),
    CAMERA_CAPTURE("تصوير وتسجيل"),
    BACKUP_RESTORE("نسخ احتياطي"),
    STORAGE_CLEANUP("تنظيف التخزين"),
    PLAYBACK("تشغيل ومشاهدة")
}

enum class OperationResultStatus(val labelAr: String) {
    SUCCESS("ناجحة"),
    FAILED("فاشلة"),
    CANCELLED("ملغاة")
}

data class OperationLogRecord(
    val id: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val operationType: OperationLogType,
    val fileName: String,
    val settingsSummary: String,
    val resultStatus: OperationResultStatus,
    val errorMessage: String? = null,
    val durationMs: Long = 0L,
    val bytesSaved: Long = 0L,
    val mediaWatchMs: Long = 0L
)

enum class StatsPeriodFilter(val labelAr: String, val windowMs: Long?) {
    DAILY("اليوم", 24L * 3600L * 1000L),
    WEEKLY("هذا الأسبوع", 7L * 24L * 3600L * 1000L),
    MONTHLY("هذا الشهر", 30L * 24L * 3600L * 1000L),
    ALL("الكل", null)
}

data class PlatformUsageStat(
    val platform: LinkPlatform,
    val count: Int
)

data class AppStatisticsSnapshot(
    val period: StatsPeriodFilter,
    val videosCount: Int,
    val audiosCount: Int,
    val imagesCount: Int,
    val totalDeviceBytes: Long,
    val usedDeviceBytes: Long,
    val freeDeviceBytes: Long,
    val appWorkspaceBytes: Long,
    val successfulDownloads: Int,
    val failedDownloads: Int,
    val averageDownloadSpeedBytesPerSec: Long,
    val topPlatforms: List<PlatformUsageStat>,
    val projectsCount: Int,
    val processedVideosCount: Int,
    val totalWatchDurationMs: Long,
    val subtitlesCount: Int,
    val spaceSavedByCompressionBytes: Long
)

data class AppReleaseNotes(
    val versionCode: Int,
    val versionName: String,
    val releaseDate: String,
    val changes: List<String>,
    val bugFixes: List<String>,
    val newFeatures: List<String>,
    val knownIssues: List<String>
)

data class UpdateCheckResult(
    val sourceUrl: String,
    val checkedAtMs: Long,
    val latestTag: String,
    val latestName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val isUpdateAvailable: Boolean,
    val statusMessageAr: String
)

interface OperationLogRepository {
    val logs: Flow<List<OperationLogRecord>>
    suspend fun getAllOnce(): List<OperationLogRecord>
    suspend fun insertLog(record: OperationLogRecord)
    suspend fun clearAll()
}

interface CatalogAssetRepository {
    val subtitles: Flow<List<SubtitleRecord>>
    val transcripts: Flow<List<VideoTranscriptRecord>>
    val tags: Flow<List<TagRecord>>
    suspend fun upsertSubtitle(record: SubtitleRecord)
    suspend fun upsertTranscript(record: VideoTranscriptRecord)
    suspend fun upsertTag(tag: TagRecord)
    suspend fun deleteSubtitle(id: String)
    suspend fun deleteTag(id: String)
}
