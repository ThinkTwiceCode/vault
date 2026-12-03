package com.vault.app.crypto

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure Java/Android crypto engine implementing PBKDF2WithHmacSHA256 + AES-256-GCM.
 *
 * Binary layout:
 * [1 byte version (0x01)] + [16 bytes Salt] + [12 bytes IV] + [AES-GCM Ciphertext + 16 bytes Tag]
 */
object CryptoEngine {
    const val FORMAT_VERSION: Byte = 0x01
    const val SALT_LENGTH = 16
    const val IV_LENGTH = 12
    const val TAG_LENGTH_BITS = 128
    const val TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8
    const val KEY_LENGTH_BITS = 256
    const val PBKDF2_ITERATIONS = 310_000
    const val MIN_ENCRYPTED_BYTES = 1 + SALT_LENGTH + IV_LENGTH + TAG_LENGTH_BYTES

    private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"

    private val secureRandom = SecureRandom()

    fun encrypt(plaintext: ByteArray, password: CharArray): ByteArray {
        val salt = ByteArray(SALT_LENGTH).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LENGTH).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKey(password, salt)
        return try {
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_LENGTH_BITS, iv))
            val ciphertext = cipher.doFinal(plaintext)

            ByteBuffer.allocate(1 + SALT_LENGTH + IV_LENGTH + ciphertext.size)
                .put(FORMAT_VERSION)
                .put(salt)
                .put(iv)
                .put(ciphertext)
                .array()
        } finally {
            wipe(keyBytes)
        }
    }

    /**
     * Decrypts an encrypted vault payload.
     * Returns decrypted plaintext bytes, or null if authentication fails or format is invalid.
     */
    fun decrypt(encryptedData: ByteArray, password: CharArray): ByteArray? {
        if (!isValidHeader(encryptedData)) return null

        val salt = encryptedData.copyOfRange(1, 1 + SALT_LENGTH)
        val iv = encryptedData.copyOfRange(1 + SALT_LENGTH, 1 + SALT_LENGTH + IV_LENGTH)
        val ciphertextOffset = 1 + SALT_LENGTH + IV_LENGTH
        val ciphertextLength = encryptedData.size - ciphertextOffset

        val keyBytes = deriveKey(password, salt)
        return try {
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_LENGTH_BITS, iv))
            cipher.doFinal(encryptedData, ciphertextOffset, ciphertextLength)
        } catch (_: GeneralSecurityException) {
            null
        } finally {
            wipe(keyBytes)
        }
    }

    fun isValidHeader(encryptedData: ByteArray): Boolean {
        return encryptedData.size >= MIN_ENCRYPTED_BYTES && encryptedData[0] == FORMAT_VERSION
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun wipe(bytes: ByteArray?) {
        bytes?.fill(0)
    }

    fun wipe(chars: CharArray?) {
        chars?.fill('\u0000')
    }
}
