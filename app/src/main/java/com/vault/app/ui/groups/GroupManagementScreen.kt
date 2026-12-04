package com.vault.app.ui.groups

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.vault.app.data.DEFAULT_GROUP_NAME
import com.vault.app.data.PasswordItem
import com.vault.app.ui.components.VaultAlertDialog
import com.vault.app.ui.components.VaultDialogCancelButton
import com.vault.app.ui.components.VaultDialogConfirmButton
import com.vault.app.ui.components.VaultDialogFieldShape
import kotlinx.coroutines.delay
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
    var renameError by remember { mutableStateOf<String?>(null) }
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

    var listBoxCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val handleRootRects = remember { mutableMapOf<String, Rect>() }

    fun trySwapDraggedItem(hitKey: String): Boolean {
        val currentList = latestLocalGroups
        val currentIndex = currentList.indexOf(hitKey)
        if (currentIndex == -1) return false

        val visibleInfos = listState.layoutInfo.visibleItemsInfo
        val draggedInfo = visibleInfos.firstOrNull { it.key == hitKey } ?: return false
        val draggedCenterY = draggedInfo.offset + draggedInfo.size / 2f + draggingOffsetY

        val targetInfo = when {
            draggingOffsetY > 0f && currentIndex < currentList.lastIndex -> {
                visibleInfos
                    .firstOrNull { it.index == currentIndex + 1 }
                    ?.takeIf { next -> draggedCenterY > next.offset }
            }
            draggingOffsetY < 0f && currentIndex > 0 -> {
                visibleInfos
                    .firstOrNull { it.index == currentIndex - 1 }
                    ?.takeIf { prev -> draggedCenterY < prev.offset + prev.size }
            }
            else -> null
        } ?: return false

        val mutable = currentList.toMutableList()
        val moved = mutable.removeAt(currentIndex)
        mutable.add(targetInfo.index, moved)
        localGroups = mutable
        draggingOffsetY -= (targetInfo.offset - draggedInfo.offset)
        return true
    }

    LaunchedEffect(draggedKey) {
        val activeKey = draggedKey ?: return@LaunchedEffect
        while (draggedKey == activeKey) {
            delay(16L)
            val layoutInfo = listState.layoutInfo
            val draggedInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeKey }
            if (draggedInfo != null) {
                val viewportStart = layoutInfo.viewportStartOffset.toFloat()
                val viewportEnd = layoutInfo.viewportEndOffset.toFloat()
                val draggedTop = draggedInfo.offset + draggingOffsetY
                val draggedBottom = draggedTop + draggedInfo.size
                val edgeZone = 80f
                val step = when {
                    draggedBottom > viewportEnd - edgeZone && listState.canScrollForward -> 16f
                    draggedTop < viewportStart + edgeZone && listState.canScrollBackward -> -16f
                    else -> 0f
                }
                if (step != 0f) {
                    val scrolled = listState.scrollBy(step)
                    if (draggedKey == activeKey && scrolled != 0f) {
                        draggingOffsetY += scrolled
                        trySwapDraggedItem(activeKey)
                    }
                }
            }
        }
    }

    val submitNewGroup: () -> Unit = {
        val candidate = newGroupName.trim()
        if (!isBusy && candidate.isNotEmpty()) {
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
    }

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
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (newGroupName.isEmpty()) {
                                Text(
                                    text = "输入新群组名称",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = newGroupName,
                                onValueChange = { newGroupName = it },
                                singleLine = true,
                                enabled = !isBusy,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitNewGroup() }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (newGroupName.isNotEmpty() && !isBusy) {
                            IconButton(
                                onClick = { newGroupName = "" },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = "清空输入",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                Button(
                    enabled = !isBusy && newGroupName.isNotBlank(),
                    onClick = submitNewGroup,
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("添加", style = MaterialTheme.typography.labelLarge)
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "按住并拖动左侧 ≡ 手柄可调整群组顺序；密码列表页将默认优先展示前 5 个群组。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        listBoxCoords = coords
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial
                            )
                            val coords = listBoxCoords ?: return@awaitEachGesture
                            val downInRoot = coords.localToRoot(down.position)
                            val hitKey = handleRootRects.entries.firstOrNull { (_, rect) ->
                                rect.contains(downInRoot)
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
                                        trySwapDraggedItem(hitKey)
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
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    itemsIndexed(localGroups, key = { _, group -> group }) { index, group ->
                        val isDragging = draggedKey == group
                        val count = itemCounts[group] ?: 0

                        DisposableEffect(group) {
                            onDispose { handleRootRects.remove(group) }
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
                            border = BorderStroke(
                                0.5.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = if (isDragging) 6.dp else 0.dp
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
                                    .padding(start = 6.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .onGloballyPositioned { coords ->
                                            handleRootRects[group] = coords.boundsInRoot()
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
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (group == DEFAULT_GROUP_NAME) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "默认",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        if (index < 5) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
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
                                            renameError = null
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "重命名",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        enabled = !isBusy && !isDragging,
                                        onClick = { deletingGroup = group },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "删除群组",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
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
        val submitRename: () -> Unit = {
            val candidate = renameInput.trim()
            if (candidate.isEmpty()) {
                renameError = "群组名称不能为空"
            } else {
                onRenameGroup(targetRename, candidate) { res ->
                    res.onSuccess {
                        renamingGroup = null
                        renameError = null
                    }.onFailure { err ->
                        renameError = err.message ?: "重命名失败"
                    }
                }
            }
        }
        VaultAlertDialog(
            onDismissRequest = {
                renamingGroup = null
                renameError = null
            },
            title = { Text("重命名群组", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = {
                            renameInput = it
                            renameError = null
                        },
                        singleLine = true,
                        isError = renameError != null,
                        label = { Text("新名称") },
                        shape = VaultDialogFieldShape,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitRename() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (renameError != null) {
                        Text(
                            text = renameError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                VaultDialogConfirmButton(text = "保存", onClick = submitRename)
            },
            dismissButton = {
                VaultDialogCancelButton(
                    onClick = {
                        renamingGroup = null
                        renameError = null
                    }
                )
            }
        )
    }

    val targetDelete = deletingGroup
    if (targetDelete != null) {
        val count = itemCounts[targetDelete] ?: 0
        VaultAlertDialog(
            onDismissRequest = { deletingGroup = null },
            title = { Text("删除群组", fontWeight = FontWeight.SemiBold) },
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
                VaultDialogConfirmButton(
                    text = "删除",
                    isDestructive = true,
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
                )
            },
            dismissButton = {
                VaultDialogCancelButton(onClick = { deletingGroup = null })
            }
        )
    }
}
