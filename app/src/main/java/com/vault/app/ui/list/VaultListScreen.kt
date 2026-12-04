package com.vault.app.ui.list

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.vault.app.ui.components.VaultAlertDialog
import com.vault.app.ui.components.VaultDialogCancelButton
import com.vault.app.ui.components.VaultDialogConfirmButton
import com.vault.app.ui.components.VaultDialogFieldShape
import com.vault.app.ui.components.VaultDropdownMenu
import com.vault.app.ui.components.VaultMenuDivider
import com.vault.app.ui.components.VaultMenuItem
import com.vault.app.ui.components.VaultMenuSectionLabel
import com.vault.app.util.ClipboardHelper
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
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
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CompactSearchBar(
                        query = uiState.searchQuery,
                        onQueryChange = onSearchQueryChange,
                        placeholder = "搜索名称、账号或备注…",
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = onLockNow,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "立即锁定",
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (menuExpanded) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "菜单",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        VaultDropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            VaultMenuItem(
                                icon = Icons.Outlined.Folder,
                                text = "群组管理",
                                onClick = {
                                    menuExpanded = false
                                    groupOverlayExpanded = false
                                    onOpenGroupManagement()
                                }
                            )
                            VaultMenuDivider()
                            VaultMenuSectionLabel("备份与导入")
                            VaultMenuItem(
                                icon = Icons.Outlined.UploadFile,
                                text = "导出明文 YAML",
                                onClick = {
                                    menuExpanded = false
                                    onOpenYamlExport()
                                }
                            )
                            VaultMenuItem(
                                icon = Icons.Outlined.EnhancedEncryption,
                                text = "导出加密 .enc",
                                onClick = {
                                    menuExpanded = false
                                    exportEncLauncher.launch("vault_backup_${LocalDate.now()}.enc")
                                }
                            )
                            VaultMenuItem(
                                icon = Icons.Outlined.FileOpen,
                                text = "导入 .yaml 明文库",
                                onClick = {
                                    menuExpanded = false
                                    onOpenYamlImport()
                                }
                            )
                            VaultMenuItem(
                                icon = Icons.Outlined.Shield,
                                text = "导入 .enc 加密库",
                                onClick = {
                                    menuExpanded = false
                                    importEncLauncher.launch(arrayOf("*/*"))
                                }
                            )
                            VaultMenuDivider()
                            VaultMenuItem(
                                icon = Icons.Outlined.Key,
                                text = "修改当前库主密钥",
                                onClick = {
                                    menuExpanded = false
                                    showChangePasswordDialog = true
                                }
                            )
                            VaultMenuItem(
                                icon = Icons.Outlined.Info,
                                text = "版本功能说明",
                                trailingBadge = "v${uiState.appVersionName}",
                                onClick = {
                                    menuExpanded = false
                                    onOpenReleaseNotes()
                                }
                            )
                            VaultMenuItem(
                                icon = Icons.Outlined.Lock,
                                text = "立即锁定",
                                isDestructive = true,
                                onClick = {
                                    menuExpanded = false
                                    onLockNow()
                                }
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddItemClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新增密码")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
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

            LaunchedEffect(groups.size, query) {
                if (groups.size <= 5 || query.isNotEmpty()) {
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
                    // Lightweight compact group filter strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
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
                            item(key = "__all__") {
                                CompactGroupTab(
                                    label = "全部 ${allItems.size}",
                                    selected = uiState.selectedGroup == null && query.isEmpty(),
                                    onClick = {
                                        onSearchQueryChange("")
                                        onSelectGroup(null)
                                    }
                                )
                            }
                            items(visibleBarGroups, key = { it }) { group ->
                                val count = itemCounts[group] ?: 0
                                CompactGroupTab(
                                    label = "$group $count",
                                    selected = uiState.selectedGroup == group && query.isEmpty(),
                                    onClick = {
                                        onSearchQueryChange("")
                                        onSelectGroup(group)
                                    }
                                )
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
                        // Grouped collapsible view: each group header + its items form one unified card
                        val itemsByGroup = remember(allItems) { allItems.groupBy { it.group } }
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            groups.forEach { groupName ->
                                val groupItems = itemsByGroup[groupName].orEmpty()
                                if (groupItems.isNotEmpty()) {
                                    val isCollapsed = collapsedGroups[groupName] == true
                                    item(key = "group_card_$groupName") {
                                        UnifiedGroupCard(
                                            groupName = groupName,
                                            items = groupItems,
                                            collapsed = isCollapsed,
                                            onToggle = { collapsedGroups[groupName] = !isCollapsed },
                                            onItemClick = onItemClick,
                                            onCopyAccount = copyAccount,
                                            onCopyPassword = copyPassword
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Flat view (specific group or global search result) in a unified compact card
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 84.dp)
                        ) {
                            item(key = "flat_items_card") {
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
                                        filteredItems.forEachIndexed { index, item ->
                                            if (index > 0) {
                                                HorizontalDivider(
                                                    thickness = 0.5.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                                    modifier = Modifier.padding(horizontal = 12.dp)
                                                )
                                            }
                                            PasswordItemRow(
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
                        }
                    }
                }

                // Transparent tap-outside catcher (no dark scrim) when expanded
                if (groupOverlayExpanded) {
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

                // In-place floating panel without scrim divider (extracted outside ColumnScope for AnimatedVisibility)
                ExpandedGroupOverlayPanel(
                    visible = groupOverlayExpanded,
                    groups = groups,
                    itemCounts = itemCounts,
                    totalItemCount = allItems.size,
                    selectedGroup = uiState.selectedGroup,
                    hasMainSearchQuery = query.isNotEmpty(),
                    groupSearchQuery = groupSearchQuery,
                    onGroupSearchQueryChange = { groupSearchQuery = it },
                    onSelectGroup = { targetGroup ->
                        onSearchQueryChange("")
                        onSelectGroup(targetGroup)
                        groupOverlayExpanded = false
                        groupSearchQuery = ""
                    },
                    onCollapse = {
                        groupOverlayExpanded = false
                        groupSearchQuery = ""
                    }
                )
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
private fun CompactSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier.height(40.dp)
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
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = "清空搜索",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactGroupTab(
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

@Composable
private fun UnifiedGroupCard(
    groupName: String,
    items: List<PasswordItem>,
    collapsed: Boolean,
    onToggle: () -> Unit,
    onItemClick: (String) -> Unit,
    onCopyAccount: (PasswordItem) -> Unit,
    onCopyPassword: (PasswordItem) -> Unit
) {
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
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$groupName (${items.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (collapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                    contentDescription = if (collapsed) "展开" else "折叠",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (!collapsed) {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                    PasswordItemRow(
                        item = item,
                        showGroupBadge = false,
                        onClick = { onItemClick(item.id) },
                        onCopyAccount = { onCopyAccount(item) },
                        onCopyPassword = { onCopyPassword(item) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PasswordItemRow(
    item: PasswordItem,
    showGroupBadge: Boolean = false,
    onClick: () -> Unit,
    onCopyAccount: () -> Unit,
    onCopyPassword: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onCopyPassword
            )
            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showGroupBadge) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = item.group,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            if (item.account.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = item.account,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = item.note.replace('\n', ' '),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.account.isNotBlank()) {
            IconButton(
                onClick = onCopyAccount,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = "复制账号",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (item.password.isNotBlank()) {
            IconButton(
                onClick = onCopyPassword,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Key,
                    contentDescription = "复制密码",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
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

    VaultAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改当前库主密钥", fontWeight = FontWeight.SemiBold) },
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
                    shape = VaultDialogFieldShape,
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
                    shape = VaultDialogFieldShape,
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
            VaultDialogConfirmButton(
                text = "确认修改",
                onClick = {
                    when {
                        newKey.length < 4 -> localError = "主密钥长度至少 4 位"
                        newKey != confirmKey -> localError = "两次输入不一致"
                        else -> onConfirm(newKey.toCharArray())
                    }
                }
            )
        },
        dismissButton = {
            VaultDialogCancelButton(onClick = onDismiss)
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpandedGroupOverlayPanel(
    visible: Boolean,
    groups: List<String>,
    itemCounts: Map<String, Int>,
    totalItemCount: Int,
    selectedGroup: String?,
    hasMainSearchQuery: Boolean,
    groupSearchQuery: String,
    onGroupSearchQueryChange: (String) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onCollapse: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)
    ) {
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
                    CompactSearchBar(
                        query = groupSearchQuery,
                        onQueryChange = onGroupSearchQueryChange,
                        placeholder = "搜索群组 (${groups.size})…",
                        modifier = Modifier.weight(1f)
                    )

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
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (showAllChip) {
                                OverlayGroupPill(
                                    label = "全部 $totalItemCount",
                                    selected = selectedGroup == null && !hasMainSearchQuery,
                                    onClick = { onSelectGroup(null) }
                                )
                            }
                            filteredGroups.forEach { group ->
                                val count = itemCounts[group] ?: 0
                                OverlayGroupPill(
                                    label = "$group $count",
                                    selected = selectedGroup == group && !hasMainSearchQuery,
                                    onClick = { onSelectGroup(group) }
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
private fun OverlayGroupPill(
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
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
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
