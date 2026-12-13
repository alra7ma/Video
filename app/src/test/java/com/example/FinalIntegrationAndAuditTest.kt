package com.example

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import com.vidiohatak.core.AppResult
import com.vidiohatak.data.RoomCatalogAssetRepository
import com.vidiohatak.data.RoomOperationLogRepository
import com.vidiohatak.data.VidiohatakDatabase
import com.vidiohatak.domain.ClipboardMode
import com.vidiohatak.domain.DownloadPriority
import com.vidiohatak.domain.DownloadStatus
import com.vidiohatak.domain.DownloadTask
import com.vidiohatak.domain.EnrichedMediaItem
import com.vidiohatak.domain.LibraryScope
import com.vidiohatak.domain.LinkPlatform
import com.vidiohatak.domain.MediaItem
import com.vidiohatak.domain.MediaMetadataRecord
import com.vidiohatak.domain.MediaType
import com.vidiohatak.domain.OperationLogRecord
import com.vidiohatak.domain.OperationLogType
import com.vidiohatak.domain.OperationResultStatus
import com.vidiohatak.domain.ProjectType
import com.vidiohatak.domain.StatsPeriodFilter
import com.vidiohatak.domain.StorageSummary
import com.vidiohatak.domain.StudioProject
import com.vidiohatak.domain.SubtitleRecord
import com.vidiohatak.domain.TagRecord
import com.vidiohatak.domain.UserPreferences
import com.vidiohatak.domain.VideoTranscriptRecord
import com.vidiohatak.linkresolver.RealLinkResolver
import com.vidiohatak.network.AppUpdateChecker
import com.vidiohatak.network.OkHttpClientProvider
import com.vidiohatak.platform.StorageStatsHelper
import com.vidiohatak.projects.AppStatisticsCalculator
import com.vidiohatak.projects.OperationLogManager
import com.vidiohatak.storage.StorageWorkspaceManager
import com.vidiohatak.videoeditor.ProxyMediaManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinalIntegrationAndAuditTest {

    @Test
    fun roomMigration_fromVersion1ToVersion5_preservesExistingDataAndEnablesNewTables() {
        runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val dbName = "migration_v1_to_v5_${System.nanoTime()}.db"
        val dbFile = ctx.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create legacy v1 schema matching exact Room v1 columns and seed rows
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL(
            """
            CREATE TABLE `recent_links` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `url` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `mimeType` TEXT NOT NULL,
                `mediaType` TEXT NOT NULL,
                `contentLengthBytes` INTEGER NOT NULL,
                `isDirectDownloadable` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE `download_tasks` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `url` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `fileName` TEXT NOT NULL,
                `mimeType` TEXT NOT NULL,
                `mediaType` TEXT NOT NULL,
                `status` TEXT NOT NULL,
                `totalBytes` INTEGER NOT NULL,
                `downloadedBytes` INTEGER NOT NULL,
                `speedBytesPerSec` INTEGER NOT NULL,
                `destinationPath` TEXT,
                `supportsRange` INTEGER NOT NULL,
                `errorMessage` TEXT,
                `createdAtMs` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE `studio_projects` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `name` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `sourceUri` TEXT,
                `outputUri` TEXT,
                `notes` TEXT NOT NULL,
                `metadataJson` TEXT NOT NULL,
                `createdAtMs` INTEGER NOT NULL,
                `updatedAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE `automation_rules` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `title` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `ruleType` TEXT NOT NULL,
                `enabled` INTEGER NOT NULL,
                `intervalHours` INTEGER NOT NULL,
                `lastRunMs` INTEGER
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE `app_notifications` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `title` TEXT NOT NULL,
                `message` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `isRead` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE `backup_records` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `fileName` TEXT NOT NULL,
                `encrypted` INTEGER NOT NULL,
                `sizeBytes` INTEGER NOT NULL,
                `itemCount` INTEGER NOT NULL,
                `createdAtMs` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            "INSERT INTO `recent_links` VALUES ('lnk-1','https://example.com/a.mp4','Old Clip','video/mp4','VIDEO',1024,1,1000)"
        )
        sqlite.execSQL(
            "INSERT INTO `download_tasks` VALUES ('dl-1','https://example.com/a.mp4','Saved DL','a.mp4','video/mp4','VIDEO','COMPLETED',1024,1024,0,'/tmp/a.mp4',1,NULL,1000,2000)"
        )
        sqlite.execSQL(
            "INSERT INTO `studio_projects` VALUES ('prj-1','Legacy Edit','VIDEO','content://src','content://out','keep me','{}',1000,3000)"
        )
        sqlite.version = 1
        sqlite.close()

        val roomDb = Room.databaseBuilder(ctx, VidiohatakDatabase::class.java, dbName)
            .addMigrations(*VidiohatakDatabase.allMigrations())
            .allowMainThreadQueries()
            .build()

        try {
            val links = roomDb.recentLinkDao().observeAll().first()
            val tasks = roomDb.downloadTaskDao().getAllOnce()
            val projects = roomDb.studioProjectDao().observeAll().first()

            assertEquals(1, links.size)
            assertEquals("Old Clip", links.first().title)
            assertEquals(1, tasks.size)
            assertEquals("Saved DL", tasks.first().title)
            assertEquals(1, projects.size)
            assertEquals("Legacy Edit", projects.first().name)
            assertEquals("DRAFT", projects.first().status)

            val catalogRepo = RoomCatalogAssetRepository(
                roomDb.subtitleDao(),
                roomDb.videoTranscriptDao(),
                roomDb.tagDao()
            )
            catalogRepo.upsertSubtitle(
                SubtitleRecord("sub-1", "vid-1", "ar", "file:///sub.srt", "SRT")
            )
            catalogRepo.upsertTranscript(
                VideoTranscriptRecord("tr-1", "vid-1", "ar", "مرحبا بكم", "0-1500")
            )
            catalogRepo.upsertTag(TagRecord("tag-1", "تعليمي"))

            assertEquals(1, catalogRepo.subtitles.first().size)
            assertEquals(1, catalogRepo.transcripts.first().size)
            assertEquals(1, catalogRepo.tags.first().size)
        } finally {
            roomDb.close()
            dbFile.delete()
        }
        Unit
    }
    }

    @Test
    fun proxyMediaManager_resolvesPreviewVsOriginalAndPreservesOriginalsOnCleanup() {
        runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val storage = StorageWorkspaceManager(ctx, StorageStatsHelper(ctx))
        val proxyManager = ProxyMediaManager(ctx, storage)

        val originalFile = File(ctx.cacheDir, "original_4k_master_${System.nanoTime()}.mp4").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        val origUri = Uri.fromFile(originalFile).toString()

        val proxyFile = File(proxyManager.proxiesDir, "proxy_540p_${System.nanoTime()}.mp4").apply {
            writeBytes(byteArrayOf(5, 6))
        }

        val entry = proxyManager.registerProxyMapping(origUri, proxyFile, targetHeight = 540)
        assertEquals(entry.proxyUri, proxyManager.resolvePreviewUri(origUri, proxyEditingEnabled = true))
        assertEquals(origUri, proxyManager.resolvePreviewUri(origUri, proxyEditingEnabled = false))
        assertEquals(origUri, proxyManager.resolveOriginalUri(entry.proxyUri))

        val freed = proxyManager.clearAllProxies()
        assertTrue(freed >= 2L)
        assertTrue("Original user source file must remain untouched", originalFile.exists())
        originalFile.delete()
        Unit
    }
    }

    @Test
    fun operationLogAndTechnicalReport_sanitizesPathsUrlsEmailsAndVaultEntries() {
        runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(ctx, VidiohatakDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = RoomOperationLogRepository(db.operationLogDao())
            val manager = OperationLogManager(repo)

            manager.recordOperation(
                operationType = OperationLogType.VIDEO_EDIT,
                fileName = "/storage/emulated/0/Movies/secret_clip.mp4",
                settingsSummary = "url=https://user.site/watch?token=abc123 email=owner@example.com dir=/storage/emulated/0/Private",
                resultStatus = OperationResultStatus.SUCCESS,
                errorMessage = "debug content://media/external/video/42",
                bytesSaved = 4_096L,
                mediaWatchMs = 30_000L
            )
            manager.recordOperation(
                operationType = OperationLogType.BACKUP_RESTORE,
                fileName = "private_vault_secret_123.vhvault",
                settingsSummary = "vault entry",
                resultStatus = OperationResultStatus.SUCCESS
            )

            val savedLogs = manager.logs.first()
            assertEquals(2, savedLogs.size)
            val report = manager.buildSanitizedTechnicalReport(
                logs = savedLogs,
                stats = null,
                appVersionLabel = "1.0.1 (1)",
                deviceLabel = "Pixel Test"
            )

            assertFalse(report.contains("token=abc123"))
            assertFalse(report.contains("owner@example.com"))
            assertFalse(report.contains("/storage/emulated/0"))
            assertFalse(report.contains("private_vault_secret_123.vhvault"))
            assertTrue(report.contains("[رابط محجوب للخصوصية]"))
            assertTrue(report.contains("[بريد محجوب]"))
            assertTrue(report.contains("[مسار محلي]"))
            assertTrue(report.contains("[عنصر محمي]"))
        } finally {
            db.close()
        }
        Unit
    }
    }

    @Test
    fun statisticsCalculator_filtersByDailyWeeklyMonthlyAndComputesRealMetrics() {
        val now = 1_750_000_000_000L
        val oneHourAgo = now - 3_600_000L
        val threeDaysAgo = now - 3L * 86_400_000L
        val twentyDaysAgo = now - 20L * 86_400_000L

        fun media(id: String, type: MediaType, addedAt: Long, processed: Boolean = false) = EnrichedMediaItem(
            media = MediaItem(
                id = id,
                title = id,
                uriString = "file:///$id",
                mediaType = type,
                mimeType = "video/mp4",
                sizeBytes = 1000L,
                durationMs = 12_000L,
                dateAddedMs = addedAt
            ),
            metadata = MediaMetadataRecord("file:///$id"),
            categoryName = "عام",
            scope = LibraryScope.VIDEOS,
            isProcessed = processed
        )

        val mediaList = listOf(
            media("v1", MediaType.VIDEO, oneHourAgo, processed = true),
            media("a1", MediaType.AUDIO, threeDaysAgo),
            media("i1", MediaType.IMAGE, twentyDaysAgo)
        )
        val downloads = listOf(
            DownloadTask(
                id = "d1",
                url = "https://a.com/1.mp4",
                title = "d1",
                fileName = "1.mp4",
                mimeType = "video/mp4",
                mediaType = MediaType.VIDEO,
                status = DownloadStatus.COMPLETED,
                totalBytes = 1000L,
                downloadedBytes = 1000L,
                platform = LinkPlatform.YOUTUBE,
                priority = DownloadPriority.NORMAL,
                averageSpeedBytesPerSec = 500_000L,
                createdAtMs = oneHourAgo,
                updatedAtMs = oneHourAgo
            ),
            DownloadTask(
                id = "d2",
                url = "https://b.com/2.mp4",
                title = "d2",
                fileName = "2.mp4",
                mimeType = "video/mp4",
                mediaType = MediaType.VIDEO,
                status = DownloadStatus.FAILED,
                totalBytes = 1000L,
                downloadedBytes = 0L,
                platform = LinkPlatform.YOUTUBE,
                priority = DownloadPriority.NORMAL,
                createdAtMs = threeDaysAgo,
                updatedAtMs = threeDaysAgo
            )
        )
        val projects = listOf(
            StudioProject("p1", "P1", ProjectType.VIDEO, null, null, "", "{}", oneHourAgo, oneHourAgo),
            StudioProject("p2", "P2", ProjectType.AUDIO, null, null, "", "{}", twentyDaysAgo, twentyDaysAgo)
        )
        val logs = listOf(
            OperationLogRecord("l1", oneHourAgo, OperationLogType.STORAGE_CLEANUP, "tmp", "", OperationResultStatus.SUCCESS, bytesSaved = 2048L, mediaWatchMs = 15_000L),
            OperationLogRecord("l2", threeDaysAgo, OperationLogType.PLAYBACK, "v1", "", OperationResultStatus.SUCCESS, mediaWatchMs = 45_000L)
        )
        val storage = StorageSummary(
            totalDeviceBytes = 10_000L,
            freeDeviceBytes = 6_000L,
            appDownloadsBytes = 1_000L,
            appExportsBytes = 500L,
            appCacheBytes = 250L
        )

        val daily = AppStatisticsCalculator.compute(
            StatsPeriodFilter.DAILY, now, mediaList, downloads, projects, subtitlesCount = 3, storageSummary = storage, operationLogs = logs
        )
        assertEquals(1, daily.videosCount)
        assertEquals(0, daily.audiosCount)
        assertEquals(1, daily.successfulDownloads)
        assertEquals(0, daily.failedDownloads)
        assertEquals(500_000L, daily.averageDownloadSpeedBytesPerSec)
        assertEquals(1, daily.projectsCount)
        assertEquals(15_000L, daily.totalWatchDurationMs)
        assertEquals(2048L, daily.spaceSavedByCompressionBytes)

        val weekly = AppStatisticsCalculator.compute(
            StatsPeriodFilter.WEEKLY, now, mediaList, downloads, projects, subtitlesCount = 3, storageSummary = storage, operationLogs = logs
        )
        assertEquals(1, weekly.audiosCount)
        assertEquals(1, weekly.failedDownloads)
        assertEquals(60_000L, weekly.totalWatchDurationMs)

        val all = AppStatisticsCalculator.compute(
            StatsPeriodFilter.ALL, now, mediaList, downloads, projects, subtitlesCount = 3, storageSummary = storage, operationLogs = logs
        )
        assertEquals(1, all.imagesCount)
        assertEquals(2, all.projectsCount)
        assertEquals(3, all.subtitlesCount)
        assertEquals(LinkPlatform.YOUTUBE, all.topPlatforms.first().platform)
    }

    @Test
    fun updateChecker_rejectsInsecureHttpAndParsesGitHubReleaseJsonCorrectly() {
        runBlocking {
        val checker = AppUpdateChecker(OkHttpClientProvider.sharedClient)
        val httpRes = checker.checkForUpdates("http://example.com/release.json", "1.0.1")
        assertTrue(httpRes is AppResult.Error)

        val parsed = AppUpdateChecker.parseReleaseJson(
            sourceUrl = AppUpdateChecker.DEFAULT_GITHUB_RELEASES_API,
            rawJson = """
                {
                  "tag_name": "v1.0.5",
                  "name": "Vidiohatak v1.0.5",
                  "body": "إصلاحات وتحسينات استقرار",
                  "html_url": "https://github.com/vidiohatak/vidiohatak-android/releases/tag/v1.0.5"
                }
            """.trimIndent(),
            currentVersionName = "1.0.1"
        )
        assertTrue(parsed.isUpdateAvailable)
        assertEquals("v1.0.5", parsed.latestTag)
        assertEquals(0, AppUpdateChecker.compareVersions("v1.0.1", "1.0.1"))
        assertTrue(AppUpdateChecker.compareVersions("v1.0.5", "1.0.1") > 0)
        Unit
    }
    }

    @Test
    fun securityPrivacyAndIdentity_hasZeroBroadStoragePermissionsAndSafeDefaults() {
        runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        assertEquals("com.aistudio.vidiohatak.vkmxra", ctx.packageName)

        val appInfo = ctx.packageManager.getApplicationInfo(ctx.packageName, 0)
        assertTrue((appInfo.flags and ApplicationInfo.FLAG_SUPPORTS_RTL) != 0)

        val pkgInfo = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS)
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(perms.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertFalse(perms.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
        assertFalse(perms.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(perms.contains("android.permission.READ_MEDIA_VIDEO"))
        assertFalse(perms.contains("android.permission.MANAGE_EXTERNAL_STORAGE"))

        val defaults = UserPreferences()
        assertEquals(ClipboardMode.DETECT_WITH_CONFIRM, defaults.clipboardMode)
        assertFalse(defaults.autoDownloadConsentGranted)

        // Crash resilience on invalid link syntax
        val resolver = RealLinkResolver(OkHttpClientProvider.sharedClient)
        val invalidReport = resolver.inspectUrl("not a valid url :::")
        assertFalse(invalidReport.isValidSyntax)
        assertFalse(invalidReport.isDirectDownloadable)
        assertNotNull(AppUpdateChecker.currentReleaseNotes(1, "1.0.1"))
        Unit
    }
    }
}
