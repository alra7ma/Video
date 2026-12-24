package com.vidiohatak.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentLinkDao {
    @Query("SELECT * FROM recent_links ORDER BY createdAtMs DESC LIMIT 50")
    fun observeAll(): Flow<List<RecentLinkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentLinkEntity)

    @Query("DELETE FROM recent_links WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recent_links")
    suspend fun clearAll()
}

@Dao
interface DownloadTaskDao {
    @Query("SELECT * FROM download_tasks ORDER BY queueOrder ASC, updatedAtMs DESC")
    fun observeAll(): Flow<List<DownloadTaskEntity>>

    @Query("SELECT * FROM download_tasks ORDER BY queueOrder ASC, updatedAtMs DESC")
    suspend fun getAllOnce(): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadTaskEntity?

    @Query("SELECT * FROM download_tasks WHERE url = :url AND qualityLabel = :qualityLabel AND status IN ('QUEUED', 'DOWNLOADING', 'PAUSED') LIMIT 1")
    suspend fun findActiveOrQueued(url: String, qualityLabel: String): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadTaskEntity)

    @Query("UPDATE download_tasks SET downloadedBytes = :downloaded, totalBytes = :total, speedBytesPerSec = :speed, status = :status, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun updateProgress(id: String, downloaded: Long, total: Long, speed: Long, status: String, updatedAt: Long)

    @Query("UPDATE download_tasks SET downloadedBytes = :downloaded, totalBytes = :total, speedBytesPerSec = :speed, averageSpeedBytesPerSec = :avgSpeed, etaSeconds = :etaSeconds, status = :status, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun updateDetailedProgress(
        id: String,
        downloaded: Long,
        total: Long,
        speed: Long,
        avgSpeed: Long,
        etaSeconds: Long?,
        status: String,
        updatedAt: Long
    )

    @Query("UPDATE download_tasks SET priority = :priority, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun updatePriority(id: String, priority: String, updatedAt: Long)

    @Query("UPDATE download_tasks SET queueOrder = :queueOrder, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun updateQueueOrder(id: String, queueOrder: Int, updatedAt: Long)

    @Query("UPDATE download_tasks SET status = :status, errorMessage = :errorMessage, speedBytesPerSec = 0, averageSpeedBytesPerSec = 0, etaSeconds = NULL, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun markFailed(id: String, status: String, errorMessage: String, updatedAt: Long)

    @Query("UPDATE download_tasks SET status = 'CANCELLED', speedBytesPerSec = 0, averageSpeedBytesPerSec = 0, etaSeconds = NULL, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun markCancelled(id: String, updatedAt: Long)

    @Query("UPDATE download_tasks SET status = :status, destinationPath = :path, totalBytes = :total, downloadedBytes = :total, speedBytesPerSec = 0, etaSeconds = 0, errorMessage = NULL, checksumSha256 = :checksum, integrityVerified = :verified, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun markCompletedWithIntegrity(
        id: String,
        status: String,
        path: String,
        total: Long,
        checksum: String?,
        verified: Boolean,
        updatedAt: Long
    )

    @Query("DELETE FROM download_tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM download_tasks WHERE status IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearHistory()
}

@Dao
interface DownloadErrorLogDao {
    @Query("SELECT * FROM download_error_logs ORDER BY timestampMs DESC LIMIT 150")
    fun observeAll(): Flow<List<DownloadErrorLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DownloadErrorLogEntity)

    @Query("DELETE FROM download_error_logs")
    suspend fun clearAll()
}

@Dao
interface StudioProjectDao {
    @Query("SELECT * FROM studio_projects ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<StudioProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StudioProjectEntity)

    @Query("DELETE FROM studio_projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface AutomationRuleDao {
    @Query("SELECT * FROM automation_rules ORDER BY id ASC")
    fun observeAll(): Flow<List<AutomationRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AutomationRuleEntity)

    @Query("UPDATE automation_rules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("UPDATE automation_rules SET lastRunMs = :timestampMs WHERE id = :id")
    suspend fun setLastRun(id: String, timestampMs: Long)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM app_notifications ORDER BY createdAtMs DESC LIMIT 100")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: NotificationEntity)

    @Query("UPDATE app_notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM app_notifications")
    suspend fun clearAll()
}

@Dao
interface BackupRecordDao {
    @Query("SELECT * FROM backup_records ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BackupRecordEntity)
}

@Dao
interface SmartInboxDao {
    @Query("SELECT * FROM smart_link_inbox ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<SmartInboxEntity>>

    @Query("SELECT * FROM smart_link_inbox")
    suspend fun getAllOnce(): List<SmartInboxEntity>

    @Query("SELECT * FROM smart_link_inbox WHERE canonicalUrl = :canonicalUrl LIMIT 1")
    suspend fun getByCanonicalUrl(canonicalUrl: String): SmartInboxEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SmartInboxEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SmartInboxEntity>)

    @Query("UPDATE smart_link_inbox SET isQueued = :queued, updatedAtMs = :updatedAt WHERE id = :id")
    suspend fun setQueued(id: String, queued: Boolean, updatedAt: Long)

    @Query("UPDATE smart_link_inbox SET downloadStatus = :status, updatedAtMs = :updatedAt WHERE canonicalUrl = :canonicalUrl")
    suspend fun updateDownloadStatusByCanonicalUrl(canonicalUrl: String, status: String?, updatedAt: Long)

    @Query("DELETE FROM smart_link_inbox WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM smart_link_inbox")
    suspend fun clearAll()
}

@Dao
interface MediaMetadataDao {
    @Query("SELECT * FROM media_metadata ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<MediaMetadataEntity>>

    @Query("SELECT * FROM media_metadata WHERE uriString = :uriString LIMIT 1")
    suspend fun getByUri(uriString: String): MediaMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<MediaMetadataEntity>)

    @Query("UPDATE media_metadata SET lastPositionMs = :positionMs, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END, updatedAtMs = :updatedAt WHERE uriString = :uriString")
    suspend fun updatePlaybackPosition(uriString: String, positionMs: Long, durationMs: Long, updatedAt: Long)

    @Query("UPDATE media_metadata SET lastOpenedAtMs = :openedAt, openCount = openCount + 1, updatedAtMs = :openedAt WHERE uriString = :uriString")
    suspend fun markOpened(uriString: String, openedAt: Long)

    @Query("UPDATE media_metadata SET isFavorite = :isFavorite, updatedAtMs = :updatedAt WHERE uriString = :uriString")
    suspend fun setFavorite(uriString: String, isFavorite: Boolean, updatedAt: Long)

    @Query("UPDATE media_metadata SET watchLater = :watchLater, updatedAtMs = :updatedAt WHERE uriString = :uriString")
    suspend fun setWatchLater(uriString: String, watchLater: Boolean, updatedAt: Long)

    @Query("DELETE FROM media_metadata WHERE uriString = :uriString")
    suspend fun deleteByUri(uriString: String)
}

@Dao
interface MediaCategoryDao {
    @Query("SELECT * FROM media_categories ORDER BY isDefault DESC, createdAtMs ASC")
    fun observeAll(): Flow<List<MediaCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<MediaCategoryEntity>)

    @Query("DELETE FROM media_categories WHERE id = :id AND isDefault = 0")
    suspend fun deleteCustomById(id: String)
}

@Dao
interface MediaBookmarkDao {
    @Query("SELECT * FROM media_bookmarks ORDER BY positionMs ASC")
    fun observeAll(): Flow<List<MediaBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaBookmarkEntity)

    @Query("DELETE FROM media_bookmarks WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface LocalPlaylistDao {
    @Query("SELECT * FROM local_playlists ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<LocalPlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalPlaylistEntity)

    @Query("DELETE FROM local_playlists WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface LinkedFolderDao {
    @Query("SELECT * FROM linked_folders ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<LinkedFolderEntity>>

    @Query("SELECT * FROM linked_folders ORDER BY addedAtMs DESC")
    suspend fun getAllOnce(): List<LinkedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LinkedFolderEntity)

    @Query("DELETE FROM linked_folders WHERE treeUri = :treeUri")
    suspend fun deleteByUri(treeUri: String)
}

@Dao
interface SubtitleDao {
    @Query("SELECT * FROM subtitles ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<SubtitleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SubtitleEntity)
}

@Dao
interface VideoTranscriptDao {
    @Query("SELECT * FROM video_transcripts ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<VideoTranscriptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: VideoTranscriptEntity)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TagEntity)
}

@Dao
interface OperationLogDao {
    @Query("SELECT * FROM operation_logs ORDER BY timestampMs DESC LIMIT 500")
    fun observeAll(): Flow<List<OperationLogEntity>>

    @Query("SELECT * FROM operation_logs ORDER BY timestampMs DESC")
    suspend fun getAllOnce(): List<OperationLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OperationLogEntity)

    @Query("DELETE FROM operation_logs")
    suspend fun clearAll()
}
