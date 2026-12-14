package com.example

import com.sun.net.httpserver.HttpServer
import com.vidiohatak.core.AppResult
import com.vidiohatak.domain.DownloadErrorLogEntry
import com.vidiohatak.domain.DownloadPriority
import com.vidiohatak.domain.DownloadRepository
import com.vidiohatak.domain.DownloadSchedulerConfig
import com.vidiohatak.domain.DownloadStatus
import com.vidiohatak.domain.DownloadTask
import com.vidiohatak.domain.MediaType
import com.vidiohatak.downloader.DownloadTransferExecutor
import com.vidiohatak.downloader.TransferOutcome
import com.vidiohatak.linkresolver.LinkSecurityValidator
import com.vidiohatak.network.LanTransferServerManager
import com.vidiohatak.platform.ShareIntentParser
import com.vidiohatak.security.KeystoreCryptoManager
import com.vidiohatak.security.PrivateVaultManager
import com.vidiohatak.security.VaultUnlockOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityAndReleaseHardeningTest {

    @Test
    fun privateVault_corruptedMetadataFailsClosed_andBruteForcePinLocksOut(): Unit = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val crypto = KeystoreCryptoManager(app)
        val vault = PrivateVaultManager(app, crypto)
        // Ensure clean slate before starting
        vault.vaultDir.deleteRecursively()
        val freshVault = PrivateVaultManager(app, crypto)

        try {
            assertTrue(freshVault.setPin("7391") is AppResult.Success)
            freshVault.lockNow()

            // Brute-force lockout after 5 wrong PIN attempts
            repeat(4) {
                val res = freshVault.verifyAndUnlockDetailed("0000")
                assertTrue("Expected InvalidPin on attempt ${it + 1}, got $res", res is VaultUnlockOutcome.InvalidPin)
            }
            val fifth = freshVault.verifyAndUnlockDetailed("0000")
            assertTrue("Expected LockedOut on 5th failure, got $fifth", fifth is VaultUnlockOutcome.LockedOut)

            // Even correct PIN must be rejected during lockout
            val blockedEvenRightPin = freshVault.verifyAndUnlockDetailed("7391")
            assertTrue(blockedEvenRightPin is VaultUnlockOutcome.LockedOut)

            // Corrupt vault_index.vhmeta and ensure new instance fails closed without wiping
            val metaFile = File(freshVault.vaultDir, "vault_index.vhmeta")
            assertTrue(metaFile.exists())
            metaFile.writeText("CORRUPT_HEADER:garbled_payload")

            val reloaded = PrivateVaultManager(app, crypto)
            assertTrue(reloaded.isMetadataCorrupted())
            assertFalse(reloaded.status.value.isUnlocked)
            val outcome = reloaded.verifyAndUnlockDetailed("7391")
            assertTrue("Expected Corrupted outcome, got $outcome", outcome is VaultUnlockOutcome.Corrupted)
        } finally {
            freshVault.vaultDir.deleteRecursively()
        }
    }

    @Test
    fun cryptoManager_decryptFileTamperedCiphertext_leavesNoPlaintextOutput() {
        val app = RuntimeEnvironment.getApplication()
        val crypto = KeystoreCryptoManager(app)
        val tmpDir = Files.createTempDirectory("vh_crypto_test").toFile()
        try {
            val plain = File(tmpDir, "secret.bin").apply {
                writeBytes("TOP_SECRET_MEDIA_BYTES_12345".toByteArray(Charsets.UTF_8))
            }
            val enc = File(tmpDir, "secret.vhvault")
            val dec = File(tmpDir, "tampered_out.bin")

            crypto.encryptFile(plain, enc)
            assertTrue(enc.exists() && enc.length() > 24L)

            // Flip last byte (AES-GCM authentication tag)
            val bytes = enc.readBytes()
            bytes[bytes.lastIndex] = (bytes[bytes.lastIndex].toInt() xor 0xFF).toByte()
            enc.writeBytes(bytes)

            val decryptResult = runCatching { crypto.decryptFile(enc, dec) }
            assertTrue("Tampered ciphertext must fail authentication", decryptResult.isFailure)
            assertFalse("No partial/plaintext output file may remain", dec.exists())
        } finally {
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun lanTransferServer_enforcesSessionTokenLoopbackApproval_andSafeUploadNames() {
        val tmpDir = Files.createTempDirectory("vh_lan_test").toFile()
        val manager = LanTransferServerManager { tmpDir }
        try {
            assertTrue(manager.startSession())
            val state = manager.sessionState.value
            val port = state.port
            val sessionUrl = state.serverUrl!!
            val token = sessionUrl.substringAfter("token=")
            assertTrue(port > 0 && token.isNotBlank())

            val client = OkHttpClient()

            // 1. Missing token -> 401
            client.newCall(Request.Builder().url("http://127.0.0.1:$port/").build()).execute().use { resp ->
                assertEquals(401, resp.code)
            }

            // 2. Valid token but unapproved client (even loopback!) -> 403
            client.newCall(Request.Builder().url("http://127.0.0.1:$port/?token=$token").build()).execute().use { resp ->
                assertEquals(403, resp.code)
            }

            // 3. Approve loopback client -> 200 OK with HttpOnly session cookie and no token in HTML links
            manager.approveClient("127.0.0.1")
            client.newCall(Request.Builder().url("http://127.0.0.1:$port/?token=$token").build()).execute().use { resp ->
                assertEquals(200, resp.code)
                val setCookie = resp.header("Set-Cookie").orEmpty()
                assertTrue(setCookie.contains("vh_lan="))
                assertTrue(setCookie.contains("HttpOnly"))
                assertTrue(setCookie.contains("SameSite=Strict"))
                val html = resp.body?.string().orEmpty()
                assertFalse("Portal HTML must not embed ?token= query links", html.contains("?token="))
            }

            // 4. Query-only token on /upload must be rejected with 401
            val payload = "safe_payload".toByteArray().toRequestBody("application/octet-stream".toMediaType())
            val rejectedUploadReq = Request.Builder()
                .url("http://127.0.0.1:$port/upload?token=$token&name=rejected.txt")
                .post(payload)
                .build()
            client.newCall(rejectedUploadReq).execute().use { resp ->
                assertEquals(401, resp.code)
            }

            // 5. Header token /upload works and path traversal upload name is sanitized strictly inside tmpDir
            val uploadReq = Request.Builder()
                .url("http://127.0.0.1:$port/upload?name=..%2F..%2Fevil.txt")
                .header("X-Vidiohatak-Token", token)
                .post(payload)
                .build()
            client.newCall(uploadReq).execute().use { resp ->
                assertEquals(200, resp.code)
            }
            val savedFiles = tmpDir.listFiles().orEmpty()
            assertEquals(1, savedFiles.size)
            assertEquals(tmpDir.canonicalPath, savedFiles.first().parentFile?.canonicalPath)
            assertFalse(savedFiles.first().name.contains(".."))
        } finally {
            manager.release()
            tmpDir.deleteRecursively()
        }
    }

    @Test
    fun shareIntentParser_filtersNonHttpSchemes() {
        val extracted = ShareIntentParser.extractUrlsFromRawText(
            "file:///etc/passwd javascript:alert(1) https://example.com/watch?v=1 http://media.example.org/clip.mp4"
        )
        assertEquals(
            listOf("https://example.com/watch?v=1", "http://media.example.org/clip.mp4"),
            extracted
        )
    }

    @Test
    fun privateVault_cachesHideNotificationDetails_withoutSyncFileIo(): Unit = runBlocking {
        val app = RuntimeEnvironment.getApplication()
        val crypto = KeystoreCryptoManager(app)
        val vault = PrivateVaultManager(app, crypto)
        vault.vaultDir.deleteRecursively()
        val freshVault = PrivateVaultManager(app, crypto)
        try {
            assertTrue(freshVault.setPin("2580") is AppResult.Success)
            assertTrue(freshVault.shouldHideNotificationDetails())
            freshVault.setHideDetailsInNotifications(false)
            assertFalse(freshVault.shouldHideNotificationDetails())
            val reloaded = PrivateVaultManager(app, crypto)
            assertFalse(reloaded.shouldHideNotificationDetails())
        } finally {
            freshVault.vaultDir.deleteRecursively()
        }
    }

    @Test
    fun downloader_blocksSsrfByDefault_andFailsOnEmptyHlsSegment(): Unit = runBlocking {
        val tmpDir = Files.createTempDirectory("vh_dl_hardening").toFile()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        server.createContext("/master.m3u8") { ex ->
            val playlist = "#EXTM3U\n#EXTINF:5.0,\nhttp://127.0.0.1:$port/seg0.ts\n#EXT-X-ENDLIST\n".toByteArray()
            ex.responseHeaders.add("Content-Type", "application/vnd.apple.mpegurl")
            ex.responseHeaders.add("Content-Length", playlist.size.toString())
            ex.sendResponseHeaders(200, playlist.size.toLong())
            ex.responseBody.use { it.write(playlist) }
            ex.close()
        }
        server.createContext("/seg0.ts") { ex ->
            ex.sendResponseHeaders(500, -1)
            ex.close()
        }
        server.start()

        try {
            val repo = InMemoryDownloadRepo()

            // 1. Default LinkSecurityValidator rejects loopback URL (SSRF protection)
            val prodExecutor = DownloadTransferExecutor(
                okHttpClient = OkHttpClient(),
                downloadRepository = repo,
                availableFreeBytesProvider = { 1024L * 1024L * 1024L }
            )
            repo.upsertDownload(
                DownloadTask(
                    id = "ssrf_1",
                    url = "http://127.0.0.1:$port/master.m3u8",
                    title = "SSRF",
                    fileName = "ssrf.ts",
                    mimeType = "application/vnd.apple.mpegurl",
                    mediaType = MediaType.VIDEO,
                    status = DownloadStatus.QUEUED,
                    destinationPath = File(tmpDir, "ssrf.ts").absolutePath
                )
            )
            val ssrfRes = prodExecutor.execute("ssrf_1", tmpDir, DownloadSchedulerConfig()) { false }
            assertTrue("Loopback URL must be blocked in production validator", ssrfRes is TransferOutcome.Failed)

            // 2. Even with loopback allowed for tests, HTTP 500 on HLS segment fails cleanly without creating bogus output
            val testExecutor = DownloadTransferExecutor(
                okHttpClient = OkHttpClient(),
                downloadRepository = repo,
                availableFreeBytesProvider = { 1024L * 1024L * 1024L },
                securityValidator = LinkSecurityValidator(allowLoopbackForTesting = true)
            )
            val failedOutFile = File(tmpDir, "hls_fail.ts")
            repo.upsertDownload(
                DownloadTask(
                    id = "hls_fail",
                    url = "http://127.0.0.1:$port/master.m3u8",
                    title = "HLS Fail",
                    fileName = "hls_fail.ts",
                    mimeType = "application/vnd.apple.mpegurl",
                    mediaType = MediaType.VIDEO,
                    status = DownloadStatus.QUEUED,
                    destinationPath = failedOutFile.absolutePath
                )
            )
            val hlsRes = testExecutor.execute("hls_fail", tmpDir, DownloadSchedulerConfig(maxRetryCount = 0)) { false }
            assertTrue("Failed HLS segment must fail transfer cleanly", hlsRes is TransferOutcome.Failed)
            assertFalse("No output file should exist after failed HLS transfer", failedOutFile.exists())
        } finally {
            server.stop(0)
            tmpDir.deleteRecursively()
        }
    }

    private class InMemoryDownloadRepo : DownloadRepository {
        private val tasksFlow = MutableStateFlow<List<DownloadTask>>(emptyList())
        private val logsFlow = MutableStateFlow<List<DownloadErrorLogEntry>>(emptyList())

        override val downloads: Flow<List<DownloadTask>> = tasksFlow.map { list ->
            list.sortedWith(compareByDescending<DownloadTask> { it.priority.weight }.thenBy { it.queueOrder })
        }
        override val errorLogs: Flow<List<DownloadErrorLogEntry>> = logsFlow

        override suspend fun getAllDownloadsOnce(): List<DownloadTask> = tasksFlow.value

        override suspend fun getDownloadById(id: String): DownloadTask? =
            tasksFlow.value.firstOrNull { it.id == id }

        override suspend fun findActiveOrQueuedByUrlAndQuality(url: String, qualityLabel: String): DownloadTask? =
            tasksFlow.value.firstOrNull {
                it.url == url &&
                    it.qualityLabel == qualityLabel &&
                    it.status in setOf(DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED)
            }

        override suspend fun upsertDownload(task: DownloadTask) {
            tasksFlow.value = tasksFlow.value.filterNot { it.id == task.id } + task
        }

        override suspend fun updateProgress(
            id: String,
            downloadedBytes: Long,
            totalBytes: Long,
            speedBytesPerSec: Long,
            status: DownloadStatus
        ) {
            updateDetailedProgress(id, downloadedBytes, totalBytes, speedBytesPerSec, speedBytesPerSec, null, status)
        }

        override suspend fun updateDetailedProgress(
            id: String,
            downloadedBytes: Long,
            totalBytes: Long,
            speedBytesPerSec: Long,
            averageSpeedBytesPerSec: Long,
            etaSeconds: Long?,
            status: DownloadStatus
        ) {
            tasksFlow.value = tasksFlow.value.map {
                if (it.id == id) {
                    it.copy(
                        downloadedBytes = downloadedBytes,
                        totalBytes = totalBytes,
                        speedBytesPerSec = speedBytesPerSec,
                        averageSpeedBytesPerSec = averageSpeedBytesPerSec,
                        etaSeconds = etaSeconds,
                        status = status
                    )
                } else it
            }
        }

        override suspend fun updatePriority(id: String, priority: DownloadPriority) {
            tasksFlow.value = tasksFlow.value.map { if (it.id == id) it.copy(priority = priority) else it }
        }

        override suspend fun updateQueueOrder(id: String, queueOrder: Int) {
            tasksFlow.value = tasksFlow.value.map { if (it.id == id) it.copy(queueOrder = queueOrder) else it }
        }

        override suspend fun markFailed(id: String, message: String) {
            tasksFlow.value = tasksFlow.value.map {
                if (it.id == id) it.copy(status = DownloadStatus.FAILED, errorMessage = message, speedBytesPerSec = 0L) else it
            }
        }

        override suspend fun markCancelled(id: String) {
            tasksFlow.value = tasksFlow.value.map {
                if (it.id == id) it.copy(status = DownloadStatus.CANCELLED, speedBytesPerSec = 0L) else it
            }
        }

        override suspend fun markCompleted(id: String, destinationPath: String, totalBytes: Long) {
            markCompletedWithIntegrity(id, destinationPath, totalBytes, null, false)
        }

        override suspend fun markCompletedWithIntegrity(
            id: String,
            destinationPath: String,
            totalBytes: Long,
            checksumSha256: String?,
            verified: Boolean
        ) {
            tasksFlow.value = tasksFlow.value.map {
                if (it.id == id) {
                    it.copy(
                        status = DownloadStatus.COMPLETED,
                        destinationPath = destinationPath,
                        downloadedBytes = totalBytes,
                        totalBytes = totalBytes,
                        checksumSha256 = checksumSha256,
                        integrityVerified = verified,
                        speedBytesPerSec = 0L,
                        etaSeconds = 0L
                    )
                } else it
            }
        }

        override suspend fun deleteDownload(id: String) {
            tasksFlow.value = tasksFlow.value.filterNot { it.id == id }
        }

        override suspend fun clearHistory() {
            tasksFlow.value = tasksFlow.value.filter {
                it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED
            }
        }

        override suspend fun addErrorLog(entry: DownloadErrorLogEntry) {
            logsFlow.value = listOf(entry) + logsFlow.value
        }

        override suspend fun clearErrorLogs() {
            logsFlow.value = emptyList()
        }
    }
}
