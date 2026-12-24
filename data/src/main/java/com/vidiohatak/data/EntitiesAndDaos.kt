package com.vidiohatak.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_links")
data class RecentLinkEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val mimeType: String,
    val mediaType: String,
    val contentLengthBytes: Long,
    val isDirectDownloadable: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "download_tasks")
data class DownloadTaskEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val fileName: String,
    val mimeType: String,
    val mediaType: String,
    val status: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val speedBytesPerSec: Long,
    val destinationPath: String?,
    val supportsRange: Boolean,
    val errorMessage: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val platform: String = "DIRECT_MEDIA",
    val thumbnailUrl: String? = null,
    val qualityLabel: String = "الأصل",
    val formatExt: String = "mp4",
    val priority: String = "NORMAL",
    val queueOrder: Int = 0,
    val averageSpeedBytesPerSec: Long = 0L,
    val etaSeconds: Long? = null,
    val retryCount: Int = 0,
    val maxRetries: Int = 3,
    val tempFilePath: String? = null,
    val audioTrackUrl: String? = null,
    val requiresMuxing: Boolean = false,
    val integrityVerified: Boolean = false,
    val checksumSha256: String? = null,
    val errorCode: String? = null
)

@Entity(tableName = "download_error_logs")
data class DownloadErrorLogEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val taskTitle: String,
    val url: String,
    val errorMessage: String,
    val httpCode: Int?,
    val retryAttempt: Int,
    val isPermanent: Boolean,
    val timestampMs: Long
)

@Entity(tableName = "studio_projects")
data class StudioProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val sourceUri: String?,
    val outputUri: String?,
    val notes: String,
    val metadataJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val status: String = "DRAFT"
)

@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val ruleType: String,
    val enabled: Boolean,
    val intervalHours: Int,
    val lastRunMs: Long?
)

@Entity(tableName = "app_notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val message: String,
    val category: String,
    val isRead: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val encrypted: Boolean,
    val sizeBytes: Long,
    val itemCount: Int,
    val createdAtMs: Long
)

@Entity(tableName = "smart_link_inbox")
data class SmartInboxEntity(
    @PrimaryKey val id: String,
    val url: String,
    val canonicalUrl: String,
    val title: String,
    val platform: String,
    val contentType: String,
    val source: String,
    val analysisStatus: String,
    val downloadStatus: String?,
    val isQueued: Boolean,
    val isDirectDownloadable: Boolean,
    val mimeType: String,
    val thumbnailUrl: String?,
    val restrictionReason: String?,
    val inspectionJson: String?,
    val receivedAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "media_metadata")
data class MediaMetadataEntity(
    @PrimaryKey val uriString: String,
    val categoryId: String,
    val isCategoryAutoSuggested: Boolean,
    val tagsJson: String,
    val notes: String,
    val isFavorite: Boolean,
    val watchLater: Boolean,
    val collectionName: String?,
    val folderName: String,
    val lastOpenedAtMs: Long?,
    val openCount: Int,
    val lastPositionMs: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bitrateBps: Int,
    val platformHint: String?,
    val qualityHint: String?,
    val fingerprintSha256: String?,
    val visualHashHex: String?,
    val codecSummary: String?,
    val indexedTranscriptText: String,
    val indexedScreenText: String,
    val subtitleText: String,
    val updatedAtMs: Long,
    val title: String = "",
    val sourceUrl: String? = null,
    val fileSizeBytes: Long = 0L,
    val formatExt: String = "",
    val createdAtMs: Long = 0L,
    val downloadedAtMs: Long? = null
)

@Entity(tableName = "media_categories")
data class MediaCategoryEntity(
    @PrimaryKey val id: String,
    val nameAr: String,
    val isDefault: Boolean,
    val createdAtMs: Long
)

@Entity(tableName = "media_bookmarks")
data class MediaBookmarkEntity(
    @PrimaryKey val id: String,
    val mediaUri: String,
    val label: String,
    val positionMs: Long,
    val createdAtMs: Long
)

@Entity(tableName = "local_playlists")
data class LocalPlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isAudioOnly: Boolean,
    val itemUrisJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "linked_folders")
data class LinkedFolderEntity(
    @PrimaryKey val treeUri: String,
    val displayName: String,
    val addedAtMs: Long
)

@Entity(tableName = "subtitles")
data class SubtitleEntity(
    @PrimaryKey val id: String,
    val videoId: String,
    val language: String,
    val fileUri: String,
    val format: String,
    val createdAtMs: Long
)

@Entity(tableName = "video_transcripts")
data class VideoTranscriptEntity(
    @PrimaryKey val id: String,
    val videoId: String,
    val language: String,
    val text: String,
    val timestampData: String,
    val updatedAtMs: Long
)

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAtMs: Long
)

@Entity(tableName = "operation_logs")
data class OperationLogEntity(
    @PrimaryKey val id: String,
    val timestampMs: Long,
    val operationType: String,
    val fileName: String,
    val settingsSummary: String,
    val resultStatus: String,
    val errorMessage: String?,
    val durationMs: Long,
    val bytesSaved: Long,
    val mediaWatchMs: Long
)

