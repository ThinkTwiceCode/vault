package com.vault.app.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var groupOverlayExpanded by remember { mutableStateOf(false) }
    var groupSearchQuery by remember { mutableStateOf("") }
    var showNewGroupDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showGeneratorDialog by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    val allSelectableGroups = remember(availableGroups, group) {
        if (group.isNotBlank() && group !in availableGroups) {
            availableGroups + group
        } else {
            availableGroups
        }
    }
    val hasOverflowGroups = allSelectableGroups.size > 5
    val visibleBarGroups = remember(allSelectableGroups, group) {
        when {
            allSelectableGroups.size <= 5 -> allSelectableGroups
            group !in allSelectableGroups.take(5) -> allSelectableGroups.take(4) + group
            else -> allSelectableGroups.take(5)
        }
    }

    LaunchedEffect(isEditing, allSelectableGroups.size) {
        if (!isEditing || allSelectableGroups.size <= 5) {
            groupOverlayExpanded = false
            groupSearchQuery = ""
        }
    }

    BackHandler(enabled = groupOverlayExpanded) {
        groupOverlayExpanded = false
        groupSearchQuery = ""
    }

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
                        Button(
                            onClick = {
                                if (name.isBlank()) {
                                    nameError = true
                                    scope.launch { snackbarHostState.showSnackbar("请填写名称") }
                                } else {
                                    groupOverlayExpanded = false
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
                            },
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .height(34.dp)
                        ) {
                            Text("保存", style = MaterialTheme.typography.labelLarge)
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (isEditing) {
                    // Horizontal lightweight group selector strip matching VaultListScreen
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = if (hasOverflowGroups) 4.dp else 14.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(visibleBarGroups, key = { it }) { option ->
                                DetailGroupTab(
                                    label = option,
                                    selected = group == option,
                                    onClick = {
                                        group = option
                                        groupOverlayExpanded = false
                                        groupSearchQuery = ""
                                    }
                                )
                            }
                            item(key = "__new_group__") {
                                Surface(
                                    onClick = {
                                        groupOverlayExpanded = false
                                        showNewGroupDialog = true
                                    },
                                    shape = RoundedCornerShape(15.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = "新建",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        if (hasOverflowGroups) {
                            Surface(
                                onClick = {
                                    groupSearchQuery = ""
                                    groupOverlayExpanded = true
                                },
                                shape = RoundedCornerShape(15.dp),
                                color = Color.Transparent,
                                modifier = Modifier.padding(end = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "展开",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.ExpandMore,
                                        contentDescription = "展开全部群组",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!isEditing) {
                            // View mode: clean unified bordered detail card
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    0.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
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
                                            value = if (passwordVisible) {
                                                password
                                            } else {
                                                "•".repeat(password.length.coerceIn(6, 16))
                                            },
                                            isMonospace = passwordVisible,
                                            extraActions = {
                                                IconButton(
                                                    onClick = { passwordVisible = !passwordVisible },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (passwordVisible) {
                                                            Icons.Filled.VisibilityOff
                                                        } else {
                                                            Icons.Filled.Visibility
                                                        },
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
                            // Edit / Create mode: unified bordered form card matching view mode
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(
                                    0.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    DetailEditableRow(
                                        label = "名称 *",
                                        value = name,
                                        onValueChange = {
                                            name = it
                                            nameError = false
                                        },
                                        placeholder = "必填，例如 GitHub",
                                        isError = nameError,
                                        trailingActions = {
                                            if (name.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { copyField("名称", name, false) },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Filled.ContentCopy,
                                                        contentDescription = "复制名称",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    )

                                    DetailRowDivider()

                                    DetailEditableRow(
                                        label = "账号",
                                        value = account,
                                        onValueChange = { account = it },
                                        placeholder = "输入用户名、邮箱或手机号",
                                        trailingActions = {
                                            if (account.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { copyField("账号", account, false) },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Filled.ContentCopy,
                                                        contentDescription = "复制账号",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    )

                                    DetailRowDivider()

                                    DetailEditableRow(
                                        label = "密码",
                                        value = password,
                                        onValueChange = { password = it },
                                        placeholder = "输入密码或点击右侧生成",
                                        isMonospace = passwordVisible && password.isNotEmpty(),
                                        visualTransformation = if (passwordVisible) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        trailingActions = {
                                            IconButton(
                                                onClick = { showGeneratorDialog = true },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.Casino,
                                                    contentDescription = "生成强密码",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { passwordVisible = !passwordVisible },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (passwordVisible) {
                                                        Icons.Filled.VisibilityOff
                                                    } else {
                                                        Icons.Filled.Visibility
                                                    },
                                                    contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    )

                                    DetailRowDivider()

                                    DetailEditableRow(
                                        label = "网址",
                                        value = url,
                                        onValueChange = { url = it },
                                        placeholder = "https://example.com",
                                        trailingActions = {
                                            if (url.isNotBlank()) {
                                                IconButton(
                                                    onClick = { openUrlInBrowser(url) },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Filled.OpenInBrowser,
                                                        contentDescription = "打开网址",
                                                        tint = MaterialTheme.colorScheme.primary,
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
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    )

                                    DetailRowDivider()

                                    DetailEditableRow(
                                        label = "备注",
                                        value = note,
                                        onValueChange = { note = it },
                                        placeholder = "添加备注信息…",
                                        singleLine = false,
                                        minLines = 3,
                                        maxLines = 8,
                                        trailingAlignment = Alignment.Top,
                                        trailingActions = {
                                            if (note.isNotBlank()) {
                                                IconButton(
                                                    onClick = { copyField("备注", note, false) },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Filled.ContentCopy,
                                                        contentDescription = "复制备注",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
                            }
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

                    // Transparent tap-outside catcher when group overlay is open
                    if (isEditing && groupOverlayExpanded) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        groupOverlayExpanded = false
                                        groupSearchQuery = ""
                                    }
                                )
                        )
                    }

                    // In-place floating group picker panel matching VaultListScreen
                    DetailGroupOverlayPanel(
                        visible = isEditing && groupOverlayExpanded,
                        groups = allSelectableGroups,
                        selectedGroup = group,
                        searchQuery = groupSearchQuery,
                        onSearchQueryChange = { groupSearchQuery = it },
                        onSelectGroup = { targetGroup ->
                            group = targetGroup
                            groupOverlayExpanded = false
                            groupSearchQuery = ""
                        },
                        onCreateNewGroup = {
                            groupOverlayExpanded = false
                            groupSearchQuery = ""
                            showNewGroupDialog = true
                        },
                        onCollapse = {
                            groupOverlayExpanded = false
                            groupSearchQuery = ""
                        }
                    )
                }
            }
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
private fun DetailGroupTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            Color.Transparent
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailGroupOverlayPanel(
    visible: Boolean,
    groups: List<String>,
    selectedGroup: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
    onCreateNewGroup: () -> Unit,
    onCollapse: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)
    ) {
        val trimmedQuery = searchQuery.trim()
        val filteredGroups = remember(groups, trimmedQuery) {
            if (trimmedQuery.isEmpty()) {
                groups
            } else {
                groups.filter { it.contains(trimmedQuery, ignoreCase = true) }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            tonalElevation = 0.dp,
            shadowElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                0.5.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "搜索群组 (${groups.size})…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = "清空群组搜索",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        onClick = onCollapse,
                        shape = RoundedCornerShape(15.dp),
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "收起",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.Filled.ExpandLess,
                                contentDescription = "收起全部群组",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredGroups.forEach { option ->
                            val isSelected = selectedGroup == option
                            Surface(
                                onClick = { onSelectGroup(option) },
                                shape = RoundedCornerShape(15.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                }
                            ) {
                                Text(
                                    text = option,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onCreateNewGroup,
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "新建群组",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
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
private fun DetailEditableRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean = false,
    isMonospace: Boolean = false,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingAlignment: Alignment.Vertical = Alignment.CenterVertically,
    trailingActions: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = trailingAlignment
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                fontWeight = if (isError) FontWeight.SemiBold else FontWeight.Normal
            )
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isError) {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        },
                        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    minLines = minLines,
                    maxLines = maxLines,
                    visualTransformation = visualTransformation,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default
                    ),
                    cursorBrush = SolidColor(
                        if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (trailingActions != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                trailingActions()
            }
        }
    }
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
