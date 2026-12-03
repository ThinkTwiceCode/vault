# Vault — 安卓离线密码管理软件

纯离线、零网络权限、支持多密钥多库隔离的安卓原生密码管理工具（Kotlin + Jetpack Compose + Material 3）。

## 核心特性

- **零网络权限**：`AndroidManifest.xml` 不声明 `INTERNET` 权限，且关闭云备份（`allowBackup="false"`）。
- **多密钥多库隔离**：采用 `PBKDF2WithHmacSHA256`（310,000 次迭代，16 字节独立随机 Salt）+ `AES-256-GCM`（12 字节随机 IV，128 位 Tag），每个主密钥独立存为 `files/vaults/vault_<uuid>.enc`，采用 `.tmp` + `fsync` + 原子重命名写入。
- **防窥安全键盘**：内置 26 键主副双字符（点击输入主字符、上滑或长按输入副字符）、`123` 九宫格数字与完整 ASCII 符号面板，关闭按键放大气泡并完全禁用系统软键盘。
- **系统级安全加固**：启用 `FLAG_SECURE` 防截屏与后台遮罩；后台超时 30 秒或锁屏自动擦除内存密钥并返回解锁页；Android 13+ 敏感剪贴板标记并在 30 秒后自动清空。
- **群组管理与导入导出闭环**：支持按群组筛选/折叠与全局模糊搜索；支持按群组聚合的 YAML 明文预览/复制/SAF 导出与导入，以及 `.enc` 密文库导入导出。

## 本地开发与构建

1. 使用 Android Studio（Ladybug 2024.2 或更高版本，JDK 17）直接打开项目根目录。
2. 等待 Gradle 自动同步依赖后即可运行或执行单元测试：
   ```bash
   gradle testReleaseUnitTest
   gradle assembleDebug
   ```

## GitHub Actions 自动签名打包配置

1. 本地生成发布签名密钥库 `release.jks`：
   ```bash
   keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias vault_release
   ```
2. 将 `release.jks` 转为单行 Base64：
   ```bash
   base64 -w 0 release.jks
   ```
3. 在 GitHub 仓库的 **Settings → Secrets and variables → Actions** 中添加以下 4 个 Secrets：
   - `KEYSTORE_BASE64`
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
4. 推送 `v*` 标签（如 `git tag v1.0.0 && git push origin v1.0.0`）将自动执行单元测试、构建混淆签名 APK 并发布至 GitHub Release；也可在 Actions 页面手动触发 `workflow_dispatch`。
