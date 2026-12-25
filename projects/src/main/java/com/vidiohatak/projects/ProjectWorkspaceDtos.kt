package com.vidiohatak.projects

import com.squareup.moshi.JsonClass
import com.vidiohatak.domain.ProjectLifecycleStatus
import java.io.File

@JsonClass(generateAdapter = false)
data class ProjectWorkspaceIndexDto(
    val metas: List<ProjectMetaDto> = emptyList(),
    val versions: List<ProjectVersionDto> = emptyList(),
    val comments: List<CollaborationCommentDto> = emptyList(),
    val suggestions: List<CollaborationSuggestionDto> = emptyList()
)

@JsonClass(generateAdapter = false)
data class ProjectMetaDto(
    val projectId: String,
    val status: String = ProjectLifecycleStatus.DRAFT.name,
    val categoryLabel: String = "عام",
    val isArchived: Boolean = false,
    val hasMissingAssets: Boolean = false,
    val sessionNotes: String = ""
)

@JsonClass(generateAdapter = false)
data class ProjectVersionDto(
    val id: String,
    val projectId: String,
    val versionTag: String,
    val summaryNotes: String,
    val sourceUri: String?,
    val outputUri: String?,
    val metadataJson: String,
    val createdAtMs: Long
)

@JsonClass(generateAdapter = false)
data class CollaborationCommentDto(
    val id: String,
    val projectId: String,
    val author: String,
    val timestampMs: Long,
    val text: String,
    val createdAtMs: Long
)

@JsonClass(generateAdapter = false)
data class CollaborationSuggestionDto(
    val id: String,
    val projectId: String,
    val author: String,
    val timestampMs: Long,
    val proposal: String,
    val status: String,
    val createdAtMs: Long
)

data class PackagedProjectOutcome(
    val zipFile: File,
    val includedFilesCount: Int,
    val warnings: List<String>
)
