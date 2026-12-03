package com.vault.app.ui.list

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vault.app.EncImportOutcome
import com.vault.app.VaultUiState
import com.vault.app.crypto.CryptoEngine
import com.vault.app.data.PasswordItem
import com.vault.app.ui.components.EncImportFlowDialog
import com.vault.app.util.ClipboardHelper
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VaultListScreen(
    uiState: VaultUiState,
    pendingMessage: String? = null,
    onConsumePendingMessage: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onItemClick: (String) -> Unit,
    onAddItemClick: () -> Unit,
    onOpenYamlExport: () -> Unit,
    onOpenYamlImport: () -> Unit,
    onReadActiveEncBytes: () -> ByteArray?,
    onStartEncImport: (ByteArray, CharArray, (Result<EncImportOutcome>) -> Unit) -> Unit,
    onConfirmEncMerge: ((Result<Int>) -> Unit) -> Unit,
    onCancelEncMerge: () -> Unit,
    onOpenGroupManagement: () -> Unit,
    onChangeMasterPassword: (CharArray, (Result<Unit>) -> Unit) -> Unit,
    onLockNow: () -> Unit,
    onOpenReleaseNotes: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(pendingMessage) {
        if (!pendingMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(pendingMessage)
            onConsumePendingMessage()
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    var groupOverlayExpanded by remember { mutableStateOf(false) }
    var groupSearchQuery by remember { mutableStateOf("") }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var pendingEncBytes by remember { mutableStateOf<ByteArray?>(null) }
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }

    BackHandler(enabled = groupOverlayExpanded) {
        groupOverlayExpanded = false
        groupSearchQuery = ""
    }

    // SAF: Export .enc file
    val exportEncLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = onReadActiveEncBytes()
            if (bytes == null) {
                scope.launch { snackbarHostState.showSnackbar("无法读取当前密码库文件") }
            } else {
                val ok = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.isSuccess
                scope.launch {
                    snackbarHostState.showSnackbar(if (ok) "加密库 .enc 导出成功" else "导出失败")
                }
            }
        }
    }

    // SAF: Import .enc file
    val importEncLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            when {
                bytes == null -> {
                    scope.launch { snackbarHostState.showSnackbar("无法读取 .enc 文件") }
                }
                !CryptoEngine.isValidHeader(bytes) -> {
                    scope.launch { snackbarHostState.showSnackbar("无效的加密库文件格式") }
                }
                else -> {
                    pendingEncBytes = bytes
                }
            }
        }
    }

    val query = uiState.searchQuery.trim()
    val allItems = uiState.vaultData.items
    val groups = uiState.vaultData.groups

    val filteredItems = remember(allItems, query, uiState.selectedGroup) {
        if (query.isNotEmpty()) {
            allItems.filter { item ->
                item.name.contains(query, ignoreCase = true) ||
                    item.account.contains(query, ignoreCase = true) ||
                    item.note.contains(query, ignoreCase = true)
            }
        } else if (uiState.selectedGroup != null) {
            allItems.filter { it.group == uiState.selectedGroup }
        } else {
            allItems
        }
    }

    val copyAccount: (PasswordItem) -> Unit = { item ->
        if (item.account.isNotEmpty()) {
            ClipboardHelper.copy(context, "账号", item.account, isSensitive = false, autoClear = false)
            scope.launch { snackbarHostState.showSnackbar("已复制账号") }
        } else {
            scope.launch { snackbarHostState.showSnackbar("该条目未填写账号") }
        }
    }

    val copyPassword: (PasswordItem) -> Unit = { item ->
        if (item.password.isNotEmpty()) {
            ClipboardHelper.copy(context, "密码", item.password, isSensitive = true, autoClear = true)
            scope.launch { snackbarHostState.showSnackbar("已复制密码（30秒后自动清空剪贴板）") }
        } else {
            scope.launch { snackbarHostState.showSnackbar("该条目未填写密码") }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Vault", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(onClick = onLockNow) {
                        Icon(Icons.Filled.Lock, contentDescription = "立即锁定")
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "菜单")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("群组管理") },
                                onClick = {
                                    menuExpanded = false
                                    groupOverlayExpanded = false
                                    onOpenGroupManagement()
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("导出明文 YAML") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenYamlExport()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("导出加密 .enc") },
                                onClick = {
                                    menuExpanded = false
                                    exportEncLauncher.launch("vault_backup_${LocalDate.now()}.enc")
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("导入 .yaml 明文库") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenYamlImport()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("导入 .enc 加密库") },
                                onClick = {
                                    menuExpanded = false
                                    importEncLauncher.launch(arrayOf("*/*"))
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("修改当前库主密钥") },
                                onClick = {
                                    menuExpanded = false
                                    showChangePasswordDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("版本功能说明 (v${uiState.appVersionName})") },
                                onClick = {
                                    menuExpanded = false
                                    onOpenReleaseNotes()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("立即锁定") },
                                onClick = {
                                    menuExpanded = false
                                    onLockNow()
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddItemClick) {
                Icon(Icons.Filled.Add, contentDescription = "新增密码")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search bar
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                placeholder = { Text("搜索名称、账号或备注…") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "清空搜索")
                        }
                    }
                }
            )

            val itemCounts = remember(allItems) { allItems.groupingBy { it.group }.eachCount() }
            val hasOverflowGroups = groups.size > 5
            val visibleBarGroups = remember(groups, uiState.selectedGroup) {
                when {
                    groups.size <= 5 -> groups
                    uiState.selectedGroup != null && uiState.selectedGroup !in groups.take(5) -> {
                        groups.take(4) + uiState.selectedGroup
                    }
                    else -> groups.take(5)
                }
            }

            LaunchedEffect(groups.size) {
                if (groups.size <= 5) {
                    groupOverlayExpanded = false
                    groupSearchQuery = ""
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Collapsed group filter bar: 【全部】 + at most 5 group buttons, plus expand button if > 5
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = if (hasOverflowGroups) 4.dp else 16.dp,
                                top = 6.dp,
                                bottom = 6.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "__all__") {
                                FilterChip(
                                    selected = uiState.selectedGroup == null && query.isEmpty(),
                                    onClick = {
                                        onSearchQueryChange("")
                                        onSelectGroup(null)
                                    },
                                    label = { Text("全部 (${allItems.size})") }
                                )
                            }
                            items(visibleBarGroups, key = { it }) { group ->
                                val count = itemCounts[group] ?: 0
                                FilterChip(
                                    selected = uiState.selectedGroup == group && query.isEmpty(),
                                    onClick = {
                                        onSearchQueryChange("")
                                        onSelectGroup(group)
                                    },
                                    label = { Text("$group ($count)") }
                                )
                            }
                        }

                        if (hasOverflowGroups) {
                            TextButton(
                                onClick = {
                                    groupSearchQuery = ""
                                    groupOverlayExpanded = true
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                Text("展开", maxLines = 1, softWrap = false)
                                Icon(
                                    imageVector = Icons.Filled.ExpandMore,
                                    contentDescription = "展开全部群组",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (filteredItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (query.isNotEmpty()) "未找到匹配的密码记录" else "暂无密码记录，点击右下角 + 新增",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (query.isEmpty() && uiState.selectedGroup == null) {
                        // Grouped collapsible view
                        val itemsByGroup = remember(allItems) { allItems.groupBy { it.group } }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            groups.forEach { groupName ->
                                val groupItems = itemsByGroup[groupName].orEmpty()
                                if (groupItems.isNotEmpty()) {
                                    val isCollapsed = collapsedGroups[groupName] == true
                                    item(key = "header_$groupName") {
                                        GroupSectionHeader(
                                            groupName = groupName,
                                            count = groupItems.size,
                                            collapsed = isCollapsed,
                                            onToggle = { collapsedGroups[groupName] = !isCollapsed }
                                        )
                                    }
                                    if (!isCollapsed) {
                                        items(groupItems, key = { it.id }) { item ->
                                            PasswordItemCard(
                                                item = item,
                                                onClick = { onItemClick(item.id) },
                                                onCopyAccount = { copyAccount(item) },
                                                onCopyPassword = { copyPassword(item) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Flat view (specific group or global search result)
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredItems, key = { it.id }) { item ->
                                PasswordItemCard(
                                    item = item,
                                    showGroupBadge = query.isNotEmpty(),
                                    onClick = { onItemClick(item.id) },
                                    onCopyAccount = { copyAccount(item) },
                                    onCopyPassword = { copyPassword(item) }
                                )
                            }
                        }
                    }
                }

                // In-place floating overlay for expanded groups & group search
                if (groupOverlayExpanded) {
                    val trimmedGroupQuery = groupSearchQuery.trim()
                    val filteredGroups = remember(groups, trimmedGroupQuery) {
                        if (trimmedGroupQuery.isEmpty()) {
                            groups
                        } else {
                            groups.filter { it.contains(trimmedGroupQuery, ignoreCase = true) }
                        }
                    }
                    val showAllChip = trimmedGroupQuery.isEmpty() ||
                        "全部".contains(trimmedGroupQuery, ignoreCase = true)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.25f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    groupOverlayExpanded = false
                                    groupSearchQuery = ""
                                }
                            )
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        tonalElevation = 6.dp,
                        shadowElevation = 10.dp,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = groupSearchQuery,
                                    onValueChange = { groupSearchQuery = it },
                                    placeholder = { Text("搜索群组 (${groups.size})…") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        if (groupSearchQuery.isNotEmpty()) {
                                            IconButton(onClick = { groupSearchQuery = "" }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Clear,
                                                    contentDescription = "清空群组搜索"
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                TextButton(
                                    onClick = {
                                        groupOverlayExpanded = false
                                        groupSearchQuery = ""
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Text("收起", maxLines = 1, softWrap = false)
                                    Icon(
                                        imageVector = Icons.Filled.ExpandLess,
                                        contentDescription = "收起全部群组",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (!showAllChip && filteredGroups.isEmpty()) {
                                Text(
                                    text = "未找到匹配的群组",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (showAllChip) {
                                            FilterChip(
                                                selected = uiState.selectedGroup == null && query.isEmpty(),
                                                onClick = {
                                                    onSearchQueryChange("")
                                                    onSelectGroup(null)
                                                    groupOverlayExpanded = false
                                                    groupSearchQuery = ""
                                                },
                                                label = { Text("全部 (${allItems.size})") }
                                            )
                                        }
                                        filteredGroups.forEach { group ->
                                            val count = itemCounts[group] ?: 0
                                            FilterChip(
                                                selected = uiState.selectedGroup == group && query.isEmpty(),
                                                onClick = {
                                                    onSearchQueryChange("")
                                                    onSelectGroup(group)
                                                    groupOverlayExpanded = false
                                                    groupSearchQuery = ""
                                                },
                                                label = { Text("$group ($count)") }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChangePasswordDialog) {
        ChangeMasterPasswordDialog(
            onConfirm = { newPass ->
                onChangeMasterPassword(newPass) { result ->
                    newPass.fill('\u0000')
                    result.onSuccess {
                        showChangePasswordDialog = false
                        scope.launch { snackbarHostState.showSnackbar("当前库主密钥已更新") }
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar(err.message ?: "修改失败") }
                    }
                }
            },
            onDismiss = { showChangePasswordDialog = false }
        )
    }

    EncImportFlowDialog(
        pendingBytes = pendingEncBytes,
        isBusy = uiState.isBusy,
        onSubmitPassword = onStartEncImport,
        onConfirmMerge = onConfirmEncMerge,
        onCancelMerge = onCancelEncMerge,
        onImportedAsNew = {
            pendingEncBytes = null
            scope.launch { snackbarHostState.showSnackbar("加密库已导入，锁定后可用对应主密钥解锁") }
        },
        onMerged = { count ->
            pendingEncBytes = null
            scope.launch { snackbarHostState.showSnackbar("已将 $count 条记录合并到对应密码库") }
        },
        onDismiss = { pendingEncBytes = null }
    )
}

@Composable
private fun GroupSectionHeader(
    groupName: String,
    count: Int,
    collapsed: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$groupName ($count)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Icon(
                imageVector = if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                contentDescription = if (collapsed) "展开" else "折叠",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PasswordItemCard(
    item: PasswordItem,
    showGroupBadge: Boolean = false,
    onClick: () -> Unit,
    onCopyAccount: () -> Unit,
    onCopyPassword: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onCopyPassword
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showGroupBadge) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = item.group,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (item.account.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.account,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.note.replace('\n', ' '),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (item.account.isNotBlank()) {
                IconButton(onClick = onCopyAccount) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = "复制账号",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (item.password.isNotBlank()) {
                IconButton(onClick = onCopyPassword) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = "复制密码",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangeMasterPasswordDialog(
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    var newKey by remember { mutableStateOf("") }
    var confirmKey by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改当前库主密钥") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = newKey,
                    onValueChange = {
                        newKey = it
                        localError = null
                    },
                    label = { Text("新主密钥（至少 4 位）") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmKey,
                    onValueChange = {
                        confirmKey = it
                        localError = null
                    },
                    label = { Text("确认新主密钥") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (localError != null) {
                    Text(
                        text = localError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        newKey.length < 4 -> localError = "主密钥长度至少 4 位"
                        newKey != confirmKey -> localError = "两次输入不一致"
                        else -> onConfirm(newKey.toCharArray())
                    }
                }
            ) { Text("确认修改") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
