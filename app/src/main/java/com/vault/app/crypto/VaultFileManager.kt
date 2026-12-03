package com.vault.app.crypto

import android.content.Context
import com.vault.app.data.VaultData
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

data class UnlockedVault(
    val file: File,
    val data: VaultData
)

class DuplicateMasterKeyException : IllegalStateException("该主密钥已存在对应的密码库")

class InvalidVaultFileException(message: String) : IllegalArgumentException(message)

/**
 * Manages isolated multi-vault `.enc` files inside app-private `files/vaults/`.
 * Uses atomic write (`.tmp` + fsync + atomic move) to prevent corruption on interruption.
 */
class VaultFileManager(private val vaultsDir: File) {

    constructor(context: Context) : this(File(context.filesDir, "vaults"))

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    init {
        if (!vaultsDir.exists()) {
            vaultsDir.mkdirs()
        }
    }

    fun listVaultFiles(): List<File> {
        if (!vaultsDir.exists()) return emptyList()
        return vaultsDir.listFiles { file ->
            file.isFile && file.name.endsWith(".enc")
        }?.sortedBy { it.name } ?: emptyList()
    }

    fun hasAnyVault(): Boolean = listVaultFiles().isNotEmpty()

    /**
     * Attempts to unlock any local `.enc` vault using the provided master password.
     * Returns the first matching UnlockedVault, or null if none match.
     */
    fun unlockVault(password: CharArray): UnlockedVault? {
        for (file in listVaultFiles()) {
            val encryptedBytes = runCatching { file.readBytes() }.getOrNull() ?: continue
            val decryptedBytes = CryptoEngine.decrypt(encryptedBytes, password) ?: continue
            return try {
                val jsonText = decryptedBytes.toString(Charsets.UTF_8)
                val data = json.decodeFromString<VaultData>(jsonText).normalized()
                UnlockedVault(file = file, data = data)
            } catch (_: Exception) {
                null
            } finally {
                CryptoEngine.wipe(decryptedBytes)
            }
        }
        return null
    }

    /**
     * Checks whether any existing vault (optionally excluding one file) can already be unlocked by [password].
     */
    fun isPasswordDuplicate(password: CharArray, excludeFile: File? = null): Boolean {
        for (file in listVaultFiles()) {
            if (excludeFile != null && file.canonicalPath == excludeFile.canonicalPath) continue
            val encryptedBytes = runCatching { file.readBytes() }.getOrNull() ?: continue
            val decryptedBytes = CryptoEngine.decrypt(encryptedBytes, password)
            if (decryptedBytes != null) {
                CryptoEngine.wipe(decryptedBytes)
                return true
            }
        }
        return false
    }

    /**
     * Creates a brand-new isolated `.enc` vault with [initialData] after verifying the master key does not collide with existing vaults.
     */
    fun createVault(password: CharArray, initialData: VaultData = VaultData()): UnlockedVault {
        if (isPasswordDuplicate(password)) {
            throw DuplicateMasterKeyException()
        }
        val file = File(vaultsDir, "vault_${UUID.randomUUID()}.enc")
        val normalizedData = initialData.normalized()
        saveVault(file, password, normalizedData)
        return UnlockedVault(file = file, data = normalizedData)
    }

    /**
     * Encrypts and atomically writes [data] to [file].
     */
    fun saveVault(file: File, password: CharArray, data: VaultData) {
        if (!vaultsDir.exists()) {
            vaultsDir.mkdirs()
        }
        val normalized = data.normalized()
        val plaintextBytes = json.encodeToString(normalized).toByteArray(Charsets.UTF_8)
        try {
            val encryptedBytes = CryptoEngine.encrypt(plaintextBytes, password)
            atomicWrite(file, encryptedBytes)
        } finally {
            CryptoEngine.wipe(plaintextBytes)
        }
    }

    /**
     * Imports an external `.enc` vault file into `files/vaults/` after validating its binary header.
     */
    fun importEncryptedVault(encryptedBytes: ByteArray): File {
        if (!CryptoEngine.isValidHeader(encryptedBytes)) {
            throw InvalidVaultFileException("无效的加密库文件格式")
        }
        if (!vaultsDir.exists()) {
            vaultsDir.mkdirs()
        }
        val targetFile = File(vaultsDir, "vault_${UUID.randomUUID()}.enc")
        atomicWrite(targetFile, encryptedBytes)
        return targetFile
    }

    fun readRawVaultBytes(file: File): ByteArray = file.readBytes()

    private fun atomicWrite(targetFile: File, bytes: ByteArray) {
        val parent = targetFile.parentFile ?: vaultsDir
        val tempFile = File(parent, "${targetFile.name}.${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(tempFile).use { fos ->
                fos.write(bytes)
                fos.flush()
                fos.fd.sync()
            }
            try {
                Files.move(
                    tempFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    tempFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        }
    }
}
