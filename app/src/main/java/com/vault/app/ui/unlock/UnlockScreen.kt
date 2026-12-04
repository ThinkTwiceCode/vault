package com.vault.app.ui.unlock

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vault.app.EncImportOutcome
import com.vault.app.VaultUiState
import com.vault.app.crypto.CryptoEngine
import com.vault.app.ui.components.EncImportFlowDialog
import com.vault.app.ui.components.VaultDropdownMenu
import com.vault.app.ui.components.VaultMenuDivider
import com.vault.app.ui.components.VaultMenuItem
import com.vault.app.ui.components.VaultMenuSectionLabel
import com.vault.app.ui.keyboard.SecureKeyboard
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class UnlockMode {
    UNLOCK,
    CREATE_VAULT
}

private enum class CreateFieldFocus {
    PRIMARY,
    CONFIRM
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnlockScreen(
    uiState: VaultUiState,
    onUnlock: (CharArray, (Boolean) -> Unit) -> Unit,
    onCreateVault: (CharArray, (Result<Unit>) -> Unit) -> Unit,
    onStartEncImport: (ByteArray, CharArray, (Result<EncImportOutcome>) -> Unit) -> Unit,
    onConfirmEncMerge: ((Result<Int>) -> Unit) -> Unit,
    onCancelEncMerge: () -> Unit,
    onOpenYamlImport: () -> Unit,
    onOpenReleaseNotes: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var mode by remember {
        mutableStateOf(if (uiState.hasAnyVault) UnlockMode.UNLOCK else UnlockMode.CREATE_VAULT)
    }
    var menuExpanded by remember { mutableStateOf(false) }

    // Unlock mode state
    var unlockInput by remember { mutableStateOf("") }
    var unlockVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Create vault mode state
    var newKeyInput by remember { mutableStateOf("") }
    var confirmKeyInput by remember { mutableStateOf("") }
    var createVisible by remember { mutableStateOf(false) }
    var createFocus by remember { mutableStateOf(CreateFieldFocus.PRIMARY) }

    val shakeOffset = remember { Animatable(0f) }
    var pendingEncBytes by remember { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(uiState.hasAnyVault) {
        if (!uiState.hasAnyVault) {
            mode = UnlockMode.CREATE_VAULT
        }
    }

    val triggerShake: () -> Unit = {
        scope.launch {
            val pattern = listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f)
            for (target in pattern) {
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 42))
            }
        }
    }

    val importEncLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            when {
                bytes == null -> {
                    scope.launch { snackbarHostState.showSnackbar("无法读取所选文件") }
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

    val submitUnlock: () -> Unit = {
        if (!uiState.isBusy) {
            if (!uiState.hasAnyVault) {
                errorMessage = "当前尚无密码库，请先新建或导入"
                triggerShake()
            } else if (unlockInput.isEmpty()) {
                errorMessage = "请输入主密钥"
                triggerShake()
            } else {
                errorMessage = null
                val chars = unlockInput.toCharArray()
                onUnlock(chars) { success ->
                    chars.fill('\u0000')
                    if (success) {
                        unlockInput = ""
                    } else {
                        errorMessage = "密钥错误"
                        triggerShake()
                    }
                }
            }
        }
    }

    val submitCreateVault: () -> Unit = {
        if (!uiState.isBusy) {
            when {
                newKeyInput.length < 4 -> {
                    errorMessage = "主密钥长度至少 4 位"
                    triggerShake()
                }
                confirmKeyInput.isEmpty() -> {
                    createFocus = CreateFieldFocus.CONFIRM
                    errorMessage = "请再次输入以确认主密钥"
                }
                newKeyInput != confirmKeyInput -> {
                    errorMessage = "两次输入的主密钥不一致"
                    triggerShake()
                }
                else -> {
                    errorMessage = null
                    val chars = newKeyInput.toCharArray()
                    onCreateVault(chars) { result ->
                        chars.fill('\u0000')
                        result.onSuccess {
                            newKeyInput = ""
                            confirmKeyInput = ""
                        }.onFailure { err ->
                            errorMessage = err.message ?: "新建密码库失败"
                            triggerShake()
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (mode == UnlockMode.UNLOCK) "Vault" else "新建密码库",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    if (mode == UnlockMode.UNLOCK) {
                        TextButton(
                            onClick = {
                                errorMessage = null
                                newKeyInput = ""
                                confirmKeyInput = ""
                                createFocus = CreateFieldFocus.PRIMARY
                                mode = UnlockMode.CREATE_VAULT
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("新建密码库")
                        }
                    } else if (uiState.hasAnyVault) {
                        TextButton(
                            onClick = {
                                errorMessage = null
                                mode = UnlockMode.UNLOCK
                            }
                        ) {
                            Text("返回解锁")
                        }
                    }

                    TextButton(
                        onClick = onOpenReleaseNotes,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "查看版本功能说明",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("说明", maxLines = 1, softWrap = false)
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (menuExpanded) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "更多操作")
                        }
                        VaultDropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            VaultMenuItem(
                                icon = Icons.Filled.Add,
                                text = "新建密码库",
                                onClick = {
                                    menuExpanded = false
                                    errorMessage = null
                                    newKeyInput = ""
                                    confirmKeyInput = ""
                                    createFocus = CreateFieldFocus.PRIMARY
                                    mode = UnlockMode.CREATE_VAULT
                                }
                            )
                            VaultMenuDivider()
                            VaultMenuSectionLabel("导入密码库")
                            VaultMenuItem(
                                icon = Icons.Outlined.Shield,
                                text = "导入 .enc 加密库",
                                onClick = {
                                    menuExpanded = false
                                    importEncLauncher.launch(arrayOf("*/*"))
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
                            VaultMenuDivider()
                            VaultMenuItem(
                                icon = Icons.Outlined.Info,
                                text = "版本功能说明",
                                trailingBadge = "v${uiState.appVersionName}",
                                onClick = {
                                    menuExpanded = false
                                    onOpenReleaseNotes()
                                }
                            )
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
        ) {
            // Upper area: key input & status
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (mode == UnlockMode.UNLOCK) {
                        "输入主密钥解锁对应密码库"
                    } else if (!uiState.hasAnyVault) {
                        "首次使用，请创建一个离线加密库"
                    } else {
                        "创建独立主密钥的新密码库"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "纯离线本地加密 · 点击输入主字符，上滑或长按输入副字符",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(24.dp))

                if (mode == UnlockMode.UNLOCK) {
                    SecureKeyFieldBox(
                        value = unlockInput,
                        placeholder = "请使用下方安全键盘输入主密钥",
                        visible = unlockVisible,
                        focused = true,
                        isError = errorMessage != null,
                        modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                        onClick = {},
                        onToggleVisibility = { unlockVisible = !unlockVisible },
                        onClear = {
                            unlockInput = ""
                            errorMessage = null
                        }
                    )
                } else {
                    SecureKeyFieldBox(
                        value = newKeyInput,
                        placeholder = "设置主密钥（至少 4 位）",
                        visible = createVisible,
                        focused = createFocus == CreateFieldFocus.PRIMARY,
                        isError = errorMessage != null,
                        modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                        onClick = { createFocus = CreateFieldFocus.PRIMARY },
                        onToggleVisibility = { createVisible = !createVisible },
                        onClear = {
                            newKeyInput = ""
                            errorMessage = null
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    SecureKeyFieldBox(
                        value = confirmKeyInput,
                        placeholder = "再次输入主密钥确认",
                        visible = createVisible,
                        focused = createFocus == CreateFieldFocus.CONFIRM,
                        isError = errorMessage != null,
                        modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                        onClick = { createFocus = CreateFieldFocus.CONFIRM },
                        onToggleVisibility = { createVisible = !createVisible },
                        onClear = {
                            confirmKeyInput = ""
                            errorMessage = null
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier.height(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        uiState.isBusy -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (mode == UnlockMode.UNLOCK) "正在校验密钥…" else "正在加密创建…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        errorMessage != null -> {
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Lower area: custom anti-shoulder-surfing security keyboard
            SecureKeyboard(
                actionLabel = if (mode == UnlockMode.UNLOCK) "解锁" else "创建",
                enabled = !uiState.isBusy,
                onCharInput = { ch ->
                    errorMessage = null
                    if (mode == UnlockMode.UNLOCK) {
                        unlockInput += ch
                    } else {
                        if (createFocus == CreateFieldFocus.PRIMARY) {
                            newKeyInput += ch
                        } else {
                            confirmKeyInput += ch
                        }
                    }
                },
                onBackspace = {
                    errorMessage = null
                    if (mode == UnlockMode.UNLOCK) {
                        if (unlockInput.isNotEmpty()) {
                            unlockInput = unlockInput.dropLast(1)
                        }
                    } else {
                        if (createFocus == CreateFieldFocus.PRIMARY) {
                            if (newKeyInput.isNotEmpty()) newKeyInput = newKeyInput.dropLast(1)
                        } else {
                            if (confirmKeyInput.isNotEmpty()) confirmKeyInput = confirmKeyInput.dropLast(1)
                        }
                    }
                },
                onConfirm = {
                    if (mode == UnlockMode.UNLOCK) submitUnlock() else submitCreateVault()
                }
            )
        }
    }

    EncImportFlowDialog(
        pendingBytes = pendingEncBytes,
        isBusy = uiState.isBusy,
        onSubmitPassword = onStartEncImport,
        onConfirmMerge = onConfirmEncMerge,
        onCancelMerge = onCancelEncMerge,
        onImportedAsNew = {
            pendingEncBytes = null
            mode = UnlockMode.UNLOCK
            scope.launch { snackbarHostState.showSnackbar("加密库导入成功，请输入对应主密钥解锁") }
        },
        onMerged = { count ->
            pendingEncBytes = null
            mode = UnlockMode.UNLOCK
            scope.launch { snackbarHostState.showSnackbar("已将 $count 条记录合并到已有密码库") }
        },
        onDismiss = { pendingEncBytes = null }
    )
}

/**
 * Non-IME secure display box: completely prevents the system soft keyboard from opening.
 */
@Composable
private fun SecureKeyFieldBox(
    value: String,
    placeholder: String,
    visible: Boolean,
    focused: Boolean,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onToggleVisibility: () -> Unit,
    onClear: () -> Unit
) {
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        focused -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (focused || isError) 1.8.dp else 1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val displayedText = when {
                value.isEmpty() -> placeholder
                visible -> value
                else -> "•".repeat(value.length)
            }
            Text(
                text = displayedText,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = if (value.isEmpty()) 14.sp else 18.sp,
                fontFamily = if (value.isEmpty()) FontFamily.Default else FontFamily.Monospace,
                color = if (value.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )

            if (value.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = "清空",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "隐藏密钥" else "显示密钥",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
