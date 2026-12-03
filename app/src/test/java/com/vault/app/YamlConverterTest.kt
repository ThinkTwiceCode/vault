package com.vault.app

import com.vault.app.data.DEFAULT_GROUP_NAME
import com.vault.app.data.PasswordItem
import com.vault.app.data.VaultData
import com.vault.app.data.YamlConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YamlConverterTest {

    @Test
    fun exportAndImportYaml_preservesGroupsAndItemsLosslessly() {
        val original = VaultData(
            version = 2,
            groups = listOf("开发运维", "金融银行", DEFAULT_GROUP_NAME),
            items = listOf(
                PasswordItem(
                    group = "开发运维",
                    name = "GitHub",
                    account = "dev@example.com",
                    password = "P@ssw0rd!Example",
                    url = "https://github.com",
                    note = "开启 2FA，恢复码存放在本地",
                    updatedAt = "2026-12-03T18:00:00+08:00"
                ),
                PasswordItem(
                    group = "金融银行",
                    name = "招行一卡通",
                    account = "6225****1234",
                    password = "******",
                    url = "",
                    note = "取款密码",
                    updatedAt = "2026-12-03T18:10:00+08:00"
                )
            )
        )

        val yaml = YamlConverter.exportToYaml(original, exportedAt = "2026-12-03T19:20:00+08:00")
        assertTrue(yaml.contains("version: 2"))
        assertTrue(yaml.contains("exported_at: \"2026-12-03T19:20:00+08:00\""))
        assertTrue(yaml.contains("开发运维"))
        assertTrue(yaml.contains("金融银行"))

        val restored = YamlConverter.importFromYaml(yaml)
        assertEquals(3, restored.groups.size)
        assertEquals(2, restored.items.size)

        val github = restored.items.first { it.name == "GitHub" }
        assertEquals("开发运维", github.group)
        assertEquals("dev@example.com", github.account)
        assertEquals("P@ssw0rd!Example", github.password)
        assertEquals("https://github.com", github.url)
        assertEquals("开启 2FA，恢复码存放在本地", github.note)
    }

    @Test
    fun importFromYaml_editedMinimalYaml_fillsDefaults() {
        val pastedYaml = """
            version: 2
            groups:
            - name: "常用账号"
              items:
              - name: "邮箱"
                account: "me@example.com"
                password: "secret"
        """.trimIndent()

        val restored = YamlConverter.importFromYaml(pastedYaml)
        assertTrue(restored.groups.contains("常用账号"))
        assertTrue(restored.groups.contains(DEFAULT_GROUP_NAME))
        assertEquals(1, restored.items.size)
        val item = restored.items.first()
        assertEquals("常用账号", item.group)
        assertEquals("邮箱", item.name)
        assertEquals("me@example.com", item.account)
        assertEquals("secret", item.password)
        assertTrue(item.updatedAt.isNotBlank())
    }

    @Test
    fun importFromYaml_blankOrMissingGroups_throwsException() {
        assertThrows(IllegalArgumentException::class.java) {
            YamlConverter.importFromYaml("   \n  ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            YamlConverter.importFromYaml("version: 2\nfoo: bar")
        }
    }
}
