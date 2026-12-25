package com.vidiohatak.projects

import android.content.Context
import android.net.Uri
import com.vidiohatak.core.AppResult
import com.vidiohatak.domain.StudioProject
import com.vidiohatak.storage.StorageWorkspaceManager
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal class ProjectBundlePackager(
    private val context: Context,
    private val storageManager: StorageWorkspaceManager
) {
    fun packageBundle(
        project: StudioProject,
        index: ProjectWorkspaceIndexDto
    ): AppResult<PackagedProjectOutcome> {
        val warnings = mutableListOf<String>()
        var included = 0
        val zipOutFile = storageManager.createExportFile("pkg_${project.name}", "zip")

        return try {
            val versions = index.versions.filter { it.projectId == project.id }
            val comments = index.comments.filter { it.projectId == project.id }
            val suggestions = index.suggestions.filter { it.projectId == project.id }
            val manifestJson = buildString {
                appendLine("{")
                appendLine("  \"projectId\": \"${project.id}\",")
                appendLine("  \"name\": \"${project.name.replace("\"", "\\\"")}\",")
                appendLine("  \"type\": \"${project.type.name}\",")
                appendLine("  \"notes\": \"${project.notes.replace("\"", "\\\"")}\",")
                appendLine("  \"versionsCount\": ${versions.size},")
                appendLine("  \"commentsCount\": ${comments.size},")
                appendLine("  \"suggestionsCount\": ${suggestions.size}")
                appendLine("}")
            }

            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipOutFile))).use { zip ->
                zip.putNextEntry(ZipEntry("project_manifest.json"))
                zip.write(manifestJson.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                if (project.metadataJson.isNotBlank()) {
                    zip.putNextEntry(ZipEntry("project_metadata.json"))
                    zip.write(project.metadataJson.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }

                val reviewText = buildString {
                    appendLine("تعليقات المراجعة (${comments.size}):")
                    comments.forEach { appendLine("- [${it.timestampMs}ms] ${it.author}: ${it.text}") }
                    appendLine("\nالاقتراحات (${suggestions.size}):")
                    suggestions.forEach { appendLine("- [${it.status}] ${it.author}: ${it.proposal}") }
                }
                zip.putNextEntry(ZipEntry("collaboration_review.txt"))
                zip.write(reviewText.toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                listOf("source" to project.sourceUri, "output" to project.outputUri).forEach { (role, uriStr) ->
                    if (uriStr.isNullOrBlank()) return@forEach
                    val copied = copyUriIntoZip(zip, role, uriStr)
                    if (copied) {
                        included++
                    } else {
                        warnings.add("تعذر تضمين ملف ($role): غير متاح أو مفقود")
                    }
                }
            }
            AppResult.Success(PackagedProjectOutcome(zipOutFile, included, warnings))
        } catch (t: Throwable) {
            runCatching { zipOutFile.delete() }
            AppResult.Error("تعذر تجميع حزمة المشروع: ${t.localizedMessage}", t)
        }
    }

    fun isAssetAccessible(uriStr: String?): Boolean {
        if (uriStr.isNullOrBlank()) return true
        val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return false
        if (uri.scheme.isNullOrBlank() || uri.scheme == "file") {
            val file = File(uri.path ?: uriStr)
            return file.exists() && file.length() > 0L
        }
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    private fun copyUriIntoZip(zip: ZipOutputStream, role: String, uriStr: String): Boolean {
        return runCatching {
            val uri = Uri.parse(uriStr)
            if (uri.scheme.isNullOrBlank() || uri.scheme == "file") {
                val file = File(uri.path ?: uriStr)
                if (!file.exists() || file.length() <= 0L) return false
                zip.putNextEntry(ZipEntry("assets/${role}_${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
                true
            } else {
                val ext = context.contentResolver.getType(uri)?.substringAfterLast('/')?.take(6) ?: "bin"
                context.contentResolver.openInputStream(uri)?.use { input ->
                    zip.putNextEntry(ZipEntry("assets/${role}_media.$ext"))
                    input.copyTo(zip)
                    zip.closeEntry()
                    true
                } ?: false
            }
        }.getOrDefault(false)
    }
}
