# `.bpx` v2 契约与 Schema 字典

本页是 BiliPai 外部扩展系统（`bpxVersion: 2`，向下兼容 `1`）的规范参考。AI 辅助开发可直接将全量单文件上下文 [`/llms-full.txt`](/llms-full.txt) 投喂给任意大模型；本地开发可使用 `plugins/types/bpx-env.d.ts` 获得完整类型补全。

---

## 1. 交付形态与识别规则

| 形态 | 适用场景 | 运行时路径 | 导入方式 |
| :--- | :--- | :--- | :--- |
| **`.bpx.json`** | 声明式推荐流净化规则、三材质光学色板皮肤 | **Kotlin 原生快路径**（零 JS 开销） | 订阅源 / 文件 / 粘贴源码 / 离线预览链接 |
| **`.bpx.js`** | 详情伴侣、快捷菜单、播放器轨道、首页透镜、评论净化 | **QuickJS 独立进程隔离沙盒**（24 MiB 内存 / 1 MiB 栈 / 硬超时） | 订阅源 / 文件 / 粘贴源码 / 离线预览链接 |

单文件大小上限 `192 KiB`。安装预览阶段仅静态提取 `manifest` 与权限清单，**绝不执行任何用户脚本**。

---

## 2. `manifest` 顶层字段规范

| 字段 | 类型 | 必填 | 校验规则与说明 |
| :--- | :--- | :---: | :--- |
| `bpxVersion` | `2`（兼容 `1`） | 是 | 推荐使用 `2`；`action.menu` 扩展位置与 `permissions.events` 必须为 `2` |
| `id` | `string` | 是 | 反向域名格式 `^[a-z0-9]+(\.[a-z0-9_]+){1,4}$`，长度 `5..64`，升级保持不变 |
| `name` | `string` | 是 | 展示名称，`1..32` 字符 |
| `version` | `string` | 是 | 标准语义化版本，如 `1.0.0` |
| `description` | `string` | 是 | 一句话核心用途说明（建议 `≤ 60` 字） |
| `author` | `AuthorInfo` | 是 | `{ name, biliMid?, github?, bio?, avatar? }`；提供 `biliMid` 时自动生成直达 B 站空间入口 |
| `mounts` | `MountDecl[]` | 是 | 至少声明 1 个挂载插槽；同槽位下 `id` 不可重复 |
| `permissions` | `Permissions` | 否 | 最小权限声明：`videoContext`、`networkDomains`、`storage`、`clipboardWrite`、`openExternalLink`、`events` |
| `settings` | `SettingField[]` | 否 | 9 种声明式设置控件，宿主自动渲染为 MD3 / Miuix / 液态玻璃原生设置页 |
| `licenseNote` | `string` | 条件 | 包含 `theme.skin` 插槽或投稿社区源时必填，声明原创或可再分发授权来源 |

---

## 3. 七大宿主插槽（Host Slots）契约总表

| `slot` 枚举值 | 挂载界面位置 | 超时与缓存 | 输入与输出契约 |
| :--- | :--- | :--- | :--- |
| `detail.companion` | 视频详情页伴侣胶囊 → 半屏面板 | `25s`（支持 `emit` 流式刷新） | 输入视频 `metadata` / `subtitles`；输出 `blocks`（`markdown`、`timestamps`、`kv`、`actions`） |
| `action.menu` | 5 类快捷入口：`video_detail` / `video_card` / `related_video` / `comment` / `player_more` | `10s` | 输入对应目标上下文（含可选 `positionMs` / `comment`）；输出 `toast` / `copyText` / `openUri` / `sheet` |
| `player.track` | 播放器进度条章节打点、外挂字幕轨、外挂弹幕 | `12s` · 缓存 `5m` | 输入视频元数据；输出 `markers`（秒）、`subtitles`（`fromSec`/`toSec`）、`danmaku`（`timeSec`） |
| `home.lens` | 首页推荐流重排与推荐理由徽标 | `2.5s` · 缓存 `60s` | 输入 `candidates`（含 `playCount`、`likeCount`、`durationSec`）；输出 `BpxLensScoreItem[]` |
| `community.craft` | 视频评论区顶栏摘要卡与刷屏折叠 | `2.5s` · 缓存 `2m` | 输入 `comments`（`rpid`、`memberName`、`content`、`likeCount`）；输出 `pinnedCard`、`foldRpids` |
| `feed.pipe` | 首页推荐/搜索卡片声明式过滤与角标 | 零 JS 原生快路径 | `.bpx.json` `rules`：`hide`、`fold`、`badge`、`rewriteTitle` |
| `theme.skin` | 顶栏、底栏与播放器三材质光学主题 | 零 JS 原生快路径 | `.bpx.json` `skin`：`light` / `dark` / `liquidGlass`（`tintOpacity: 0.08..0.45`） |

---

## 4. Schema 驱动配置项（`settings`）

宿主按 `AppUiStyle` 与液态玻璃开关自动渲染 9 种原生控件，支持 `visibleWhen: { key, equals }` 条件显隐：

- `header` / `divider`：分组标题与分隔线
- `switch`：布尔开关
- `segment` / `select`：分段选择与下拉菜单（需提供 `options`）
- `slider`：范围滑块（`min`、`max`、`step`、`unit`，且 `max > min`）
- `text` / `secret`：单行/多行文本与脱敏密钥输入（`secret` 严禁设置 `default`，导出备份时自动剥离）
- `stringList`：多行字符串/关键词列表

---

## 5. QuickJS 沙盒桥与安全边界

1. **可用桥接**：`BiliPai.http.{get, post, streamSse}`（返回 `{ status, ok, body, headers }`）、`BiliPai.html.parse`（原生 Jsoup DOM 查询，含嵌套 `.select()`/`.selectOne()`）、`BiliPai.crypto.{md5, sha256, hmacSha256, base64Encode, base64Decode}`、`BiliPai.storage.{get, set, remove}`（单值 ≤ 64 KiB，最多 128 键）、`BiliPai.log` / `console.*`。
2. **凭证零接触与 SSRF 防护**：`BiliPai.http` 物理无 Cookie，仅允许 `permissions.networkDomains` 中精确声明的 HTTPS 域名，自动拦截回环/私网/链路本地/`.local` 及 DNS 重绑定结果。
3. **签名与吊销**：社区扩展源使用 `build-registry.mjs` 生成签名清单（默认 **ECDSA P-256**，原生兼容 Android 8+ 全版本，亦支持 Ed25519）；支持 `revokedIds` 远程吊销拦截，连续 3 次执行异常自动熔断停用。
