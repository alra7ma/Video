package com.vidiohatak.security

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.vidiohatak.core.AppResult
import com.vidiohatak.domain.MediaType
import com.vidiohatak.domain.VaultEntry
import com.vidiohatak.domain.VaultStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@JsonClass(generateAdapter = false)
data class VaultStoredMetadata(
    val pinHashBase64: String? = null,
    val pinSaltBase64: String? = null,
    val pinIterations: Int = 12_000,
    val failedPinAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L,
    val biometricEnabled: Boolean = false,
    val autoLockMinutes: Int = 2,
    val hideDetailsInNotifications: Boolean = true,
    val entries: List<VaultEntryDto> = emptyList()
)

@JsonClass(generateAdapter = false)
data class VaultEntryDto(
    val id: String,
    val originalName: String,
    val originalMediaType: String,
    val mimeType: String,
    val encryptedFileName: String,
    val originalSizeBytes: Long,
    val encryptedSizeBytes: Long,
    val originalSourceUri: String? = null,
    val addedAtMs: Long = System.currentTimeMillis()
)

sealed interface VaultUnlockOutcome {
    data object Unlocked : VaultUnlockOutcome
    data class LockedOut(val remainingSeconds: Long) : VaultUnlockOutcome
    data class InvalidPin(val attemptsRemainingBeforeLockout: Int) : VaultUnlockOutcome
    data class Corrupted(val reason: String) : VaultUnlockOutcome
}

class PrivateVaultManager(
    private val context: Context,
    private val cryptoManager: KeystoreCryptoManager
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val metaAdapter = moshi.adapter(VaultStoredMetadata::class.java)

    val vaultDir: File
        get() = File(context.filesDir, "private_vault").apply {
            if (!exists()) mkdirs()
            val nomedia = File(this, ".nomedia")
            if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        }

    private val metaFile: File
        get() = File(vaultDir, "vault_index.vhmeta")

    private val metaMutex = Mutex()
    private var unlocked: Boolean = false
    private var lastUnlockAtMs: Long? = null
    private var backgroundEnteredAtMs: Long? = null
    private var suppressAutoLockUntilMs: Long = 0L
    private var pausedDuringSuppressedFlow: Boolean = false
    @Volatile
    private var metadataCorrupted: Boolean = false
    @Volatile
    private var cachedPinConfigured: Boolean = true
    @Volatile
    private var cachedAutoLockMinutes: Int = 2
    @Volatile
    private var cachedHideDetailsInNotifications: Boolean = true

    private val _status = MutableStateFlow(loadStatusSnapshot(unlocked = false))
    val status: StateFlow<VaultStatus> = _status.asStateFlow()

    private val _entries = MutableStateFlow<List<VaultEntry>>(emptyList())
    val entries: StateFlow<List<VaultEntry>> = _entries.asStateFlow()

    init {
        refreshMetadataOnly()
    }

    fun isMetadataCorrupted(): Boolean = metadataCorrupted

    fun suppressNextAutoLockForPicker(windowMs: Long = 120_000L) {
        suppressAutoLockUntilMs = System.currentTimeMillis() + windowMs.coerceAtLeast(1_000L)
        pausedDuringSuppressedFlow = false
    }

    fun isBiometricAvailable(): Boolean {
        val manager = BiometricManager.from(context)
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    suspend fun setPin(pin: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        val trimmed = pin.trim()
        if (trimmed.length < 4) {
            return@withContext AppResult.Error("يجب أن يتكون رمز PIN من 4 أرقام أو رموز على الأقل.")
        }
        metaMutex.withLock {
            val current = runCatching { readStoredMetadataStrict() }.getOrElse {
                return@withContext AppResult.Error("تعذر قراءة بيانات الخزنة الحالية بأمان؛ أصلح حالة التشفير قبل تغيير الرمز.")
            }
            if (current.pinHashBase64 != null && !unlocked) {
                return@withContext AppResult.Error("يجب فتح الخزنة الحالية قبل تعيين رمز PIN جديد.")
            }
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val hash = hashPin(trimmed, salt, STRONG_PBKDF2_ITERATIONS)
            val updated = current.copy(
                pinHashBase64 = Base64.encodeToString(hash, Base64.NO_WRAP),
                pinSaltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
                pinIterations = STRONG_PBKDF2_ITERATIONS,
                failedPinAttempts = 0,
                lockoutUntilMs = 0L
            )
            writeStoredMetadata(updated)
            unlocked = true
            lastUnlockAtMs = System.currentTimeMillis()
            emitState(updated)
            AppResult.Success(Unit)
        }
    }

    suspend fun verifyAndUnlockWithPin(pin: String): Boolean {
        return verifyAndUnlockDetailed(pin) is VaultUnlockOutcome.Unlocked
    }

    suspend fun verifyAndUnlockDetailed(pin: String): VaultUnlockOutcome = withContext(Dispatchers.IO) {
        metaMutex.withLock {
            val stored = runCatching { readStoredMetadataStrict() }.getOrElse {
                return@withContext VaultUnlockOutcome.Corrupted("تعذر فك تشفير بيانات الخزنة الخاصة.")
            }
            val now = System.currentTimeMillis()
            if (stored.lockoutUntilMs > now) {
                val remainingSec = ((stored.lockoutUntilMs - now + 999L) / 1000L).coerceAtLeast(1L)
                return@withContext VaultUnlockOutcome.LockedOut(remainingSec)
            }
            val saltB64 = stored.pinSaltBase64 ?: return@withContext VaultUnlockOutcome.InvalidPin(0)
            val expectedHashB64 = stored.pinHashBase64 ?: return@withContext VaultUnlockOutcome.InvalidPin(0)
            val salt = Base64.decode(saltB64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(expectedHashB64, Base64.NO_WRAP)
            val iterations = stored.pinIterations.coerceAtLeast(12_000)
            val candidateHash = hashPin(pin.trim(), salt, iterations)
            val matches = MessageDigest.isEqual(expectedHash, candidateHash)
            if (matches) {
                val resetAttempts = stored.copy(failedPinAttempts = 0, lockoutUntilMs = 0L)
                if (stored.failedPinAttempts > 0 || stored.lockoutUntilMs > 0L) {
                    runCatching { writeStoredMetadata(resetAttempts) }
                }
                unlocked = true
                lastUnlockAtMs = now
                backgroundEnteredAtMs = null
                emitState(resetAttempts)
                VaultUnlockOutcome.Unlocked
            } else {
                val nextFailed = stored.failedPinAttempts + 1
                val lockoutDurationMs = when {
                    nextFailed >= 10 -> 5 * 60_000L
                    nextFailed >= 5 -> 30_000L
                    else -> 0L
                }
                val nextLockoutUntil = if (lockoutDurationMs > 0L) now + lockoutDurationMs else 0L
                runCatching {
                    writeStoredMetadata(
                        stored.copy(
                            failedPinAttempts = nextFailed,
                            lockoutUntilMs = nextLockoutUntil
                        )
                    )
                }
                if (lockoutDurationMs > 0L) {
                    VaultUnlockOutcome.LockedOut((lockoutDurationMs / 1000L).coerceAtLeast(1L))
                } else {
                    VaultUnlockOutcome.InvalidPin((5 - nextFailed).coerceAtLeast(0))
                }
            }
        }
    }

    fun authenticateWithBiometric(
        activity: FragmentActivity,
        onResult: (Boolean, String?) -> Unit
    ) {
        if (metadataCorrupted) {
            onResult(false, "بيانات الخزنة مشفرة بمفتاح غير متطابق أو تالفة؛ الخزنة مقفلة للحماية.")
            return
        }
        if (!isBiometricAvailable()) {
            onResult(false, "المصادقة البيومترية أو قفل الجهاز غير مفعّلة على هذا الهاتف.")
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                unlocked = true
                lastUnlockAtMs = System.currentTimeMillis()
                backgroundEnteredAtMs = null
                suppressAutoLockUntilMs = 0L
                pausedDuringSuppressedFlow = false
                refreshMetadataOnly()
                onResult(true, null)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                suppressAutoLockUntilMs = 0L
                pausedDuringSuppressedFlow = false
                onResult(false, errString.toString())
            }

            override fun onAuthenticationFailed() {
                onResult(false, "لم يتم التعرّف على البصمة؛ أعد المحاولة.")
            }
        }

        suppressNextAutoLockForPicker(30_000L)
        val prompt = BiometricPrompt(activity, executor, callback)
        val allowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("فتح الخزنة الخاصة - فيديوهاتك")
            .setSubtitle("تحقق عبر بصمة الإصبع أو قفل النظام للوصول للملفات المشفرة")
            .setAllowedAuthenticators(allowed)
            .build()
        prompt.authenticate(info)
    }

    suspend fun setBiometricEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        metaMutex.withLock {
            val current = runCatching { readStoredMetadataStrict() }.getOrNull() ?: return@withContext
            val updated = current.copy(biometricEnabled = enabled)
            writeStoredMetadata(updated)
            emitState(updated)
        }
    }

    suspend fun setAutoLockMinutes(minutes: Int) = withContext(Dispatchers.IO) {
        metaMutex.withLock {
            val current = runCatching { readStoredMetadataStrict() }.getOrNull() ?: return@withContext
            val updated = current.copy(autoLockMinutes = minutes.coerceIn(0, 60))
            writeStoredMetadata(updated)
            emitState(updated)
        }
    }

    suspend fun setHideDetailsInNotifications(hide: Boolean) = withContext(Dispatchers.IO) {
        metaMutex.withLock {
            val current = runCatching { readStoredMetadataStrict() }.getOrNull() ?: return@withContext
            val updated = current.copy(hideDetailsInNotifications = hide)
            writeStoredMetadata(updated)
            emitState(updated)
        }
    }

    fun lockNow() {
        unlocked = false
        suppressAutoLockUntilMs = 0L
        pausedDuringSuppressedFlow = false
        backgroundEnteredAtMs = null
        _entries.value = emptyList()
        refreshMetadataOnly()
    }

    fun onAppPaused() {
        val now = System.currentTimeMillis()
        if (now <= suppressAutoLockUntilMs) {
            pausedDuringSuppressedFlow = true
            return
        }
        if (unlocked) {
            backgroundEnteredAtMs = now
        }
    }

    fun onAppResumed() {
        val now = System.currentTimeMillis()
        if (pausedDuringSuppressedFlow && now <= suppressAutoLockUntilMs) {
            pausedDuringSuppressedFlow = false
            suppressAutoLockUntilMs = 0L
            backgroundEnteredAtMs = null
            return
        }
        pausedDuringSuppressedFlow = false
        suppressAutoLockUntilMs = 0L

        if (metadataCorrupted) {
            lockNow()
            return
        }
        if (!cachedPinConfigured) return
        val timeoutMs = cachedAutoLockMinutes.toLong() * 60_000L
        val pausedAt = backgroundEnteredAtMs
        if (unlocked && pausedAt != null) {
            val elapsed = now - pausedAt
            if (timeoutMs == 0L || elapsed >= timeoutMs) {
                lockNow()
            }
        }
        backgroundEnteredAtMs = null
    }

    suspend fun importFileToVault(
        sourceFile: File,
        mediaType: MediaType,
        mimeType: String,
        deleteWorkspaceOriginalAfterEncrypt: Boolean = false
    ): AppResult<VaultEntry> = withContext(Dispatchers.IO) {
        metaMutex.withLock {
            val current = runCatching { readStoredMetadataStrict() }.getOrElse {
                return@withContext AppResult.Error("الخزنة في حالة إقفال آمن؛ تعذر قراءة الفهرس المشفر.")
            }
            if (!unlocked && current.pinHashBase64 != null) {
                return@withContext AppResult.Error("الخزنة مقفلة؛ يرجى فتحها أولاً قبل إضافة ملفات.")
            }
            if (!sourceFile.exists() || sourceFile.length() <= 0L) {
                return@withContext AppResult.Error("الملف المحدد غير موجود أو فارغ.")
            }
            var createdEncFile: File? = null
            try {
                val id = UUID.randomUUID().toString()
                val encName = "$id.vhvault"
                val encFile = File(vaultDir, encName)
                createdEncFile = encFile
                cryptoManager.encryptFile(sourceFile, encFile)

                val entry = VaultEntry(
                    id = id,
                    originalName = sourceFile.name,
                    originalMediaType = mediaType,
                    mimeType = mimeType,
                    encryptedFileName = encName,
                    originalSizeBytes = sourceFile.length(),
                    encryptedSizeBytes = encFile.length(),
                    originalSourceUri = Uri.fromFile(sourceFile).toString()
                )
                val updated = current.copy(entries = current.entries + entry.toDto())
                writeStoredMetadata(updated)

                if (deleteWorkspaceOriginalAfterEncrypt) {
                    runCatching { sourceFile.delete() }
                }
                emitState(updated)
                AppResult.Success(entry)
            } catch (t: Throwable) {
                runCatching { createdEncFile?.delete() }
                AppResult.Error("فشل تشفير الملف إلى الخزنة: ${t.localizedMessage}", t)
            }
        }
    }

    suspend fun importUriToVault(sourceUri: Uri, fallbackExt: String = "mp4"): AppResult<VaultEntry> =
        withContext(Dispatchers.IO) {
            metaMutex.withLock {
                val current = runCatching { readStoredMetadataStrict() }.getOrElse {
                    return@withContext AppResult.Error("الخزنة في حالة إقفال آمن؛ تعذر قراءة الفهرس المشفر.")
                }
                if (!unlocked && current.pinHashBase64 != null) {
                    return@withContext AppResult.Error("الخزنة مقفلة؛ يرجى فتحها أولاً قبل إضافة ملفات.")
                }
                val displayName = resolveName(sourceUri) ?: "vault_item_${System.currentTimeMillis()}.$fallbackExt"
                val mime = context.contentResolver.getType(sourceUri) ?: "application/octet-stream"
                val mediaType = when {
                    mime.startsWith("video/") -> MediaType.VIDEO
                    mime.startsWith("audio/") -> MediaType.AUDIO
                    mime.startsWith("image/") -> MediaType.IMAGE
                    else -> MediaType.VIDEO
                }
                val tempPlain = File(vaultDir, "tmp_import_${System.currentTimeMillis()}")
                var createdEncFile: File? = null
                try {
                    val copied = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                        tempPlain.outputStream().use { out -> input.copyTo(out) }
                        true
                    } ?: false
                    if (!copied || !tempPlain.exists() || tempPlain.length() == 0L) {
                        tempPlain.delete()
                        return@withContext AppResult.Error("تعذر قراءة الملف المحدد لاستيراده إلى الخزنة.")
                    }

                    val id = UUID.randomUUID().toString()
                    val encName = "$id.vhvault"
                    val encFile = File(vaultDir, encName)
                    createdEncFile = encFile
                    cryptoManager.encryptFile(tempPlain, encFile)
                    val origLen = tempPlain.length()
                    tempPlain.delete()

                    val entry = VaultEntry(
                        id = id,
                        originalName = displayName,
                        originalMediaType = mediaType,
                        mimeType = mime,
                        encryptedFileName = encName,
                        originalSizeBytes = origLen,
                        encryptedSizeBytes = encFile.length(),
                        originalSourceUri = sourceUri.toString()
                    )
                    val updated = current.copy(entries = current.entries + entry.toDto())
                    writeStoredMetadata(updated)
                    emitState(updated)
                    AppResult.Success(entry)
                } catch (t: Throwable) {
                    runCatching { tempPlain.delete() }
                    runCatching { createdEncFile?.delete() }
                    AppResult.Error("فشل تشفير الملف إلى الخزنة: ${t.localizedMessage}", t)
                }
            }
        }

    suspend fun exportEntryToFile(entryId: String, destinationFile: File): AppResult<File> =
        withContext(Dispatchers.IO) {
            metaMutex.withLock {
                val stored = runCatching { readStoredMetadataStrict() }.getOrElse {
                    return@withContext AppResult.Error("تعذر فك تشفير بيانات الخزنة الخاصة.")
                }
                if (stored.pinHashBase64 != null && !unlocked) {
                    return@withContext AppResult.Error("يجب فتح قفل الخزنة والتحقق من هويتك قبل إخراج أي ملف.")
                }
                val dto = stored.entries.firstOrNull { it.id == entryId }
                    ?: return@withContext AppResult.Error("الملف غير موجود داخل الخزنة.")
                val encFile = File(vaultDir, dto.encryptedFileName)
                if (!encFile.exists()) {
                    return@withContext AppResult.Error("الملف المشفر مفقود من مجلد الخزنة.")
                }
                return@withContext try {
                    cryptoManager.decryptFile(encFile, destinationFile)
                    AppResult.Success(destinationFile)
                } catch (t: Throwable) {
                    runCatching { destinationFile.delete() }
                    AppResult.Error("فشل فك التشفير: ${t.localizedMessage}", t)
                }
            }
        }

    suspend fun deleteVaultEntry(entryId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        metaMutex.withLock {
            val stored = runCatching { readStoredMetadataStrict() }.getOrElse {
                return@withContext AppResult.Error("تعذر قراءة بيانات الخزنة الخاصة.")
            }
            if (stored.pinHashBase64 != null && !unlocked) {
                return@withContext AppResult.Error("يجب فتح قفل الخزنة قبل الحذف.")
            }
            val dto = stored.entries.firstOrNull { it.id == entryId }
                ?: return@withContext AppResult.Error("الملف غير موجود داخل الخزنة.")
            File(vaultDir, dto.encryptedFileName).delete()
            val updated = stored.copy(entries = stored.entries.filterNot { it.id == entryId })
            writeStoredMetadata(updated)
            emitState(updated)
            AppResult.Success(Unit)
        }
    }

    fun shouldHideNotificationDetails(): Boolean = cachedHideDetailsInNotifications

    private fun refreshMetadataOnly() {
        val stored = readStoredMetadataOrNull()
        if (stored != null) {
            emitState(stored)
        } else {
            // Fail closed: keep locked and pretend PIN configured so vault cannot be wiped or bypassed.
            unlocked = false
            cachedPinConfigured = true
            cachedAutoLockMinutes = 0
            cachedHideDetailsInNotifications = true
            _entries.value = emptyList()
            _status.value = VaultStatus(
                isPinConfigured = true,
                isBiometricEnabled = false,
                isBiometricAvailableOnDevice = isBiometricAvailable(),
                isUnlocked = false,
                autoLockMinutes = 0,
                hideDetailsInNotifications = true,
                entriesCount = 0,
                totalEncryptedBytes = 0L,
                lastUnlockAtMs = null
            )
        }
    }

    private fun emitState(stored: VaultStoredMetadata) {
        cachedPinConfigured = metadataCorrupted || stored.pinHashBase64 != null
        cachedAutoLockMinutes = stored.autoLockMinutes
        cachedHideDetailsInNotifications = stored.hideDetailsInNotifications
        val mapped = if (!metadataCorrupted && (unlocked || stored.pinHashBase64 == null)) {
            stored.entries.map { it.toDomain() }.sortedByDescending { it.addedAtMs }
        } else {
            emptyList()
        }
        _entries.value = mapped
        _status.value = VaultStatus(
            isPinConfigured = cachedPinConfigured,
            isBiometricEnabled = stored.biometricEnabled && !metadataCorrupted,
            isBiometricAvailableOnDevice = isBiometricAvailable(),
            isUnlocked = unlocked && !metadataCorrupted,
            autoLockMinutes = stored.autoLockMinutes,
            hideDetailsInNotifications = stored.hideDetailsInNotifications,
            entriesCount = stored.entries.size,
            totalEncryptedBytes = stored.entries.sumOf { it.encryptedSizeBytes },
            lastUnlockAtMs = lastUnlockAtMs
        )
    }

    private fun loadStatusSnapshot(unlocked: Boolean): VaultStatus {
        val stored = readStoredMetadataOrNull() ?: return VaultStatus(
            isPinConfigured = true,
            isBiometricEnabled = false,
            isBiometricAvailableOnDevice = isBiometricAvailable(),
            isUnlocked = false,
            autoLockMinutes = 0,
            hideDetailsInNotifications = true,
            entriesCount = 0,
            totalEncryptedBytes = 0L,
            lastUnlockAtMs = null
        )
        return VaultStatus(
            isPinConfigured = stored.pinHashBase64 != null,
            isBiometricEnabled = stored.biometricEnabled,
            isBiometricAvailableOnDevice = isBiometricAvailable(),
            isUnlocked = unlocked,
            autoLockMinutes = stored.autoLockMinutes,
            hideDetailsInNotifications = stored.hideDetailsInNotifications,
            entriesCount = stored.entries.size,
            totalEncryptedBytes = stored.entries.sumOf { it.encryptedSizeBytes },
            lastUnlockAtMs = lastUnlockAtMs
        )
    }

    private fun readStoredMetadataOrNull(): VaultStoredMetadata? {
        return runCatching { readStoredMetadataStrict() }.getOrNull()
    }

    private fun readStoredMetadataStrict(): VaultStoredMetadata {
        if (!metaFile.exists()) {
            metadataCorrupted = false
            return VaultStoredMetadata()
        }
        val raw = metaFile.readText(Charsets.UTF_8)
        if (!raw.startsWith(META_PREFIX)) {
            metadataCorrupted = true
            throw IllegalStateException("Vault metadata missing integrity header")
        }
        val json = try {
            cryptoManager.decryptFromBase64(raw.removePrefix(META_PREFIX))
        } catch (t: Throwable) {
            metadataCorrupted = true
            throw t
        }
        val parsed = metaAdapter.fromJson(json) ?: run {
            metadataCorrupted = true
            throw IllegalStateException("Corrupt vault metadata JSON")
        }
        metadataCorrupted = false
        return parsed
    }

    private fun writeStoredMetadata(meta: VaultStoredMetadata) {
        val json = metaAdapter.toJson(meta)
        val encrypted = "$META_PREFIX${cryptoManager.encryptToBase64(json)}"
        val stagingFile = File(vaultDir, ".vault_index.${System.nanoTime()}.vhmeta.tmp")
        try {
            stagingFile.writeText(encrypted, Charsets.UTF_8)
            if (metaFile.exists()) {
                metaFile.delete()
            }
            if (!stagingFile.renameTo(metaFile)) {
                stagingFile.copyTo(metaFile, overwrite = true)
                stagingFile.delete()
            }
            metadataCorrupted = false
        } catch (t: Throwable) {
            runCatching { stagingFile.delete() }
            throw t
        }
    }

    private fun hashPin(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded
    }

    private fun resolveName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun VaultEntry.toDto() = VaultEntryDto(
        id = id,
        originalName = originalName,
        originalMediaType = originalMediaType.name,
        mimeType = mimeType,
        encryptedFileName = encryptedFileName,
        originalSizeBytes = originalSizeBytes,
        encryptedSizeBytes = encryptedSizeBytes,
        originalSourceUri = originalSourceUri,
        addedAtMs = addedAtMs
    )

    private fun VaultEntryDto.toDomain() = VaultEntry(
        id = id,
        originalName = originalName,
        originalMediaType = runCatching { MediaType.valueOf(originalMediaType) }.getOrDefault(MediaType.VIDEO),
        mimeType = mimeType,
        encryptedFileName = encryptedFileName,
        originalSizeBytes = originalSizeBytes,
        encryptedSizeBytes = encryptedSizeBytes,
        originalSourceUri = originalSourceUri,
        addedAtMs = addedAtMs
    )

    companion object {
        private const val META_PREFIX = "VHVAULT1:"
        private const val STRONG_PBKDF2_ITERATIONS = 120_000
    }
}
