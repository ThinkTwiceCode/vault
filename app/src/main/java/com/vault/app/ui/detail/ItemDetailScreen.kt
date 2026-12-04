package com.vault.app.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.vault.app.ui.components.VaultAlertDialog
import com.vault.app.ui.components.VaultDialogCancelButton
import com.vault.app.ui.components.VaultDialogConfirmButton
import com.vault.app.ui.components.VaultDialogFieldShape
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
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!isEditing) {
                // View mode: clean unified bordered detail card matching list card style
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "群组",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = group,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                        }

                        DetailFieldRow(
                            label = "名称",
                            value = name,
                            onCopy = if (name.isNotEmpty()) ({ copyField("名称", name, false) }) else null
                        )

                        if (account.isNotBlank()) {
                            DetailRowDivider()
                            DetailFieldRow(
                                label = "账号",
                                value = account,
                                onCopy = { copyField("账号", account, false) }
                            )
                        }

                        if (password.isNotEmpty()) {
                            DetailRowDivider()
                            DetailFieldRow(
                                label = "密码",
                                value = if (passwordVisible) password else "•".repeat(password.length.coerceIn(6, 16)),
                                isMonospace = passwordVisible,
                                extraActions = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onCopy = { copyField("密码", password, true) }
                            )
                        }

                        if (url.isNotBlank()) {
                            DetailRowDivider()
                            DetailFieldRow(
                                label = "网址",
                                value = url,
                                extraActions = {
                                    IconButton(
                                        onClick = { openUrlInBrowser(url) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.OpenInBrowser,
                                            contentDescription = "打开网址",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                onCopy = { copyField("网址", url, false) }
                            )
                        }

                        if (note.isNotBlank()) {
                            DetailRowDivider()
                            DetailFieldRow(
                                label = "备注",
                                value = note,
                                onCopy = { copyField("备注", note, false) }
                            )
                        }
                    }
                }
            } else {
                // Edit / Create mode: unified 12dp rounded OutlinedTextFields & matching dropdown menu
                ExposedDropdownMenuBox(
                    expanded = groupMenuExpanded,
                    onExpandedChange = { groupMenuExpanded = !groupMenuExpanded }
                ) {
                    OutlinedTextField(
                        value = group,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("群组") },
                        shape = VaultDialogFieldShape,
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupMenuExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = groupMenuExpanded,
                        onDismissRequest = { groupMenuExpanded = false },
                        shape = RoundedCornerShape(14.dp),
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        shadowElevation = 6.dp,
                        border = BorderStroke(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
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
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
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
                    isError = nameError,
                    label = { Text("名称 *") },
                    singleLine = true,
                    shape = VaultDialogFieldShape,
                    trailingIcon = {
                        if (name.isNotEmpty()) {
                            IconButton(
                                onClick = { copyField("名称", name, false) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = "复制名称",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Account
                OutlinedTextField(
                    value = account,
                    onValueChange = { account = it },
                    label = { Text("账号") },
                    singleLine = true,
                    shape = VaultDialogFieldShape,
                    trailingIcon = {
                        if (account.isNotEmpty()) {
                            IconButton(
                                onClick = { copyField("账号", account, false) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = "复制账号",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Password with compact 36dp visibility toggle, generator, and sensitive copy
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("密码") },
                    singleLine = true,
                    shape = VaultDialogFieldShape,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            IconButton(
                                onClick = { showGeneratorDialog = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Casino,
                                    contentDescription = "生成强密码",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (password.isNotEmpty()) {
                                IconButton(
                                    onClick = { copyField("密码", password, true) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "复制密码",
                                        modifier = Modifier.size(18.dp)
                                    )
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
                    label = { Text("网址") },
                    singleLine = true,
                    shape = VaultDialogFieldShape,
                    trailingIcon = {
                        if (url.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                IconButton(
                                    onClick = { openUrlInBrowser(url) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.OpenInBrowser,
                                        contentDescription = "打开网址",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { copyField("网址", url, false) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "复制网址",
                                        modifier = Modifier.size(18.dp)
                                    )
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
                    label = { Text("备注") },
                    minLines = 3,
                    maxLines = 8,
                    shape = VaultDialogFieldShape,
                    trailingIcon = {
                        if (note.isNotBlank()) {
                            IconButton(
                                onClick = { copyField("备注", note, false) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = "复制备注",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (existingItem != null && existingItem.updatedAt.isNotBlank()) {
                Text(
                    text = "最后更新：${existingItem.updatedAt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showNewGroupDialog) {
        var customGroupInput by remember { mutableStateOf("") }
        VaultAlertDialog(
            onDismissRequest = { showNewGroupDialog = false },
            title = { Text("新建群组", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = customGroupInput,
                    onValueChange = { customGroupInput = it },
                    label = { Text("群组名称") },
                    singleLine = true,
                    shape = VaultDialogFieldShape,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                VaultDialogConfirmButton(
                    text = "确定",
                    enabled = customGroupInput.trim().isNotEmpty(),
                    onClick = {
                        val trimmed = customGroupInput.trim()
                        if (trimmed.isNotEmpty()) {
                            group = trimmed
                            showNewGroupDialog = false
                        }
                    }
                )
            },
            dismissButton = {
                VaultDialogCancelButton(onClick = { showNewGroupDialog = false })
            }
        )
    }

    if (showDeleteConfirm && existingItem != null) {
        VaultAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("确认删除", fontWeight = FontWeight.SemiBold) },
            text = { Text("确定要永久删除「${existingItem.name}」吗？此操作无法撤销。") },
            confirmButton = {
                VaultDialogConfirmButton(
                    text = "删除",
                    isDestructive = true,
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingItem.id)
                    }
                )
            },
            dismissButton = {
                VaultDialogCancelButton(onClick = { showDeleteConfirm = false })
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
private fun DetailRowDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

@Composable
private fun DetailFieldRow(
    label: String,
    value: String,
    isMonospace: Boolean = false,
    extraActions: (@Composable () -> Unit)? = null,
    onCopy: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        if (extraActions != null) {
            extraActions()
        }
        if (onCopy != null) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "复制$label",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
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

    VaultAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("随机强密码生成器", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = preview,
                    onValueChange = {},
                    readOnly = true,
                    shape = VaultDialogFieldShape,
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
            VaultDialogConfirmButton(
                text = "填入密码",
                onClick = { onUsePassword(preview) }
            )
        },
        dismissButton = {
            VaultDialogCancelButton(onClick = onDismiss)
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
