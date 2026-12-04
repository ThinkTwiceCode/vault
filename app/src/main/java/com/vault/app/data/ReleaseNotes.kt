package com.vault.app.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat

data class ReleaseSection(
    val title: String,
    val items: List<String>
)

data class ReleaseVersionEntry(
    val versionName: String,
    val releaseDate: String,
    val summary: String,
    val sections: List<ReleaseSection>
)

data class AppVersionInfo(
    val versionCode: Long,
    val versionName: String
)

/**
 * Structured release & feature notes aligned with root `CHANGELOG.md`.
 * Tracks per-version acknowledgment in local SharedPreferences so first install
 * or app updates automatically present the notes once.
 */
object ReleaseNotes {

    const val CURRENT_VERSION_NAME = "1.0.3"
    private const val PREFS_NAME = "vault_app_prefs"
    private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
    private const val KEY_LAST_SEEN_VERSION_NAME = "last_seen_version_name"

    val versions: List<ReleaseVersionEntry> = listOf(
        ReleaseVersionEntry(
            versionName = "1.0.3",
            releaseDate = "2026-12-04",
            summary = "全面重构列表页空间密度与视觉一致性：统一全页面背景色、顶栏搜索一体化、群组卡片整合及全新右上角菜单。",
            sections = listOf(
                ReleaseSection(
                    title = "密码列表页紧凑化改版",
                    items = listOf(
                        "顶栏与搜索框合二为一为 40dp 胶囊搜索栏，右侧同行集成锁定与菜单入口，显著压缩固定头部占位。",
                        "群组筛选栏改为轻量化胶囊标签，并将每个群组标题与下方子项无缝拼接为一体化圆角卡片，单屏可展示更多密码条目。"
                    )
                ),
                ReleaseSection(
                    title = "全应用视觉风格统一",
                    items = listOf(
                        "统一所有页面主体背景色与顶栏配色（浅色/深色模式同步），消除头身色差断层。",
                        "群组快捷搜索浮层与群组管理页同步升级为 40dp 胶囊输入框、等高圆角添加按钮及细边框紧凑卡片。",
                        "重构列表页与解锁页右上角下拉菜单，采用 14dp 圆角细边框浮层卡片、线性图标、分组标题与版本号胶囊徽章。"
                    )
                )
            )
        ),
        ReleaseVersionEntry(
            versionName = "1.0.2",
            releaseDate = "2026-12-03",
            summary = "移除列表页群组展开遮罩消除分割感，并优化拖拽排序、边缘滚动与校验提示。",
            sections = listOf(
                ReleaseSection(
                    title = "交互与视觉体验优化",
                    items = listOf(
                        "列表页悬浮展开群组时移除暗色遮罩层，使用轻量平滑展开卡片消除界面分割感。",
                        "主搜索框输入时自动收起群组展开面板，点击卡片外部仍可轻量收起。"
                    )
                ),
                ReleaseSection(
                    title = "群组管理稳定性提升",
                    items = listOf(
                        "优化拖拽手柄实时坐标换算与列表边缘连续自动滚动，支持键盘回车快捷提交。",
                        "完善群组重命名重名校验与对话框内联错误提示，以及持久化失败时的状态回滚。"
                    )
                )
            )
        ),
        ReleaseVersionEntry(
            versionName = "1.0.1",
            releaseDate = "2026-12-03",
            summary = "优化列表页群组筛选展示与原地悬浮搜索，并将群组管理升级为支持拖拽排序的独立页面。",
            sections = listOf(
                ReleaseSection(
                    title = "列表页群组筛选优化",
                    items = listOf(
                        "顶部默认展示「全部」与最多 5 个群组按钮，未选中具体群组前保持显示全部密码列表。",
                        "群组超过 5 个时提供「展开」按钮，点击后原地悬浮展开全部群组，支持群组名称实时搜索。"
                    )
                ),
                ReleaseSection(
                    title = "独立群组管理与拖拽排序",
                    items = listOf(
                        "群组管理迁移至独立页面，支持新增、重命名与删除群组。",
                        "支持拖动群组左侧手柄自定义排序（含「未分组」位置），排序结果即时加密保存。"
                    )
                )
            )
        ),
        ReleaseVersionEntry(
            versionName = "1.0.0",
            releaseDate = "2026-12-03",
            summary = "Vault 首个正式版：纯离线零网络权限，支持多密钥多库隔离、防窥安全键盘及 YAML / .enc 导入导出闭环。",
            sections = listOf(
                ReleaseSection(
                    title = "纯离线安全架构",
                    items = listOf(
                        "零网络权限（无 INTERNET 权限）且禁用系统云备份（allowBackup=false）。",
                        "全局启用 FLAG_SECURE 防截屏、防录屏与隐藏后台任务缩略图。",
                        "切后台超时 30 秒或设备息屏自动锁定，并擦除内存密钥与数据。"
                    )
                ),
                ReleaseSection(
                    title = "高强度加密与多库隔离",
                    items = listOf(
                        "采用 PBKDF2WithHmacSHA256（310,000 次迭代 + 16 字节随机 Salt）与 AES-256-GCM 加密存储。",
                        "每个主密钥独立保存为本地 .enc 密码库，输入对应主密钥即可自动匹配解锁。",
                        "采用 .tmp + fsync + 原子重命名安全写入，并校验新建或改密时不与其他库密钥冲突。"
                    )
                ),
                ReleaseSection(
                    title = "防窥自定义安全键盘",
                    items = listOf(
                        "解锁与建库界面完全屏蔽系统软键盘，防止第三方输入法记录。",
                        "26 键主副双字符布局：点击输入主字符，上滑或长按输入副字符；关闭按键放大气泡。",
                        "支持大小写切换/锁定、123 数字面板与完整 ASCII 符号面板。"
                    )
                ),
                ReleaseSection(
                    title = "密码管理、群组与导入导出",
                    items = listOf(
                        "支持密码条目增删改查、实时模糊搜索、群组筛选/折叠与自定义群组管理。",
                        "内置 SecureRandom 随机强密码生成器（8–32 位可调），复制密码默认 30 秒后自动清空剪贴板。",
                        "支持 .yaml 明文预览、导出及编辑后导入，支持 .enc 导出备份与导入时检测重复密钥并提示合并。"
                    )
                )
            )
        )
    )

    fun readCurrentVersion(context: Context): AppVersionInfo {
        return runCatching {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            AppVersionInfo(
                versionCode = PackageInfoCompat.getLongVersionCode(packageInfo),
                versionName = packageInfo.versionName?.takeIf { it.isNotBlank() } ?: CURRENT_VERSION_NAME
            )
        }.getOrElse {
            AppVersionInfo(versionCode = 1L, versionName = CURRENT_VERSION_NAME)
        }
    }

    fun shouldShowReleaseNotes(
        lastSeenVersionCode: Long,
        lastSeenVersionName: String?,
        currentVersionCode: Long,
        currentVersionName: String
    ): Boolean {
        if (lastSeenVersionCode < 0L || lastSeenVersionName.isNullOrBlank()) {
            return true
        }
        return lastSeenVersionCode != currentVersionCode || lastSeenVersionName != currentVersionName
    }

    fun shouldAutoPrompt(context: Context): Boolean {
        val current = readCurrentVersion(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastCode = prefs.getLong(KEY_LAST_SEEN_VERSION_CODE, -1L)
        val lastName = prefs.getString(KEY_LAST_SEEN_VERSION_NAME, null)
        return shouldShowReleaseNotes(
            lastSeenVersionCode = lastCode,
            lastSeenVersionName = lastName,
            currentVersionCode = current.versionCode,
            currentVersionName = current.versionName
        )
    }

    fun markCurrentVersionSeen(context: Context) {
        val current = readCurrentVersion(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_SEEN_VERSION_CODE, current.versionCode)
            .putString(KEY_LAST_SEEN_VERSION_NAME, current.versionName)
            .apply()
    }
}
