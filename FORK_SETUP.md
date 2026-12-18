# Fork 自动化说明（workbuddy-biliPai 分支）

本 fork（`cfjtt/BiliPai`）在原作者 [jay3-yy/BiliPai](https://github.com/jay3-yy/BiliPai) 基础上增加了：

- 冷启动「音浪跳字 · 幕布上移」全屏开屏动画（纯黑/纯白无图标，`BrandSplashOverlay.kt` / `SplashFlyout.kt` / `SplashFlyoutMotion.kt`）
- 系统开屏透明无图标，Compose 层直接接管，不闪旧图标
- 开屏等待首页页面布局完成后再退场（`SplashHomeReadyPolicy.kt`）
- 自动更新源指向**本仓库自己的 GitHub Release**（`AppUpdateRepository.kt`，`owner=cfjtt`、`name=BiliPai`；CI 构建自动使用当前仓库 owner/name）

## 分支与工作流

- 工作分支：`workbuddy-biliPai`（代码、同步合并、workflow、Release 都基于这个分支）
- 默认分支 `main` 只保留一份 `upstream-sync.yml` 作为定时任务入口（GitHub 定时任务只会在默认分支上运行），它实际操作的目标始终是 `workbuddy-biliPai`
- 所有上游自带的 workflow（Build / ComposeReports / QualityChecks / bpx-submission-bot / deploy-docs-site）及旧的个人 workflow 均已删除

| 工作流 | 触发 | 作用 |
| --- | --- | --- |
| `Fork Release APK` (`fork-release.yml`) | push 到 `workbuddy-biliPai`（相关路径变更）/ 手动 | 临时覆盖 `versionCode = 上游 versionCode * 100000 + run_number`、`versionName = <上游>-fork.<run_number>`，构建 dev 变体（R8 + 资源裁剪 + baseline profile），把 APK、`build-metadata.json`、`checksums.txt` 发布到本仓库 GitHub Release（tag 指向 `workbuddy-biliPai` 的构建提交） |
| `Sync Upstream` (`upstream-sync.yml`) | 每天 02:17 UTC（北京时间 10:17）/ 手动 | 检测 `jay3-yy/BiliPai` `main` 新提交 → 合并到 `workbuddy-biliPai`（冲突时 `-X ours` 保留 fork 改动，并自动移除上游自带 workflow）→ 推送后触发 `Fork Release APK` |

应用内「检查更新」通过 `AppUpdateChecker` 读取 `https://api.github.com/repos/cfjtt/BiliPai/releases`，
比较 `build-metadata.json` 的 `versionCode` 与当前安装包，发现新版本后直接下载 Release 中的 APK 安装。

## 签名 Secrets

工作流支持以下任一方案（在仓库 `Settings → Secrets and variables → Actions` 配置）：

- 方案 A（推荐）：`RELEASE_KEYSTORE_BASE64`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`
- 方案 B（兼容旧配置）：`CUSTOM_DEV_SIGNING_BUNDLE`（包含 `bilipai-custom-dev.jks` 与 `signing.env` 的 zip 的 base64）

未配置时退回 debug 签名构建，跨版本自动安装会因签名不一致失败。
