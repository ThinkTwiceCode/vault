package com.vault.app.ui.importyaml

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vault.app.data.YamlConverter
import com.vault.app.ui.components.VaultAlertDialog
import com.vault.app.ui.components.VaultDialogCancelButton
import com.vault.app.ui.components.VaultDialogConfirmButton
import com.vault.app.ui.components.VaultDialogFieldShape
import kotlinx.coroutines.launch

private const val YAML_TEMPLATE = """version: 2
groups:
- name: "常用账号"
  items:
  - name: "示例网站"
    account: "user@example.com"
    password: "your-password"
    url: "https://example.com"
    note: "备注信息"
"""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportYamlScreen(
    isBusy: Boolean,
    isNewVaultMode: Boolean,
    onImportIntoCurrentVault: (String, (Result<Int>) -> Unit) -> Unit,
    onCreateVaultFromYaml: (String, CharArray, (Result<Int>) -> Unit) -> Unit,
    onImportSuccess: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var yamlText by remember { mutableStateOf("") }
    var parseError by remember { mutableStateOf<String?>(null) }
    var showSetPasswordDialog by remember { mutableStateOf(false) }
    var passwordDialogError by remember { mutableStateOf<String?>(null) }
    var parsedPreviewSummary by remember { mutableStateOf("") }

    val openYamlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val loaded = runCatching {
                context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
            }.getOrNull()
            if (loaded == null) {
                scope.launch { snackbarHostState.showSnackbar("无法读取所选文件") }
            } else {
                yamlText = loaded
                parseError = null
                scope.launch { snackbarHostState.showSnackbar("已载入文件内容，可修改后导入") }
            }
        }
    }

    val pasteFromClipboard: () -> Unit = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clipText = clipboard?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
        if (clipText.isNullOrBlank()) {
            scope.launch { snackbarHostState.showSnackbar("剪贴板中没有可用文本") }
        } else {
            yamlText = clipText
            parseError = null
            scope.launch { snackbarHostState.showSnackbar("已从剪贴板粘贴，可修改后导入") }
        }
    }

    val handleConfirmClick: () -> Unit = {
        if (!isBusy) {
            val check = runCatching { YamlConverter.importFromYaml(yamlText) }
            check.onFailure { err ->
                parseError = err.message ?: "YAML 格式解析失败，请检查缩进与字段"
            }.onSuccess { parsed ->
                parseError = null
                if (isNewVaultMode) {
                    parsedPreviewSummary = "共解析 ${parsed.groups.size} 个分组、${parsed.items.size} 条密码记录"
                    passwordDialogError = null
                    showSetPasswordDialog = true
                } else {
                    onImportIntoCurrentVault(yamlText) { result ->
                        result.onSuccess { count ->
                            onImportSuccess(count)
                        }.onFailure { err ->
                            parseError = err.message ?: "导入失败"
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
                        text = if (isNewVaultMode) "导入 .yaml 明文创建库" else "导入 .yaml 明文库",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !isBusy) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (yamlText.isEmpty()) {
                        TextButton(
                            onClick = {
                                yamlText = YAML_TEMPLATE
                                parseError = null
                            },
                            enabled = !isBusy
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("模板")
                        }
                    } else {
                        IconButton(
                            onClick = {
                                yamlText = ""
                                parseError = null
                            },
                            enabled = !isBusy
                        ) {
                            Icon(Icons.Filled.Clear, contentDescription = "清空内容")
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
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Source action buttons: pick file / paste clipboard
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { openYamlLauncher.launch(arrayOf("*/*")) },
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("选择文件")
                }

                OutlinedButton(
                    onClick = pasteFromClipboard,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("粘贴文本")
                }
            }

            Text(
                text = if (isNewVaultMode) {
                    "选择文件或粘贴 YAML 内容，可在下方直接修改；导入时将设置主密钥并加密保存为新库。"
                } else {
                    "选择文件或粘贴 YAML 内容，可在下方直接修改后合并导入当前密码库。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Editable YAML text box
            OutlinedTextField(
                value = yamlText,
                onValueChange = {
                    yamlText = it
                    if (parseError != null) parseError = null
                },
                enabled = !isBusy,
                isError = parseError != null,
                placeholder = {
                    Text(
                        text = YAML_TEMPLATE,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                },
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )

            if (parseError != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = parseError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Button(
                onClick = handleConfirmClick,
                enabled = !isBusy && yamlText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("正在导入…")
                } else {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isNewVaultMode) "校验并设置主密钥" else "确认导入")
                }
            }
        }
    }

    if (showSetPasswordDialog) {
        SetVaultPasswordDialog(
            summary = parsedPreviewSummary,
            isBusy = isBusy,
            externalError = passwordDialogError,
            onClearExternalError = { passwordDialogError = null },
            onConfirm = { password ->
                passwordDialogError = null
                onCreateVaultFromYaml(yamlText, password) { result ->
                    password.fill('\u0000')
                    result.onSuccess { count ->
                        showSetPasswordDialog = false
                        onImportSuccess(count)
                    }.onFailure { err ->
                        passwordDialogError = err.message ?: "创建加密库失败"
                    }
                }
            },
            onDismiss = {
                if (!isBusy) {
                    showSetPasswordDialog = false
                    passwordDialogError = null
                }
            }
        )
    }
}

@Composable
private fun SetVaultPasswordDialog(
    summary: String,
    isBusy: Boolean,
    externalError: String?,
    onClearExternalError: () -> Unit,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit
) {
    var keyInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = externalError ?: localError

    VaultAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置新密码库主密钥", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (summary.isNotEmpty()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = {
                        keyInput = it
                        localError = null
                        onClearExternalError()
                    },
                    enabled = !isBusy,
                    label = { Text("主密钥（至少 4 位）") },
                    singleLine = true,
                    shape = VaultDialogFieldShape,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmInput,
                    onValueChange = {
                        confirmInput = it
                        localError = null
                        onClearExternalError()
                    },
                    enabled = !isBusy,
                    label = { Text("确认主密钥") },
                    singleLine = true,
                    shape = VaultDialogFieldShape,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (displayedError != null) {
                    Text(
                        text = displayedError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            VaultDialogConfirmButton(
                text = if (isBusy) "加密中…" else "创建并导入",
                enabled = !isBusy,
                onClick = {
                    when {
                        keyInput.length < 4 -> localError = "主密钥长度至少 4 位"
                        keyInput != confirmInput -> localError = "两次输入的主密钥不一致"
                        else -> onConfirm(keyInput.toCharArray())
                    }
                }
            )
        },
        dismissButton = {
            VaultDialogCancelButton(enabled = !isBusy, onClick = onDismiss)
        }
    )
}
