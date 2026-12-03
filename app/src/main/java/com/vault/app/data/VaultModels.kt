package com.vault.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

const val DEFAULT_GROUP_NAME = "未分组"

@Serializable
data class VaultData(
    val version: Int = 2,
    val groups: List<String> = listOf(DEFAULT_GROUP_NAME),
    val items: List<PasswordItem> = emptyList()
) {
    /**
     * Ensures DEFAULT_GROUP_NAME is always present and all item groups exist in [groups].
     */
    fun normalized(): VaultData {
        val orderedGroups = LinkedHashSet<String>()
        groups.map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { orderedGroups.add(it) }
        items.map { it.group.trim() }
            .filter { it.isNotEmpty() }
            .forEach { orderedGroups.add(it) }
        if (DEFAULT_GROUP_NAME !in orderedGroups) {
            orderedGroups.add(DEFAULT_GROUP_NAME)
        }

        val normalizedItems = items.map { item ->
            val cleanGroup = item.group.trim().ifEmpty { DEFAULT_GROUP_NAME }
            if (cleanGroup == item.group) item else item.copy(group = cleanGroup)
        }
        return copy(
            version = 2,
            groups = orderedGroups.toList(),
            items = normalizedItems
        )
    }
}

@Serializable
data class PasswordItem(
    val id: String = UUID.randomUUID().toString(),
    val group: String = DEFAULT_GROUP_NAME,
    val name: String,
    val account: String = "",
    val password: String = "",
    val url: String = "",
    val note: String = "",
    val updatedAt: String = ""
)

@Serializable
data class YamlVaultDocument(
    val version: Int = 2,
    @SerialName("exported_at")
    val exportedAt: String = "",
    val groups: List<YamlGroupBlock> = emptyList()
)

@Serializable
data class YamlGroupBlock(
    val name: String,
    val items: List<YamlPasswordEntry> = emptyList()
)

@Serializable
data class YamlPasswordEntry(
    val name: String,
    val account: String = "",
    val password: String = "",
    val url: String = "",
    val note: String = "",
    @SerialName("updated_at")
    val updatedAt: String = ""
)
