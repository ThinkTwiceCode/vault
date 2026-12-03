package com.vault.app.ui.groups

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.vault.app.data.DEFAULT_GROUP_NAME
import com.vault.app.data.PasswordItem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupManagementScreen(
    groups: List<String>,
    items: List<PasswordItem>,
    isBusy: Boolean,
    onAddGroup: (String, (Result<Unit>) -> Unit) -> Unit,
    onRenameGroup: (String, String, (Result<Unit>) -> Unit) -> Unit,
    onDeleteGroup: (String, (Result<Unit>) -> Unit) -> Unit,
    onReorderGroups: (List<String>, (Result<Unit>) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val itemCounts = remember(items) {
        items.groupingBy { it.group }.eachCount()
    }

    var newGroupName by remember { mutableStateOf("") }
    var renamingGroup by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deletingGroup by remember { mutableStateOf<String?>(null) }

    var localGroups by remember { mutableStateOf(groups) }
    var draggedKey by remember { mutableStateOf<String?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(groups) {
        if (draggedKey == null) {
            localGroups = groups
        }
    }

    val latestLocalGroups by rememberUpdatedState(localGroups)
    val latestOriginalGroups by rememberUpdatedState(groups)

    var listRootRect by remember { mutableStateOf<Rect?>(null) }
    val handleRects = remember { mutableMapOf<String, Rect>() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("群组管理", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newGroupName,
                    onValueChange = { newGroupName = it },
                    placeholder = { Text("输入新群组名称") },
                    singleLine = true,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = !isBusy && newGroupName.isNotBlank(),
                    onClick = {
                        val candidate = newGroupName.trim()
                        onAddGroup(candidate) { res ->
                            res.onSuccess {
                                newGroupName = ""
                            }.onFailure { err ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(err.message ?: "添加群组失败")
                                }
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("添加")
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "按住并拖动左侧 ≡ 手柄可调整群组顺序；密码列表页将默认优先展示前 5 个群组。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        listRootRect = coords.boundsInRoot()
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            val hitKey = handleRects.entries.firstOrNull { (_, rect) ->
                                rect.contains(down.position)
                            }?.key ?: return@awaitEachGesture

                            down.consume()
                            draggedKey = hitKey
                            draggingOffsetY = 0f

                            try {
                                val pointerId = down.id
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    val dy = change.positionChange().y
                                    if (dy != 0f) {
                                        change.consume()
                                        draggingOffsetY += dy

                                        val currentList = latestLocalGroups
                                        val currentIndex = currentList.indexOf(hitKey)
                                        if (currentIndex != -1) {
                                            val visibleInfos = listState.layoutInfo.visibleItemsInfo
                                            val draggedInfo = visibleInfos.firstOrNull { it.key == hitKey }
                                            if (draggedInfo != null) {
                                                val draggedCenterY =
                                                    draggedInfo.offset + draggedInfo.size / 2f + draggingOffsetY
                                                val targetInfo = when {
                                                    dy > 0f && currentIndex < currentList.lastIndex -> {
                                                        visibleInfos
                                                            .firstOrNull { it.index == currentIndex + 1 }
                                                            ?.takeIf { next -> draggedCenterY > next.offset }
                                                    }
                                                    dy < 0f && currentIndex > 0 -> {
                                                        visibleInfos
                                                            .firstOrNull { it.index == currentIndex - 1 }
                                                            ?.takeIf { prev -> draggedCenterY < prev.offset + prev.size }
                                                    }
                                                    else -> null
                                                }

                                                if (targetInfo != null) {
                                                    val mutable = currentList.toMutableList()
                                                    val moved = mutable.removeAt(currentIndex)
                                                    mutable.add(targetInfo.index, moved)
                                                    localGroups = mutable
                                                    draggingOffsetY -= (targetInfo.offset - draggedInfo.offset)
                                                }

                                                val viewportStart = listState.layoutInfo.viewportStartOffset.toFloat()
                                                val viewportEnd = listState.layoutInfo.viewportEndOffset.toFloat()
                                                val draggedTop = draggedInfo.offset + draggingOffsetY
                                                val draggedBottom = draggedTop + draggedInfo.size
                                                val edgeZone = 72f
                                                val autoScroll = when {
                                                    draggedBottom > viewportEnd - edgeZone && listState.canScrollForward -> 14f
                                                    draggedTop < viewportStart + edgeZone && listState.canScrollBackward -> -14f
                                                    else -> 0f
                                                }
                                                if (autoScroll != 0f) {
                                                    scope.launch {
                                                        val scrolled = listState.scrollBy(autoScroll)
                                                        if (draggedKey == hitKey) {
                                                            draggingOffsetY += scrolled
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } finally {
                                val finalOrder = latestLocalGroups
                                draggedKey = null
                                draggingOffsetY = 0f
                                if (finalOrder != latestOriginalGroups) {
                                    onReorderGroups(finalOrder) { res ->
                                        res.onFailure { err ->
                                            localGroups = latestOriginalGroups
                                            scope.launch {
                                                snackbarHostState.showSnackbar(err.message ?: "排序保存失败")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(localGroups, key = { _, group -> group }) { index, group ->
                        val isDragging = draggedKey == group
                        val count = itemCounts[group] ?: 0

                        DisposableEffect(group) {
                            onDispose { handleRects.remove(group) }
                        }

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDragging) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = if (isDragging) 8.dp else 1.dp
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragging) draggingOffsetY else 0f
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .onGloballyPositioned { coords ->
                                            val root = listRootRect ?: return@onGloballyPositioned
                                            handleRects[group] = coords.boundsInRoot().translate(
                                                -root.left,
                                                -root.top
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DragHandle,
                                        contentDescription = "拖动排序",
                                        tint = if (isDragging) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = group,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (group == DEFAULT_GROUP_NAME) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "默认",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        } else if (index < 5) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                            ) {
                                                Text(
                                                    text = "前5展示",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "$count 条密码记录",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (group != DEFAULT_GROUP_NAME) {
                                    IconButton(
                                        enabled = !isBusy && !isDragging,
                                        onClick = {
                                            renamingGroup = group
                                            renameInput = group
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "重命名",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        enabled = !isBusy && !isDragging,
                                        onClick = { deletingGroup = group }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "删除群组",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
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

    val targetRename = renamingGroup
    if (targetRename != null) {
        AlertDialog(
            onDismissRequest = { renamingGroup = null },
            title = { Text("重命名群组") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("新名称") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val candidate = renameInput.trim()
                        if (candidate.isNotEmpty()) {
                            onRenameGroup(targetRename, candidate) { res ->
                                res.onSuccess {
                                    renamingGroup = null
                                }.onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.message ?: "重命名失败")
                                    }
                                }
                            }
                        }
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { renamingGroup = null }) { Text("取消") }
            }
        )
    }

    val targetDelete = deletingGroup
    if (targetDelete != null) {
        val count = itemCounts[targetDelete] ?: 0
        AlertDialog(
            onDismissRequest = { deletingGroup = null },
            title = { Text("删除群组") },
            text = {
                Text(
                    if (count > 0) {
                        "确定删除「$targetDelete」吗？其中的 $count 条记录将自动移入「$DEFAULT_GROUP_NAME」。"
                    } else {
                        "确定删除空群组「$targetDelete」吗？"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGroup(targetDelete) { res ->
                            deletingGroup = null
                            res.onFailure { err ->
                                scope.launch {
                                    snackbarHostState.showSnackbar(err.message ?: "删除失败")
                                }
                            }
                        }
                    }
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingGroup = null }) { Text("取消") }
            }
        )
    }
}
