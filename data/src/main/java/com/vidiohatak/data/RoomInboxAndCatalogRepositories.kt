package com.vidiohatak.data

import com.vidiohatak.domain.DownloadStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomSmartLinkInboxRepository(
    private val dao: SmartInboxDao
) : com.vidiohatak.domain.SmartLinkInboxRepository {
    override val inboxItems: Flow<List<com.vidiohatak.domain.SmartInboxItem>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getByCanonicalUrl(canonicalUrl: String): com.vidiohatak.domain.SmartInboxItem? =
        dao.getByCanonicalUrl(canonicalUrl)?.toDomain()

    override suspend fun upsertItem(item: com.vidiohatak.domain.SmartInboxItem) {
        val existing = dao.getByCanonicalUrl(item.canonicalUrl)
        val merged = if (existing != null) {
            item.copy(
                id = existing.id,
                receivedAtMs = existing.receivedAtMs,
                isQueued = existing.isQueued || item.isQueued,
                downloadStatus = item.downloadStatus
                    ?: existing.downloadStatus?.let { runCatching { DownloadStatus.valueOf(it) }.getOrNull() }
            )
        } else {
            item
        }
        dao.upsert(merged.toEntity())
    }

    override suspend fun upsertAll(items: List<com.vidiohatak.domain.SmartInboxItem>): Int {
        if (items.isEmpty()) return 0
        val existingMap = dao.getAllOnce().associateBy { it.canonicalUrl }.toMutableMap()
        val toSave = mutableListOf<SmartInboxEntity>()
        var addedCount = 0
        for (item in items.distinctBy { it.canonicalUrl }) {
            val existing = existingMap[item.canonicalUrl]
            if (existing == null) {
                addedCount++
                val entity = item.toEntity()
                toSave.add(entity)
                existingMap[item.canonicalUrl] = entity
            } else {
                val entity = item.copy(
                    id = existing.id,
                    receivedAtMs = existing.receivedAtMs,
                    isQueued = existing.isQueued || item.isQueued,
                    title = if (item.title.isNotBlank() && item.title != item.url) item.title else existing.title
                ).toEntity()
                toSave.add(entity)
            }
        }
        dao.upsertAll(toSave)
        return addedCount
    }

    override suspend fun setQueued(id: String, queued: Boolean) {
        dao.setQueued(id, queued, System.currentTimeMillis())
    }

    override suspend fun updateDownloadStatus(canonicalUrl: String, status: DownloadStatus?) {
        dao.updateDownloadStatusByCanonicalUrl(canonicalUrl, status?.name, System.currentTimeMillis())
    }

    override suspend fun deleteItem(id: String) = dao.deleteById(id)

    override suspend fun clearAll() = dao.clearAll()

    override suspend fun deduplicate(): Int {
        val all = dao.getAllOnce().sortedByDescending { it.updatedAtMs }
        val seen = HashSet<String>()
        var removed = 0
        for (item in all) {
            if (!seen.add(item.canonicalUrl)) {
                dao.deleteById(item.id)
                removed++
            }
        }
        return removed
    }

    private fun SmartInboxEntity.toDomain() = com.vidiohatak.domain.SmartInboxItem(
        id = id,
        url = url,
        canonicalUrl = canonicalUrl,
        title = title,
        platform = runCatching { com.vidiohatak.domain.LinkPlatform.valueOf(platform) }
            .getOrDefault(com.vidiohatak.domain.LinkPlatform.WEB_GENERIC),
        contentType = runCatching { com.vidiohatak.domain.LinkContentType.valueOf(contentType) }
            .getOrDefault(com.vidiohatak.domain.LinkContentType.UNKNOWN),
        source = runCatching { com.vidiohatak.domain.LinkSource.valueOf(source) }
            .getOrDefault(com.vidiohatak.domain.LinkSource.MANUAL),
        analysisStatus = runCatching { com.vidiohatak.domain.InboxAnalysisStatus.valueOf(analysisStatus) }
            .getOrDefault(com.vidiohatak.domain.InboxAnalysisStatus.PENDING),
        downloadStatus = downloadStatus?.let { runCatching { DownloadStatus.valueOf(it) }.getOrNull() },
        isQueued = isQueued,
        isDirectDownloadable = isDirectDownloadable,
        mimeType = mimeType,
        thumbnailUrl = thumbnailUrl,
        restrictionReason = restrictionReason,
        inspectionJson = inspectionJson,
        receivedAtMs = receivedAtMs,
        updatedAtMs = updatedAtMs
    )

    private fun com.vidiohatak.domain.SmartInboxItem.toEntity() = SmartInboxEntity(
        id = id,
        url = url,
        canonicalUrl = canonicalUrl,
        title = title,
        platform = platform.name,
        contentType = contentType.name,
        source = source.name,
        analysisStatus = analysisStatus.name,
        downloadStatus = downloadStatus?.name,
        isQueued = isQueued,
        isDirectDownloadable = isDirectDownloadable,
        mimeType = mimeType,
        thumbnailUrl = thumbnailUrl,
        restrictionReason = restrictionReason,
        inspectionJson = inspectionJson,
        receivedAtMs = receivedAtMs,
        updatedAtMs = updatedAtMs
    )
}

class RoomOperationLogRepository(
    private val dao: OperationLogDao
) : com.vidiohatak.domain.OperationLogRepository {
    override val logs: Flow<List<com.vidiohatak.domain.OperationLogRecord>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAllOnce(): List<com.vidiohatak.domain.OperationLogRecord> =
        dao.getAllOnce().map { it.toDomain() }

    override suspend fun insertLog(record: com.vidiohatak.domain.OperationLogRecord) {
        dao.insert(
            OperationLogEntity(
                id = record.id,
                timestampMs = record.timestampMs,
                operationType = record.operationType.name,
                fileName = record.fileName,
                settingsSummary = record.settingsSummary,
                resultStatus = record.resultStatus.name,
                errorMessage = record.errorMessage,
                durationMs = record.durationMs,
                bytesSaved = record.bytesSaved,
                mediaWatchMs = record.mediaWatchMs
            )
        )
    }

    override suspend fun clearAll() = dao.clearAll()

    private fun OperationLogEntity.toDomain() = com.vidiohatak.domain.OperationLogRecord(
        id = id,
        timestampMs = timestampMs,
        operationType = runCatching { com.vidiohatak.domain.OperationLogType.valueOf(operationType) }
            .getOrDefault(com.vidiohatak.domain.OperationLogType.VIDEO_EDIT),
        fileName = fileName,
        settingsSummary = settingsSummary,
        resultStatus = runCatching { com.vidiohatak.domain.OperationResultStatus.valueOf(resultStatus) }
            .getOrDefault(com.vidiohatak.domain.OperationResultStatus.SUCCESS),
        errorMessage = errorMessage,
        durationMs = durationMs,
        bytesSaved = bytesSaved,
        mediaWatchMs = mediaWatchMs
    )
}

class RoomCatalogAssetRepository(
    private val subtitleDao: SubtitleDao,
    private val transcriptDao: VideoTranscriptDao,
    private val tagDao: TagDao
) : com.vidiohatak.domain.CatalogAssetRepository {
    override val subtitles: Flow<List<com.vidiohatak.domain.SubtitleRecord>> =
        subtitleDao.observeAll().map { list ->
            list.map {
                com.vidiohatak.domain.SubtitleRecord(
                    id = it.id,
                    videoId = it.videoId,
                    language = it.language,
                    fileUri = it.fileUri,
                    format = it.format,
                    createdAtMs = it.createdAtMs
                )
            }
        }

    override val transcripts: Flow<List<com.vidiohatak.domain.VideoTranscriptRecord>> =
        transcriptDao.observeAll().map { list ->
            list.map {
                com.vidiohatak.domain.VideoTranscriptRecord(
                    id = it.id,
                    videoId = it.videoId,
                    language = it.language,
                    text = it.text,
                    timestampData = it.timestampData,
                    updatedAtMs = it.updatedAtMs
                )
            }
        }

    override val tags: Flow<List<com.vidiohatak.domain.TagRecord>> =
        tagDao.observeAll().map { list ->
            list.map {
                com.vidiohatak.domain.TagRecord(
                    id = it.id,
                    name = it.name,
                    createdAtMs = it.createdAtMs
                )
            }
        }

    override suspend fun upsertSubtitle(record: com.vidiohatak.domain.SubtitleRecord) {
        subtitleDao.upsert(
            SubtitleEntity(
                id = record.id,
                videoId = record.videoId,
                language = record.language,
                fileUri = record.fileUri,
                format = record.format,
                createdAtMs = record.createdAtMs
            )
        )
    }

    override suspend fun upsertTranscript(record: com.vidiohatak.domain.VideoTranscriptRecord) {
        transcriptDao.upsert(
            VideoTranscriptEntity(
                id = record.id,
                videoId = record.videoId,
                language = record.language,
                text = record.text,
                timestampData = record.timestampData,
                updatedAtMs = record.updatedAtMs
            )
        )
    }

    override suspend fun upsertTag(tag: com.vidiohatak.domain.TagRecord) {
        tagDao.upsert(
            TagEntity(
                id = tag.id,
                name = tag.name,
                createdAtMs = tag.createdAtMs
            )
        )
    }
}
