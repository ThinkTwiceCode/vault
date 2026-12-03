package com.vault.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vault.app.ui.components.ReleaseNotesDialog
import com.vault.app.ui.detail.ItemDetailScreen
import com.vault.app.ui.export.ExportPreviewScreen
import com.vault.app.ui.groups.GroupManagementScreen
import com.vault.app.ui.importyaml.ImportYamlScreen
import com.vault.app.ui.list.VaultListScreen
import com.vault.app.ui.theme.VaultTheme
import com.vault.app.ui.unlock.UnlockScreen

private const val AUTO_LOCK_TIMEOUT_MS = 30_000L

class MainActivity : ComponentActivity() {

    private val viewModel: VaultViewModel by viewModels()
    private val lockHandler = Handler(Looper.getMainLooper())
    private var backgroundSinceElapsedMs: Long = 0L

    private val backgroundLockRunnable = Runnable {
        viewModel.lockNow()
    }

    private val processLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            backgroundSinceElapsedMs = SystemClock.elapsedRealtime()
            lockHandler.removeCallbacks(backgroundLockRunnable)
            lockHandler.postDelayed(backgroundLockRunnable, AUTO_LOCK_TIMEOUT_MS)
        }

        override fun onStart(owner: LifecycleOwner) {
            lockHandler.removeCallbacks(backgroundLockRunnable)
            if (backgroundSinceElapsedMs > 0L) {
                val elapsed = SystemClock.elapsedRealtime() - backgroundSinceElapsedMs
                if (elapsed >= AUTO_LOCK_TIMEOUT_MS) {
                    viewModel.lockNow()
                }
                backgroundSinceElapsedMs = 0L
            }
        }
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                lockHandler.removeCallbacks(backgroundLockRunnable)
                viewModel.lockNow()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Prevent screenshots, screen recording, and recents preview thumbnails
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        ProcessLifecycleOwner.get().lifecycle.addObserver(processLifecycleObserver)
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            IntentFilter(Intent.ACTION_SCREEN_OFF),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        enableEdgeToEdge()
        setContent {
            VaultTheme {
                VaultAppNavHost(viewModel = viewModel)
            }
        }
    }

    override fun onDestroy() {
        lockHandler.removeCallbacks(backgroundLockRunnable)
        ProcessLifecycleOwner.get().lifecycle.removeObserver(processLifecycleObserver)
        runCatching { unregisterReceiver(screenOffReceiver) }
        super.onDestroy()
    }
}

private object Routes {
    const val UNLOCK = "unlock"
    const val LIST = "list"
    const val DETAIL_NEW = "detail/new"
    const val DETAIL_EDIT = "detail/{itemId}"
    const val EXPORT_YAML = "export_yaml"
    const val IMPORT_YAML = "import_yaml"
    const val IMPORT_YAML_NEW = "import_yaml_new"
    const val GROUP_MANAGEMENT = "group_management"
}

@Composable
private fun VaultAppNavHost(viewModel: VaultViewModel) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isUnlocked) {
        if (!uiState.isUnlocked) {
            navController.navigate(Routes.UNLOCK) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.UNLOCK
    ) {
        composable(Routes.UNLOCK) {
            UnlockScreen(
                uiState = uiState,
                onUnlock = { password, onResult ->
                    viewModel.unlock(password) { success ->
                        onResult(success)
                        if (success) {
                            navController.navigate(Routes.LIST) {
                                popUpTo(Routes.UNLOCK) { inclusive = true }
                            }
                        }
                    }
                },
                onCreateVault = { password, onResult ->
                    viewModel.createVault(password) { result ->
                        onResult(result)
                        if (result.isSuccess) {
                            navController.navigate(Routes.LIST) {
                                popUpTo(Routes.UNLOCK) { inclusive = true }
                            }
                        }
                    }
                },
                onStartEncImport = viewModel::startEncryptedVaultImport,
                onConfirmEncMerge = viewModel::confirmPendingEncMerge,
                onCancelEncMerge = viewModel::cancelPendingEncMerge,
                onOpenYamlImport = {
                    navController.navigate(Routes.IMPORT_YAML_NEW)
                },
                onOpenReleaseNotes = viewModel::openReleaseNotes
            )
        }

        composable(Routes.LIST) { backStackEntry ->
            val importMessage by backStackEntry.savedStateHandle
                .getStateFlow<String?>("import_message", null)
                .collectAsStateWithLifecycle()

            VaultListScreen(
                uiState = uiState,
                pendingMessage = importMessage,
                onConsumePendingMessage = {
                    backStackEntry.savedStateHandle["import_message"] = null
                },
                onSearchQueryChange = viewModel::updateSearchQuery,
                onSelectGroup = viewModel::selectGroup,
                onItemClick = { itemId ->
                    navController.navigate("detail/$itemId")
                },
                onAddItemClick = {
                    navController.navigate(Routes.DETAIL_NEW)
                },
                onOpenYamlExport = {
                    viewModel.prepareYamlExport()
                    navController.navigate(Routes.EXPORT_YAML)
                },
                onOpenYamlImport = {
                    navController.navigate(Routes.IMPORT_YAML)
                },
                onReadActiveEncBytes = viewModel::readActiveVaultEncryptedBytes,
                onStartEncImport = viewModel::startEncryptedVaultImport,
                onConfirmEncMerge = viewModel::confirmPendingEncMerge,
                onCancelEncMerge = viewModel::cancelPendingEncMerge,
                onOpenGroupManagement = {
                    navController.navigate(Routes.GROUP_MANAGEMENT)
                },
                onChangeMasterPassword = viewModel::changeMasterPassword,
                onLockNow = viewModel::lockNow,
                onOpenReleaseNotes = viewModel::openReleaseNotes
            )
        }

        composable(Routes.GROUP_MANAGEMENT) {
            GroupManagementScreen(
                groups = uiState.vaultData.groups,
                items = uiState.vaultData.items,
                isBusy = uiState.isBusy,
                onAddGroup = viewModel::addGroup,
                onRenameGroup = viewModel::renameGroup,
                onDeleteGroup = viewModel::deleteGroup,
                onReorderGroups = viewModel::reorderGroups,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.DETAIL_NEW) {
            ItemDetailScreen(
                existingItem = null,
                availableGroups = uiState.vaultData.groups,
                onSave = { item ->
                    viewModel.upsertItem(item)
                    navController.popBackStack()
                },
                onDelete = {},
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.DETAIL_EDIT,
            arguments = listOf(navArgument("itemId") { type = NavType.StringType })
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getString("itemId").orEmpty()
            val item = viewModel.getItemById(itemId)
            ItemDetailScreen(
                existingItem = item,
                availableGroups = uiState.vaultData.groups,
                onSave = { updated ->
                    viewModel.upsertItem(updated)
                    navController.popBackStack()
                },
                onDelete = { id ->
                    viewModel.deleteItem(id)
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.EXPORT_YAML) {
            ExportPreviewScreen(
                yamlText = uiState.exportedYamlPreview,
                onBack = {
                    viewModel.clearYamlPreview()
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.IMPORT_YAML) {
            ImportYamlScreen(
                isBusy = uiState.isBusy,
                isNewVaultMode = false,
                onImportIntoCurrentVault = viewModel::importYaml,
                onCreateVaultFromYaml = viewModel::importYamlAsNewVault,
                onImportSuccess = { count ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set("import_message", "成功导入 $count 条密码记录")
                    navController.popBackStack()
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.IMPORT_YAML_NEW) {
            ImportYamlScreen(
                isBusy = uiState.isBusy,
                isNewVaultMode = true,
                onImportIntoCurrentVault = viewModel::importYaml,
                onCreateVaultFromYaml = viewModel::importYamlAsNewVault,
                onImportSuccess = { count ->
                    navController.navigate(Routes.LIST) {
                        popUpTo(Routes.UNLOCK) { inclusive = true }
                    }
                    navController.getBackStackEntry(Routes.LIST)
                        .savedStateHandle["import_message"] = "已创建密码库并导入 $count 条密码记录"
                },
                onBack = { navController.popBackStack() }
            )
        }
    }

    if (uiState.showReleaseNotesDialog) {
        ReleaseNotesDialog(
            currentVersionName = uiState.appVersionName,
            isAutoUpdatePrompt = uiState.isAutoReleaseNotesPrompt,
            onDismiss = viewModel::dismissReleaseNotes
        )
    }
}
