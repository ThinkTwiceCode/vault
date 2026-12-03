package com.vault.app.data

import com.charleskorn.kaml.SingleLineStringStyle
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Converts between internal [VaultData] and group-aggregated YAML format.
 */
object YamlConverter {

    private val yaml = Yaml(
        configuration = YamlConfiguration(
            encodeDefaults = true,
            strictMode = false,
            singleLineStringStyle = SingleLineStringStyle.DoubleQuoted
        )
    )

    fun nowIsoTimestamp(): String {
        return OffsetDateTime.now()
            .truncatedTo(ChronoUnit.SECONDS)
            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
    }

    fun exportToYaml(vaultData: VaultData, exportedAt: String = nowIsoTimestamp()): String {
        val normalized = vaultData.normalized()
        val itemsByGroup = normalized.items.groupBy { it.group }

        val groupBlocks = normalized.groups.map { groupName ->
            val entries = itemsByGroup[groupName].orEmpty().map { item ->
                YamlPasswordEntry(
                    name = item.name,
                    account = item.account,
                    password = item.password,
                    url = item.url,
                    note = item.note,
                    updatedAt = item.updatedAt
                )
            }
            YamlGroupBlock(name = groupName, items = entries)
        }

        val doc = YamlVaultDocument(
            version = normalized.version,
            exportedAt = exportedAt,
            groups = groupBlocks
        )
        return yaml.encodeToString(doc)
    }

    fun importFromYaml(yamlText: String): VaultData {
        if (yamlText.isBlank()) {
            throw IllegalArgumentException("YAML 内容不能为空")
        }
        val doc = yaml.decodeFromString<YamlVaultDocument>(yamlText)
        if (doc.groups.isEmpty()) {
            throw IllegalArgumentException("未检测到有效的 groups 分组结构，请检查 YAML 格式")
        }
        val groupNames = LinkedHashSet<String>()
        val importedItems = mutableListOf<PasswordItem>()

        for (block in doc.groups) {
            val cleanGroup = block.name.trim().ifEmpty { DEFAULT_GROUP_NAME }
            groupNames.add(cleanGroup)
            for (entry in block.items) {
                val cleanName = entry.name.trim()
                if (cleanName.isEmpty()) continue
                importedItems.add(
                    PasswordItem(
                        id = UUID.randomUUID().toString(),
                        group = cleanGroup,
                        name = cleanName,
                        account = entry.account,
                        password = entry.password,
                        url = entry.url,
                        note = entry.note,
                        updatedAt = entry.updatedAt.ifBlank { nowIsoTimestamp() }
                    )
                )
            }
        }
        groupNames.add(DEFAULT_GROUP_NAME)

        return VaultData(
            version = 2,
            groups = groupNames.toList(),
            items = importedItems
        ).normalized()
    }
}
