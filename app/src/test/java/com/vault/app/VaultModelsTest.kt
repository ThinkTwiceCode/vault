package com.vault.app

import com.vault.app.data.DEFAULT_GROUP_NAME
import com.vault.app.data.PasswordItem
import com.vault.app.data.VaultData
import org.junit.Assert.assertEquals
import org.junit.Test

class VaultModelsTest {

    @Test
    fun normalized_preservesCustomGroupOrderIncludingDefaultGroup() {
        val data = VaultData(
            groups = listOf("银行", DEFAULT_GROUP_NAME, "开发", "社交"),
            items = listOf(
                PasswordItem(id = "1", group = "开发", name = "GitHub"),
                PasswordItem(id = "2", group = "临时分组", name = "Temp")
            )
        )

        val normalized = data.normalized()
        assertEquals(
            listOf("银行", DEFAULT_GROUP_NAME, "开发", "社交", "临时分组"),
            normalized.groups
        )
    }

    @Test
    fun normalized_appendsDefaultGroupWhenMissing() {
        val data = VaultData(
            groups = listOf("开发", "银行"),
            items = emptyList()
        )

        val normalized = data.normalized()
        assertEquals(listOf("开发", "银行", DEFAULT_GROUP_NAME), normalized.groups)
    }
}
