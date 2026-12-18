# BPX 插槽和生命周期事件

BiliPai 扩展系统的核心设计铁律是 **「插件产出结构化语义，宿主垄断三材质（MD3 / Miuix / 液态玻璃）渲染」**。你永远不需要操心圆角、字阶、暗色模式或模糊折射，只需向以下七个标准插槽返回干净的数据对象。

---

## 1. `feed.pipe` —— 信息流净水器与角标管线

作用于首页推荐、热门、搜索结果与视频页相关推荐流。

- **何时选纯 JSON 规则（`.bpx.json`）**：只需根据标题、时长、UP 主、播放/点赞数做 `hide`（隐藏）、`fold`（同类折叠为单行可展开胶囊）、`badge`（右上角毛玻璃语义签）或 `rewriteTitle`（正则净化标题）。宿主会将其编译为 **Kotlin 原生谓词树**，20 张卡片耗时 `< 0.2ms`。
- **何时选脚本批处理（`.bpx.js`）**：需要跨卡片聚合统计（例如「同一屏内相同词根的话题超过 3 条时折叠后两条」）。一次传入整批卡片快照，硬预算 `16ms`。

---

## 2. `detail.companion` —— 视频详情页胶囊与半屏玻璃面板

在视频简介/三连操作区下方生成一枚原生的快捷胶囊（如「省流总结」「导出到 Obsidian」）。点击后由宿主拉起 `AppModalBottomSheet`（自动适配液态玻璃同窗底板或 Miuix/MD3 模态圆角）。

支持的声明式文档块（`blocks`）：
- `markdown`：支持流式增量 `emit({ blocks })` 刷新，适合大模型逐字输出；
- `timestamps`：`[{ timeSec: 195, label: '核心架构拆解' }]`，用户点击任意芯片，宿主在主线程安全驱动 `ExoPlayer.seekTo`；
- `kv`：紧凑双列键值元数据卡；
- `actions` 支持授权后复制文本或打开外部 HTTPS 链接。

---

## 3. `player.track` —— 播放器时间轴与外挂弹幕/字幕轨

在不触碰播放器内核的前提下，为当前视频注入增量轨道：
- **时间轴标记段（`segments`）**：统一驱动进度条高能色块与自动跳过轻提示（自带 2 秒「撤销跳过」胶囊）；
- **外挂弹幕轨（`danmaku`）**：按毫秒时间戳返回补充弹幕，与主站弹幕池平滑混流渲染；
- **外挂双语字幕轨（`subtitles`）**：返回 SRT / VTT / 结构化 `cues`，直接出现在播放器原生字幕菜单中。

---

## 4. `home.lens` —— 首页顶栏算法透镜与跨源频道

支持两种 `mode`：
- `mode: "rerank"`（推荐流透镜）：接收本地候选池与观看反馈摘要，返回重排分数与一句简短推荐理由（如 `高赞播比 · 新人宝藏`）；
- `mode: "channel"`（跨源聚合频道）：用户勾选「固定到首页」后平级成为首页顶栏 Tab，自带原生分类筛选 Chip、搜索框、画中画、后台听流、投屏与 `BiliPai.ws` 直播弹幕接入。

---

## 5. `community.craft` —— 评论区提炼与弹幕词条

接收当前视频首屏热评快照，可提取带时间轴的「指路/课代表长评」生成评论区顶部的速览置顶卡，并将重复刷屏的抽奖/玩梗评论温和折叠。

---

## 6. `theme.skin` —— 三材质光学自适应装扮

零代码纯数据装扮层：
- 同时声明 `tokens.light`、`tokens.dark` 与 `tokens.liquidGlass`；
- **液态玻璃正交守则**：`liquidGlass.tintOpacity` 严格限制在 `0.08 ~ 0.45`，确保装扮色调优雅融入实时背景折射，绝不把玻璃糊成不透明贴图；
- 支持定制首页顶底栏氛围、个人页背景、播放器进度条拖动游标、三连粒子配色与状态插画。

---

## 7. `action.menu` 快捷操作

在 `mounts` 中声明位置和入口函数。每个位置都需要独立的挂载 ID。省略 `target` 时沿用视频详情入口。用户选择具体动作后，宿主才读取当前对象并调用 `handlers` 中的函数。

| `target` | 入口 | `permissions.videoContext` 与可读取的数据 |
| --- | --- | --- |
| `video_detail` | 视频详情快捷操作 | `metadata` 提供标题、视频和分集标识、简介、作者及链接 |
| `video_card` | 首页长按预览、视频卡片更多菜单 | `metadata` 提供当前卡片的视频信息 |
| `related_video` | 相关推荐操作面板 | `metadata` 提供用户选中的推荐视频信息 |
| `comment` | 评论长按和更多菜单 | `comments` 仅提供选中评论的 `comment.content`、`comment.memberName` 和字符串 `comment.rpid` |
| `player_more` | 播放器竖屏与全屏更多菜单 | `metadata` 提供当前视频信息，另授 `playbackPosition` 后才提供 `positionMs` |

返回 `{ toast }` 显示提示，`{ sheet: { blocks } }` 展示文档。返回 `copyText` 需要 `clipboardWrite: true`，返回 `openUri` 需要 `openExternalLink: true` 且仅支持 HTTPS。文档内按钮也遵守同一权限。权限属于整个扩展，宿主只会传入当前入口的数据。建议拆分不相关的动作以减少授权。

```bash
node plugins/tools/create-bpx.mjs demo.local.quote --slot=action.menu --target=comment --events=enabled,updated
node plugins/tools/validate-bpx.mjs ./quote
```

## 生命周期通知

BPX v2 脚本可以在 `permissions.events` 声明事件名，并实现 `handlers.onEvent(event)`。事件包含 `type`、`version` 以及本扩展会话内的 `sequence`。宿主按顺序尽力投递，队列满、切号或扩展状态变化时可能跳过旧通知。请让处理函数可重复执行，不依赖事件重放。

| 事件 | 触发条件 |
| --- | --- |
| `installed`、`updated` | 安装或替换成功且新版已启用 |
| `enabled` | 首次安装即启用，或从停用切换到启用 |
| `settingsChanged` | 已启用扩展的有效设置发生变化 |
| `restored` | 从本地加载已启用扩展 |
| `accountChanged` | 登录会话变化，未提供账号标识 |
| `resumed` | 退出外部脚本安全模式 |

回调在独立脚本进程内离线执行，限时 2 秒。已授权 `storage` 时可使用当前账号的扩展存储。回调不接收用户设置、密钥、视频或评论，返回值不触发界面动作。停用、卸载、熔断和暂停只由宿主记录，撤权后不再调用脚本。

参见仓库中的 `plugins/bpx-cookbook/menu-notes.bpx.js`。安装后可在插件中心的「插件活动记录」查看本次会话最近 80 条变更，切号后清空。单个扩展的事件处理结果可在「诊断日志」查看。
