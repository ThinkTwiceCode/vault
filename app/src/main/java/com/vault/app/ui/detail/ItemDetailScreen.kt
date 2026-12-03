package com.vault.app.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vault.app.data.DEFAULT_GROUP_NAME
import com.vault.app.data.PasswordItem
import com.vault.app.util.ClipboardHelper
import com.vault.app.util.PasswordGenerator
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    existingItem: PasswordItem?,
    availableGroups: List<String>,
    onSave: (PasswordItem) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isNew = existingItem == null
    var isEditing by remember { mutableStateOf(isNew) }

    var group by remember { mutableStateOf(existingItem?.group ?: DEFAULT_GROUP_NAME) }
    var name by remember { mutableStateOf(existingItem?.name ?: "") }
    var account by remember { mutableStateOf(existingItem?.account ?: "") }
    var password by remember { mutableStateOf(existingItem?.password ?: "") }
    var url by remember { mutableStateOf(existingItem?.url ?: "") }
    var note by remember { mutableStateOf(existingItem?.note ?: "") }

    var passwordVisible by remember { mutableStateOf(false) }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showGeneratorDialog by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    val copyField: (String, String, Boolean) -> Unit = { label, value, sensitive ->
        if (value.isNotEmpty()) {
            ClipboardHelper.copy(
                context = context,
                label = label,
                text = value,
                isSensitive = sensitive,
                autoClear = sensitive
            )
            val msg = if (sensitive) "已复制$label（30秒后自动清空剪贴板）" else "已复制$label"
            scope.launch { snackbarHostState.showSnackbar(msg) }
        }
    }

    val openUrlInBrowser: (String) -> Unit = { rawUrl ->
        val trimmed = rawUrl.trim()
        if (trimmed.isNotEmpty()) {
            val normalized = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
            runCatching { context.startActivity(intent) }.onFailure {
                scope.launch { snackbarHostState.showSnackbar("无法打开该网址") }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            isNew -> "新增密码"
                            isEditing -> "编辑密码"
                            else -> "密码详情"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(
                            onClick = {
                                if (name.isBlank()) {
                                    nameError = true
                                    scope.launch { snackbarHostState.showSnackbar("请填写名称") }
                                } else {
                                    val savedItem = PasswordItem(
                                        id = existingItem?.id ?: UUID.randomUUID().toString(),
                                        group = group.ifBlank { DEFAULT_GROUP_NAME },
                                        name = name.trim(),
                                        account = account.trim(),
                                        password = password,
                                        url = url.trim(),
                                        note = note.trim()
                                    )
                                    onSave(savedItem)
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = "保存")
                        }
                    } else {
                        IconButton(onClick = { isEditing = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "编辑")
                        }
                        if (existingItem != null) {
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "删除",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Group dropdown
            ExposedDropdownMenuBox(
                expanded = groupMenuExpanded && isEditing,
                onExpandedChange = { if (isEditing) groupMenuExpanded = !groupMenuExpanded }
            ) {
                OutlinedTextField(
                    value = group,
                    onValueChange = {},
                    readOnly = true,
                    enabled = isEditing,
                    label = { Text("群组") },
                    trailingIcon = {
                        if (isEditing) {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupMenuExpanded)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = groupMenuExpanded && isEditing,
                    onDismissRequest = { groupMenuExpanded = false }
                ) {
                    availableGroups.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                group = option
                                groupMenuExpanded = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "+ 新建群组",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        onClick = {
                            groupMenuExpanded = false
                            showNewGroupDialog = true
                        }
                    )
                }
            }

            // Name (required)
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    nameError = false
                },
                readOnly = !isEditing,
                isError = nameError,
                label = { Text("名称 *") },
                singleLine = true,
                trailingIcon = {
                    if (name.isNotEmpty()) {
                        IconButton(onClick = { copyField("名称", name, false) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "复制名称")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Account
            OutlinedTextField(
                value = account,
                onValueChange = { account = it },
                readOnly = !isEditing,
                label = { Text("账号") },
                singleLine = true,
                trailingIcon = {
                    if (account.isNotEmpty()) {
                        IconButton(onClick = { copyField("账号", account, false) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "复制账号")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Password with visibility toggle, generator, and sensitive copy
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                readOnly = !isEditing,
                label = { Text("密码") },
                singleLine = true,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isEditing) {
                            IconButton(onClick = { showGeneratorDialog = true }) {
                                Icon(Icons.Filled.Casino, contentDescription = "生成强密码")
                            }
                        }
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "隐藏密码" else "显示密码"
                            )
                        }
                        if (password.isNotEmpty()) {
                            IconButton(onClick = { copyField("密码", password, true) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "复制密码")
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // URL with external browser button + copy
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                readOnly = !isEditing,
                label = { Text("网址") },
                singleLine = true,
                trailingIcon = {
                    if (url.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { openUrlInBrowser(url) }) {
                                Icon(Icons.Filled.OpenInBrowser, contentDescription = "打开网址")
                            }
                            IconButton(onClick = { copyField("网址", url, false) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "复制网址")
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Note (multi-line)
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                readOnly = !isEditing,
                label = { Text("备注") },
                minLines = 3,
                maxLines = 8,
                trailingIcon = {
                    if (note.isNotBlank()) {
                        IconButton(onClick = { copyField("备注", note, false) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "复制备注")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (existingItem != null && existingItem.updatedAt.isNotBlank()) {
                Text(
                    text = "最后更新：${existingItem.updatedAt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showNewGroupDialog) {
        var customGroupInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            title = { Text("新建群组") },
            text = {
                OutlinedTextField(
                    value = customGroupInput,
                    onValueChange = { customGroupInput = it },
                    label = { Text("群组名称") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = customGroupInput.trim()
                        if (trimmed.isNotEmpty()) {
                            group = trimmed
                            showNewGroupDialog = false
                        }
                    }
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showNewGroupDialog = false }) { Text("取消") }
            }
        )
    }

    if (showDeleteConfirm && existingItem != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除") },
            text = { Text("确定要永久删除「${existingItem.name}」吗？此操作无法撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingItem.id)
                    }
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }

    if (showGeneratorDialog) {
        PasswordGeneratorDialog(
            onUsePassword = { generated ->
                password = generated
                passwordVisible = true
                showGeneratorDialog = false
            },
            onDismiss = { showGeneratorDialog = false }
        )
    }
}

@Composable
private fun PasswordGeneratorDialog(
    onUsePassword: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var length by remember { mutableFloatStateOf(16f) }
    var useLower by remember { mutableStateOf(true) }
    var useUpper by remember { mutableStateOf(true) }
    var useDigits by remember { mutableStateOf(true) }
    var useSymbols by remember { mutableStateOf(true) }

    var preview by remember {
        mutableStateOf(
            PasswordGenerator.generate(16, useLower, useUpper, useDigits, useSymbols)
        )
    }

    val regenerate: () -> Unit = {
        preview = PasswordGenerator.generate(
            length = length.roundToInt(),
            includeLower = useLower,
            includeUpper = useUpper,
            includeDigits = useDigits,
            includeSymbols = useSymbols
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("随机强密码生成器") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = preview,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                    trailingIcon = {
                        IconButton(onClick = regenerate) {
                            Icon(Icons.Filled.Casino, contentDescription = "重新生成")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("长度：${length.roundToInt()} 位", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = length,
                    onValueChange = {
                        length = it
                        regenerate()
                    },
                    valueRange = 8f..32f,
                    steps = 23
                )

                OptionCheckRow("小写字母 (a-z)", useLower) { useLower = it; regenerate() }
                OptionCheckRow("大写字母 (A-Z)", useUpper) { useUpper = it; regenerate() }
                OptionCheckRow("数字 (0-9)", useDigits) { useDigits = it; regenerate() }
                OptionCheckRow("特殊符号 (!@#$...)", useSymbols) { useSymbols = it; regenerate() }
            }
        },
        confirmButton = {
            TextButton(onClick = { onUsePassword(preview) }) { Text("填入密码") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun OptionCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}
