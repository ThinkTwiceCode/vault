package com.vault.app

import com.vault.app.crypto.CryptoEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoEngineTest {

    @Test
    fun encryptAndDecrypt_roundTrip_succeeds() {
        val plaintext = """{"version":2,"groups":["未分组"],"items":[]}""".toByteArray(Charsets.UTF_8)
        val password = "My#Strong!MasterKey2026".toCharArray()

        val encrypted = CryptoEngine.encrypt(plaintext, password)
        assertTrue(CryptoEngine.isValidHeader(encrypted))
        assertEquals(CryptoEngine.FORMAT_VERSION, encrypted[0])

        val decrypted = CryptoEngine.decrypt(encrypted, password)
        assertNotNull(decrypted)
        assertArrayEquals(plaintext, decrypted)
    }

    @Test
    fun decrypt_withWrongPassword_returnsNull() {
        val plaintext = "secret-vault-payload".toByteArray(Charsets.UTF_8)
        val encrypted = CryptoEngine.encrypt(plaintext, "correct-key".toCharArray())

        val decrypted = CryptoEngine.decrypt(encrypted, "wrong-key".toCharArray())
        assertNull(decrypted)
    }

    @Test
    fun decrypt_withTamperedCiphertext_returnsNull() {
        val plaintext = "integrity-protected-data".toByteArray(Charsets.UTF_8)
        val password = "vault-key-123".toCharArray()
        val encrypted = CryptoEngine.encrypt(plaintext, password)

        // Flip one bit in the ciphertext/tag area
        encrypted[encrypted.lastIndex] = (encrypted[encrypted.lastIndex].toInt() xor 0x01).toByte()

        val decrypted = CryptoEngine.decrypt(encrypted, password)
        assertNull(decrypted)
    }
}
