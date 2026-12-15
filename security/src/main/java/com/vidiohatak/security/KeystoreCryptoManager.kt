package com.vidiohatak.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class KeystoreCryptoManager(
    private val context: Context? = null
) {
    private val keyStore: KeyStore? by lazy {
        runCatching { KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) } }.getOrNull()
    }

    @Volatile
    private var ephemeralTestKey: SecretKey? = null

    init {
        // Clean up any legacy insecure plaintext key file if running on a real Android device.
        if (!isTestEnvironment()) {
            context?.let { ctx ->
                runCatching {
                    val legacy = File(ctx.noBackupFilesDir, "vh_local_vault.key")
                    if (legacy.exists()) legacy.delete()
                }
            }
        }
    }

    private fun isTestEnvironment(): Boolean {
        return context == null || Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = keyStore
        if (ks != null) {
            val fromKeystore = runCatching {
                val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
                if (existing != null) return@runCatching existing.secretKey

                val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
                keyGenerator.init(spec)
                keyGenerator.generateKey()
            }.getOrNull()
            if (fromKeystore != null) return fromKeystore
        }

        if (!isTestEnvironment()) {
            throw IllegalStateException("AndroidKeyStore غير متاح لحماية مفاتيح التشفير بأمان على هذا الجهاز.")
        }

        // Ephemeral in-memory AES-256 key strictly for JVM / Robolectric unit tests (never persisted in plaintext).
        return ephemeralTestKey ?: synchronized(this) {
            ephemeralTestKey ?: SecretKeySpec(
                ByteArray(32).also { SecureRandom().nextBytes(it) },
                "AES"
            ).also { ephemeralTestKey = it }
        }
    }

    fun hasActiveKey(): Boolean = runCatching { keyStore?.containsAlias(KEY_ALIAS) == true }.getOrDefault(false)

    private fun encryptBytes(plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(4 + iv.size + cipherBytes.size)
            .putInt(iv.size)
            .put(iv)
            .put(cipherBytes)
            .array()
    }

    private fun decryptBytes(packed: ByteArray): ByteArray {
        val buffer = ByteBuffer.wrap(packed)
        val ivLength = buffer.int
        require(ivLength in 12..32) { "Invalid IV length in encrypted payload" }
        val iv = ByteArray(ivLength)
        buffer.get(iv)
        val cipherBytes = ByteArray(buffer.remaining())
        buffer.get(cipherBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }

    fun encryptToBase64(plainText: String): String {
        val packed = encryptBytes(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    fun decryptFromBase64(encodedPayload: String): String {
        val packed = Base64.decode(encodedPayload, Base64.NO_WRAP)
        val plainBytes = decryptBytes(packed)
        return String(plainBytes, Charsets.UTF_8)
    }

    fun encryptFile(sourceFile: File, encryptedOutputFile: File) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        encryptedOutputFile.parentFile?.mkdirs()
        val stagingTempFile = File(
            encryptedOutputFile.parentFile,
            ".${encryptedOutputFile.name}.${System.nanoTime()}.encrypt.tmp"
        )
        try {
            FileOutputStream(stagingTempFile).use { fos ->
                val header = ByteBuffer.allocate(4 + iv.size).putInt(iv.size).put(iv).array()
                fos.write(header)
                CipherOutputStream(fos, cipher).use { cos ->
                    FileInputStream(sourceFile).use { fis ->
                        fis.copyTo(cos, bufferSize = 32 * 1024)
                    }
                }
                fos.flush()
            }
            if (encryptedOutputFile.exists()) {
                encryptedOutputFile.delete()
            }
            val renamed = stagingTempFile.renameTo(encryptedOutputFile)
            if (!renamed) {
                stagingTempFile.copyTo(encryptedOutputFile, overwrite = true)
                stagingTempFile.delete()
            }
        } catch (t: Throwable) {
            runCatching { stagingTempFile.delete() }
            throw t
        }
    }

    fun decryptFile(encryptedFile: File, plainOutputFile: File) {
        plainOutputFile.parentFile?.mkdirs()
        val stagingTempFile = File(
            plainOutputFile.parentFile,
            ".${plainOutputFile.name}.${System.nanoTime()}.decrypt.tmp"
        )
        try {
            FileInputStream(encryptedFile).use { fis ->
                val lenBytes = ByteArray(4)
                val readLen = fis.read(lenBytes)
                require(readLen == 4) { "Corrupt encrypted file header" }
                val ivLength = ByteBuffer.wrap(lenBytes).int
                require(ivLength in 12..32) { "Invalid IV length in encrypted file" }
                val iv = ByteArray(ivLength)
                val readIv = fis.read(iv)
                require(readIv == ivLength) { "Incomplete IV in encrypted file" }

                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
                CipherInputStream(fis, cipher).use { cis ->
                    FileOutputStream(stagingTempFile).use { fos ->
                        cis.copyTo(fos, bufferSize = 32 * 1024)
                        fos.flush()
                    }
                }
            }
            if (plainOutputFile.exists()) {
                plainOutputFile.delete()
            }
            val renamed = stagingTempFile.renameTo(plainOutputFile)
            if (!renamed) {
                stagingTempFile.copyTo(plainOutputFile, overwrite = true)
                stagingTempFile.delete()
            }
        } catch (t: Throwable) {
            runCatching { stagingTempFile.delete() }
            throw t
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "vidiohatak_master_aes_gcm"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
