# Fork 自动化说明（自定义图标 + 暗夜流光全屏开屏 + 自动打包/更新）

本 fork 在原作者 [jay3-yy/BiliPai](https://github.com/jay3-yy/BiliPai) 基础上增加了：

- 自定义应用图标（桌面快捷方式，`IconSettingsScreen` → 自定义图标）
- 冷启动「暗夜流光」全屏开屏动画（`BrandSplashOverlay.kt` / `SplashFlyout.kt` / `SplashFlyoutMotion.kt`）
- 开屏等待首页页面布局完成后再退场（`SplashHomeReadyPolicy.kt`）
- 自动更新源改为**本仓库自己的 GitHub Release**（`AppUpdateRepository.kt`，owner/name 由 `bili.repo.owner` / `bili.repo.name` 注入，CI 自动使用当前仓库）

## 一次性配置步骤

1. **Fork 原仓库**：在 GitHub 打开 `https://github.com/jay3-yy/BiliPai` → Fork 到自己的账号（建议仓库名仍为 `BiliPai`）。
2. **推送本 fork 的修改**（在本地仓库目录执行）：

   ```bash
   # 若本地是浅克隆，先补全历史（避免推送时提示 shallow update not allowed）
   git fetch --unshallow origin || true
   git remote add fork https://github.com/<你的GitHub用户名>/BiliPai.git
   git push -u fork main
   ```

   若你的 GitHub 用户名不是 `chenfei`，请同时把 `gradle.properties` 中的 `bili.repo.owner` 改为你的用户名并提交（CI 构建的 APK 会自动使用当前仓库 owner，本地构建才依赖该配置）。

3. **启用 Actions**：进入 fork 仓库的 Actions 页面，点击启用工作流。上游自带的 `Build` 工作流需要原作者的 FCM secret，建议在 Actions 页面将其禁用，只保留本 fork 的两个工作流。

4. **配置签名 Secrets**（推荐；否则使用临时 debug 签名，跨构建无法覆盖安装）：

   ```bash
   keytool -genkeypair -v -keystore release.keystore -alias bilipai \
     -keyalg RSA -keysize 2048 -validity 10000 -storepass <storePassword> -keypass <keyPassword> \
     -dname "CN=BiliPai Fork"
   base64 -i release.keystore | pbcopy   # macOS；Linux 用 base64 -w0 release.keystore
   ```

   在 fork 仓库 `Settings → Secrets and variables → Actions` 新增 4 个 secret：
   `RELEASE_KEYSTORE_BASE64`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`。

5. **首次构建**：Actions → `Fork Release APK` → Run workflow。完成后在 Releases 页面得到
   `BiliPai-<版本>-fork.N-dev.apk`、`build-metadata.json`、`checksums.txt`。

## 自动化流程

| 工作流 | 触发 | 作用 |
| --- | --- | --- |
| `Fork Release APK` (`fork-release.yml`) | push 到 `main`（相关路径变更）/ 手动 | 临时覆盖 `versionCode = 上游 versionCode * 1000 + run_number`、`versionName = <上游>-fork.<run_number>`，构建 dev 变体（R8 + 资源裁剪 + baseline profile），上传 APK 与 `build-metadata.json` 到本仓库 GitHub Release |
| `Sync Upstream` (`upstream-sync.yml`) | 每天 02:17 UTC / 手动 | 检测 `jay3-yy/BiliPai` `main` 新提交 → 合并到本 fork `main`（冲突时自动 `-X ours` 保留 fork 侧改动）→ 推送后触发 `Fork Release APK` |

应用内「检查更新」通过 `AppUpdateChecker` 读取 `https://api.github.com/repos/<owner>/<repo>/releases`，
比较 `build-metadata.json` 的 `versionCode` 与当前安装包，发现新版本后直接下载 Release 中的 APK 安装。
