package com.vault.app

import com.vault.app.crypto.CryptoEngine
import com.vault.app.crypto.DuplicateMasterKeyException
import com.vault.app.crypto.EncImportPreparation
import com.vault.app.crypto.VaultFileManager
import com.vault.app.data.PasswordItem
import com.vault.app.data.VaultData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VaultFileManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun prepareEncryptedVaultImport_withNewKey_returnsReadyAsNew() {
        val existingDir = tempFolder.newFolder("vaults_new")
        val manager = VaultFileManager(existingDir)
        manager.createVault(
            "existing-key".toCharArray(),
            VaultData(items = listOf(PasswordItem(id = "1", name = "Existing")))
        )

        val externalDir = tempFolder.newFolder("external_new")
        val externalManager = VaultFileManager(externalDir)
        val externalVault = externalManager.createVault(
            "another-key".toCharArray(),
            VaultData(items = listOf(PasswordItem(id = "2", name = "Imported")))
        )
        val rawBytes = externalVault.file.readBytes()

        val prep = manager.prepareEncryptedVaultImport(rawBytes, "another-key".toCharArray())
        assertTrue(prep is EncImportPreparation.ReadyAsNew)
        val ready = prep as EncImportPreparation.ReadyAsNew
        manager.importEncryptedVault(ready.encryptedBytes)

        assertEquals(2, manager.listVaultFiles().size)
        val unlocked = manager.unlockVault("another-key".toCharArray())!!
        assertEquals(1, unlocked.data.items.size)
        assertEquals("Imported", unlocked.data.items.first().name)
    }

    @Test
    fun prepareEncryptedVaultImport_withDuplicateKey_detectsCollisionAndMerges() {
        val localDir = tempFolder.newFolder("vaults_merge")
        val manager = VaultFileManager(localDir)
        val sharedKey = "shared-master-key"
        manager.createVault(
            sharedKey.toCharArray(),
            VaultData(
                groups = listOf("开发"),
                items = listOf(
                    PasswordItem(id = "same-id", group = "开发", name = "GitHub", account = "a"),
                    PasswordItem(id = "local-only", group = "开发", name = "GitLab", account = "b")
                )
            )
        )

        val externalDir = tempFolder.newFolder("external_merge")
        val externalManager = VaultFileManager(externalDir)
        val externalVault = externalManager.createVault(
            sharedKey.toCharArray(),
            VaultData(
                groups = listOf("开发", "银行"),
                items = listOf(
                    PasswordItem(id = "same-id", group = "开发", name = "GitHub", account = "a"),
                    PasswordItem(id = "imported-new", group = "银行", name = "招行", account = "c")
                )
            )
        )

        val prep = manager.prepareEncryptedVaultImport(
            externalVault.file.readBytes(),
            sharedKey.toCharArray()
        )
        assertTrue(prep is EncImportPreparation.DuplicateKeyFound)
        val duplicate = prep as EncImportPreparation.DuplicateKeyFound

        val merged = manager.mergeIntoExistingVault(
            duplicate.existingVault,
            duplicate.importedData,
            sharedKey.toCharArray()
        )
        assertEquals(1, manager.listVaultFiles().size)
        assertEquals(3, merged.data.items.size)
        assertTrue(merged.data.groups.containsAll(listOf("开发", "银行")))
    }

    @Test
    fun prepareEncryptedVaultImport_withWrongPassword_throwsIllegalArgumentException() {
        val localDir = tempFolder.newFolder("vaults_wrong_pw")
        val manager = VaultFileManager(localDir)
        val externalFile = File(tempFolder.newFolder("external_wrong_pw"), "backup.enc")
        val payload = """{"version":2,"groups":["未分组"],"items":[]}""".toByteArray(Charsets.UTF_8)
        externalFile.writeBytes(CryptoEngine.encrypt(payload, "correct-key".toCharArray()))

        assertThrows(IllegalArgumentException::class.java) {
            manager.prepareEncryptedVaultImport(
                externalFile.readBytes(),
                "wrong-key".toCharArray()
            )
        }
    }

    @Test
    fun createVault_withInitialDataAndDuplicateKey_throwsDuplicateMasterKeyException() {
        val localDir = tempFolder.newFolder("vaults_yaml_dup")
        val manager = VaultFileManager(localDir)
        manager.createVault("same-key".toCharArray())

        val importedYamlData = VaultData(
            groups = listOf("常用"),
            items = listOf(PasswordItem(group = "常用", name = "Example"))
        )
        assertThrows(DuplicateMasterKeyException::class.java) {
            manager.createVault("same-key".toCharArray(), importedYamlData)
        }
    }
}
