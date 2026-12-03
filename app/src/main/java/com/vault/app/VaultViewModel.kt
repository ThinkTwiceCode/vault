package com.vault.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vault.app.crypto.CryptoEngine
import com.vault.app.crypto.DuplicateMasterKeyException
import com.vault.app.crypto.EncImportPreparation
import com.vault.app.crypto.UnlockedVault
import com.vault.app.crypto.VaultFileManager
import com.vault.app.data.DEFAULT_GROUP_NAME
import com.vault.app.data.PasswordItem
import com.vault.app.data.ReleaseNotes
import com.vault.app.data.VaultData
import com.vault.app.data.YamlConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class VaultUiState(
    val isUnlocked: Boolean = false,
    val hasAnyVault: Boolean = false,
    val isBusy: Boolean = false,
    val vaultData: VaultData = VaultData(),
    val selectedGroup: String? = null, // null represents "全部"
    val searchQuery: String = "",
    val exportedYamlPreview: String = "",
    val appVersionName: String = ReleaseNotes.CURRENT_VERSION_NAME,
    val showReleaseNotesDialog: Boolean = false,
    val isAutoReleaseNotesPrompt: Boolean = false
)

sealed class EncImportOutcome {
    data object ImportedAsNew : EncImportOutcome()
    data class MergeConfirmationRequired(
        val existingItemCount: Int,
        val incomingItemCount: Int
    ) : EncImportOutcome()
}

private class PendingEncMerge(
    val existingVault: UnlockedVault,
    val incomingData: VaultData,
    val password: CharArray
)

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val fileManager = VaultFileManager(application.applicationContext)

    private var activeVaultFile: File? = null
    private var activeMasterPassword: CharArray? = null
    private var pendingEncMerge: PendingEncMerge? = null

    private val _uiState = MutableStateFlow(
        run {
            val appContext = application.applicationContext
            val currentVersion = ReleaseNotes.readCurrentVersion(appContext)
            val shouldPrompt = ReleaseNotes.shouldAutoPrompt(appContext)
            VaultUiState(
                hasAnyVault = fileManager.hasAnyVault(),
                appVersionName = currentVersion.versionName,
                showReleaseNotesDialog = shouldPrompt,
                isAutoReleaseNotesPrompt = shouldPrompt
            )
        }
    )
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    fun refreshVaultAvailability() {
        viewModelScope.launch(Dispatchers.IO) {
            val hasVault = fileManager.hasAnyVault()
            _uiState.update { it.copy(hasAnyVault = hasVault) }
        }
    }

    fun unlock(password: CharArray, onResult: (Boolean) -> Unit) {
        if (password.isEmpty()) {
            onResult(false)
            return
        }
        val attempt = password.copyOf()
        _uiState.update { it.copy(isBusy = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val unlocked = try {
                fileManager.unlockVault(attempt)
            } catch (_: Exception) {
                null
            }

            if (unlocked != null) {
                clearSensitiveSession()
                activeVaultFile = unlocked.file
                activeMasterPassword = attempt.copyOf()
                CryptoEngine.wipe(attempt)
                _uiState.update {
                    it.copy(
                        isUnlocked = true,
                        hasAnyVault = true,
                        isBusy = false,
                        vaultData = unlocked.data,
                        selectedGroup = null,
                        searchQuery = ""
                    )
                }
                withContext(Dispatchers.Main) { onResult(true) }
            } else {
                CryptoEngine.wipe(attempt)
                _uiState.update { it.copy(isBusy = false) }
                withContext(Dispatchers.Main) { onResult(false) }
            }
        }
    }

    fun createVault(password: CharArray, onResult: (Result<Unit>) -> Unit) {
        if (password.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("主密钥不能为空")))
            return
        }
        val secret = password.copyOf()
        _uiState.update { it.copy(isBusy = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val created = fileManager.createVault(secret)
                clearSensitiveSession()
                activeVaultFile = created.file
                activeMasterPassword = secret.copyOf()
                _uiState.update {
                    it.copy(
                        isUnlocked = true,
                        hasAnyVault = true,
                        isBusy = false,
                        vaultData = created.data,
                        selectedGroup = null,
                        searchQuery = ""
                    )
                }
            }.onFailure {
                _uiState.update { state -> state.copy(isBusy = false) }
            }
            CryptoEngine.wipe(secret)
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun changeMasterPassword(newPassword: CharArray, onResult: (Result<Unit>) -> Unit) {
        val currentFile = activeVaultFile
        if (currentFile == null || !_uiState.value.isUnlocked) {
            onResult(Result.failure(IllegalStateException("当前未解锁密码库")))
            return
        }
        if (newPassword.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("新主密钥不能为空")))
            return
        }
        val secret = newPassword.copyOf()
        val currentData = _uiState.value.vaultData
        _uiState.update { it.copy(isBusy = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                if (fileManager.isPasswordDuplicate(secret, excludeFile = currentFile)) {
                    throw DuplicateMasterKeyException()
                }
                fileManager.saveVault(currentFile, secret, currentData)
                CryptoEngine.wipe(activeMasterPassword)
                activeMasterPassword = secret.copyOf()
            }
            CryptoEngine.wipe(secret)
            _uiState.update { it.copy(isBusy = false) }
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun lockNow() {
        clearSensitiveSession()
        cancelPendingEncMerge()
        val hasVault = fileManager.hasAnyVault()
        val current = _uiState.value
        _uiState.value = VaultUiState(
            isUnlocked = false,
            hasAnyVault = hasVault,
            isBusy = false,
            vaultData = VaultData(),
            selectedGroup = null,
            searchQuery = "",
            exportedYamlPreview = "",
            appVersionName = current.appVersionName,
            showReleaseNotesDialog = current.showReleaseNotesDialog,
            isAutoReleaseNotesPrompt = current.isAutoReleaseNotesPrompt
        )
    }

    fun openReleaseNotes() {
        _uiState.update {
            it.copy(
                showReleaseNotesDialog = true,
                isAutoReleaseNotesPrompt = false
            )
        }
    }

    fun dismissReleaseNotes() {
        ReleaseNotes.markCurrentVersionSeen(getApplication())
        _uiState.update {
            it.copy(
                showReleaseNotesDialog = false,
                isAutoReleaseNotesPrompt = false
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectGroup(group: String?) {
        _uiState.update { it.copy(selectedGroup = group) }
    }

    fun getItemById(itemId: String): PasswordItem? {
        return _uiState.value.vaultData.items.find { it.id == itemId }
    }

    fun upsertItem(item: PasswordItem, onComplete: (Result<Unit>) -> Unit = {}) {
        val stampedItem = item.copy(
            name = item.name.trim(),
            group = item.group.trim().ifEmpty { DEFAULT_GROUP_NAME },
            updatedAt = YamlConverter.nowIsoTimestamp()
        )
        mutateAndPersist(onComplete) { data ->
            val exists = data.items.any { it.id == stampedItem.id }
            val updatedItems = if (exists) {
                data.items.map { if (it.id == stampedItem.id) stampedItem else it }
            } else {
                listOf(stampedItem) + data.items
            }
            val updatedGroups = if (stampedItem.group in data.groups) {
                data.groups
            } else {
                listOf(stampedItem.group) + data.groups
            }
            data.copy(groups = updatedGroups, items = updatedItems).normalized()
        }
    }

    fun deleteItem(itemId: String, onComplete: (Result<Unit>) -> Unit = {}) {
        mutateAndPersist(onComplete) { data ->
            data.copy(items = data.items.filterNot { it.id == itemId }).normalized()
        }
    }

    fun addGroup(groupName: String, onComplete: (Result<Unit>) -> Unit = {}) {
        val clean = groupName.trim()
        if (clean.isEmpty() || clean == DEFAULT_GROUP_NAME) {
            onComplete(Result.failure(IllegalArgumentException("群组名称无效")))
            return
        }
        if (clean in _uiState.value.vaultData.groups) {
            onComplete(Result.failure(IllegalArgumentException("该群组已存在")))
            return
        }
        mutateAndPersist(onComplete) { data ->
            if (clean in data.groups) data else data.copy(groups = data.groups + clean).normalized()
        }
    }

    fun reorderGroups(newOrder: List<String>, onComplete: (Result<Unit>) -> Unit = {}) {
        mutateAndPersist(onComplete) { data ->
            val sanitized = newOrder.map { it.trim() }.filter { it.isNotEmpty() }
            data.copy(groups = (sanitized + data.groups).distinct()).normalized()
        }
    }

    fun renameGroup(oldName: String, newName: String, onComplete: (Result<Unit>) -> Unit = {}) {
        val cleanNew = newName.trim()
        if (oldName == DEFAULT_GROUP_NAME || cleanNew.isEmpty() || cleanNew == DEFAULT_GROUP_NAME) {
            onComplete(Result.failure(IllegalArgumentException("无法重命名该群组")))
            return
        }
        if (cleanNew == oldName) {
            onComplete(Result.success(Unit))
            return
        }
        if (cleanNew in _uiState.value.vaultData.groups) {
            onComplete(Result.failure(IllegalArgumentException("目标群组名称已存在")))
            return
        }
        mutateAndPersist(onComplete) { data ->
            val newGroups = data.groups.map { if (it == oldName) cleanNew else it }
            val newItems = data.items.map {
                if (it.group == oldName) it.copy(group = cleanNew) else it
            }
            if (_uiState.value.selectedGroup == oldName) {
                _uiState.update { it.copy(selectedGroup = cleanNew) }
            }
            data.copy(groups = newGroups, items = newItems).normalized()
        }
    }

    fun deleteGroup(groupName: String, onComplete: (Result<Unit>) -> Unit = {}) {
        if (groupName == DEFAULT_GROUP_NAME) {
            onComplete(Result.failure(IllegalArgumentException("默认群组不可删除")))
            return
        }
        mutateAndPersist(onComplete) { data ->
            val remainingGroups = data.groups.filterNot { it == groupName }
            val migratedItems = data.items.map {
                if (it.group == groupName) it.copy(group = DEFAULT_GROUP_NAME) else it
            }
            if (_uiState.value.selectedGroup == groupName) {
                _uiState.update { it.copy(selectedGroup = null) }
            }
            data.copy(groups = remainingGroups, items = migratedItems).normalized()
        }
    }

    fun prepareYamlExport(): String {
        val yaml = YamlConverter.exportToYaml(_uiState.value.vaultData)
        _uiState.update { it.copy(exportedYamlPreview = yaml) }
        return yaml
    }

    fun clearYamlPreview() {
        _uiState.update { it.copy(exportedYamlPreview = "") }
    }

    fun importYaml(yamlText: String, onResult: (Result<Int>) -> Unit) {
        _uiState.update { it.copy(isBusy = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val parseResult = runCatching { YamlConverter.importFromYaml(yamlText) }
            val imported = parseResult.getOrElse { error ->
                _uiState.update { it.copy(isBusy = false) }
                withContext(Dispatchers.Main) { onResult(Result.failure(error)) }
                return@launch
            }
            val currentFile = activeVaultFile
            val currentPass = activeMasterPassword
            if (currentFile == null || currentPass == null) {
                _uiState.update { it.copy(isBusy = false) }
                withContext(Dispatchers.Main) {
                    onResult(Result.failure(IllegalStateException("当前未解锁密码库")))
                }
                return@launch
            }

            val merged = fileManager.mergeVaultData(_uiState.value.vaultData, imported)

            val saveResult = runCatching {
                fileManager.saveVault(currentFile, currentPass, merged)
                _uiState.update { it.copy(vaultData = merged, isBusy = false) }
                imported.items.size
            }.onFailure {
                _uiState.update { state -> state.copy(isBusy = false) }
            }
            withContext(Dispatchers.Main) { onResult(saveResult) }
        }
    }

    fun importYamlAsNewVault(
        yamlText: String,
        password: CharArray,
        onResult: (Result<Int>) -> Unit
    ) {
        if (password.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("主密钥不能为空")))
            return
        }
        val secret = password.copyOf()
        _uiState.update { it.copy(isBusy = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val imported = YamlConverter.importFromYaml(yamlText)
                val created = fileManager.createVault(secret, imported)
                clearSensitiveSession()
                activeVaultFile = created.file
                activeMasterPassword = secret.copyOf()
                _uiState.update {
                    it.copy(
                        isUnlocked = true,
                        hasAnyVault = true,
                        isBusy = false,
                        vaultData = created.data,
                        selectedGroup = null,
                        searchQuery = ""
                    )
                }
                created.data.items.size
            }.onFailure {
                _uiState.update { state -> state.copy(isBusy = false) }
            }
            CryptoEngine.wipe(secret)
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun readActiveVaultEncryptedBytes(): ByteArray? {
        val file = activeVaultFile ?: return null
        return runCatching { fileManager.readRawVaultBytes(file) }.getOrNull()
    }

    fun startEncryptedVaultImport(
        bytes: ByteArray,
        password: CharArray,
        onResult: (Result<EncImportOutcome>) -> Unit
    ) {
        if (password.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("主密钥不能为空")))
            return
        }
        val bytesCopy = bytes.copyOf()
        val secret = password.copyOf()
        _uiState.update { it.copy(isBusy = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                when (val prep = fileManager.prepareEncryptedVaultImport(bytesCopy, secret)) {
                    is EncImportPreparation.ReadyAsNew -> {
                        fileManager.importEncryptedVault(prep.encryptedBytes)
                        _uiState.update { it.copy(hasAnyVault = true, isBusy = false) }
                        EncImportOutcome.ImportedAsNew
                    }
                    is EncImportPreparation.DuplicateKeyFound -> {
                        cancelPendingEncMerge()
                        pendingEncMerge = PendingEncMerge(
                            existingVault = prep.existingVault,
                            incomingData = prep.importedData,
                            password = secret.copyOf()
                        )
                        _uiState.update { it.copy(isBusy = false) }
                        EncImportOutcome.MergeConfirmationRequired(
                            existingItemCount = prep.existingVault.data.items.size,
                            incomingItemCount = prep.importedData.items.size
                        )
                    }
                }
            }.onFailure {
                _uiState.update { state -> state.copy(isBusy = false) }
            }
            CryptoEngine.wipe(secret)
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun confirmPendingEncMerge(onResult: (Result<Int>) -> Unit) {
        val pending = pendingEncMerge
        if (pending == null) {
            onResult(Result.failure(IllegalStateException("没有待合并的加密库")))
            return
        }
        pendingEncMerge = null
        _uiState.update { it.copy(isBusy = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val merged = fileManager.mergeIntoExistingVault(
                    existingVault = pending.existingVault,
                    incomingData = pending.incomingData,
                    password = pending.password
                )
                val isCurrentActive = activeVaultFile?.canonicalPath == merged.file.canonicalPath
                _uiState.update { state ->
                    if (isCurrentActive) {
                        state.copy(
                            vaultData = merged.data,
                            hasAnyVault = true,
                            isBusy = false
                        )
                    } else {
                        state.copy(hasAnyVault = true, isBusy = false)
                    }
                }
                pending.incomingData.items.size
            }.onFailure {
                _uiState.update { state -> state.copy(isBusy = false) }
            }
            CryptoEngine.wipe(pending.password)
            withContext(Dispatchers.Main) { onResult(result) }
        }
    }

    fun cancelPendingEncMerge() {
        CryptoEngine.wipe(pendingEncMerge?.password)
        pendingEncMerge = null
    }

    private fun mutateAndPersist(
        onComplete: (Result<Unit>) -> Unit,
        transform: (VaultData) -> VaultData
    ) {
        val currentFile = activeVaultFile
        val currentPass = activeMasterPassword
        if (currentFile == null || currentPass == null) {
            onComplete(Result.failure(IllegalStateException("当前未解锁密码库")))
            return
        }
        val previousData = _uiState.value.vaultData
        val updatedData = transform(previousData)
        _uiState.update { it.copy(vaultData = updatedData, isBusy = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                fileManager.saveVault(currentFile, currentPass, updatedData)
            }
            _uiState.update { state ->
                if (result.isFailure) {
                    state.copy(vaultData = previousData, isBusy = false)
                } else {
                    state.copy(isBusy = false)
                }
            }
            withContext(Dispatchers.Main) { onComplete(result) }
        }
    }

    private fun clearSensitiveSession() {
        CryptoEngine.wipe(activeMasterPassword)
        activeMasterPassword = null
        activeVaultFile = null
    }

    override fun onCleared() {
        clearSensitiveSession()
        cancelPendingEncMerge()
        super.onCleared()
    }
}
