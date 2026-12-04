package com.vault.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.vault.app.EncImportOutcome

/**
 * Shared two-step dialog for `.enc` import:
 * 1) Prompts for the `.enc` file's master password to decrypt and check for key collisions.
 * 2) If an existing local vault already uses the same key, asks whether to merge or cancel.
 */
@Composable
fun EncImportFlowDialog(
    pendingBytes: ByteArray?,
    isBusy: Boolean,
    onSubmitPassword: (ByteArray, CharArray, (Result<EncImportOutcome>) -> Unit) -> Unit,
    onConfirmMerge: ((Result<Int>) -> Unit) -> Unit,
    onCancelMerge: () -> Unit,
    onImportedAsNew: () -> Unit,
    onMerged: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    if (pendingBytes == null) return

    var passwordInput by remember(pendingBytes) { mutableStateOf("") }
    var passwordVisible by remember(pendingBytes) { mutableStateOf(false) }
    var errorMessage by remember(pendingBytes) { mutableStateOf<String?>(null) }
    var mergeCounts by remember(pendingBytes) { mutableStateOf<Pair<Int, Int>?>(null) }

    val counts = mergeCounts
    if (counts == null) {
        VaultAlertDialog(
            onDismissRequest = {
                if (!isBusy) {
                    passwordInput = ""
                    onDismiss()
                }
            },
            title = { Text("输入加密库主密钥", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "请输入该 .enc 加密库的主密钥，以验证文件并检查是否存在相同密钥的本地密码库。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            errorMessage = null
                        },
                        enabled = !isBusy,
                        label = { Text("主密钥") },
                        singleLine = true,
                        shape = VaultDialogFieldShape,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (passwordVisible) "隐藏密钥" else "显示密钥"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                VaultDialogConfirmButton(
                    text = if (isBusy) "校验中…" else "验证并导入",
                    enabled = !isBusy,
                    onClick = {
                        if (passwordInput.isEmpty()) {
                            errorMessage = "请输入主密钥"
                        } else {
                            errorMessage = null
                            val chars = passwordInput.toCharArray()
                            onSubmitPassword(pendingBytes, chars) { result ->
                                chars.fill('\u0000')
                                result.onSuccess { outcome ->
                                    passwordInput = ""
                                    when (outcome) {
                                        EncImportOutcome.ImportedAsNew -> onImportedAsNew()
                                        is EncImportOutcome.MergeConfirmationRequired -> {
                                            mergeCounts = outcome.existingItemCount to outcome.incomingItemCount
                                        }
                                    }
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "导入失败"
                                }
                            }
                        }
                    }
                )
            },
            dismissButton = {
                VaultDialogCancelButton(
                    enabled = !isBusy,
                    onClick = {
                        passwordInput = ""
                        onDismiss()
                    }
                )
            }
        )
    } else {
        VaultAlertDialog(
            onDismissRequest = {
                if (!isBusy) {
                    onCancelMerge()
                    mergeCounts = null
                    onDismiss()
                }
            },
            title = { Text("发现相同主密钥的密码库", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "本地已存在使用相同主密钥的密码库（已有 ${counts.first} 条记录），待导入文件包含 ${counts.second} 条记录。\n\n是否将其内容合并到已有密码库中？",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                VaultDialogConfirmButton(
                    text = if (isBusy) "合并中…" else "是，执行合并",
                    enabled = !isBusy,
                    onClick = {
                        errorMessage = null
                        onConfirmMerge { result ->
                            result.onSuccess { count ->
                                mergeCounts = null
                                onMerged(count)
                            }.onFailure { err ->
                                errorMessage = err.message ?: "合并失败"
                            }
                        }
                    }
                )
            },
            dismissButton = {
                VaultDialogCancelButton(
                    text = "否，不处理",
                    enabled = !isBusy,
                    onClick = {
                        onCancelMerge()
                        mergeCounts = null
                        onDismiss()
                    }
                )
            }
        )
    }
}
