# 选择 BPX 插槽

先看[协议、版本兼容和最小示例](../reference/spec.md)，再按用户从哪里触发扩展选择入口。[在线校验台](/playground) 提供八类示例。

## 推荐流过滤与主题

- `feed.pipe` 在清单声明 `rules`。例如用 `condition: { field: "durationSec", op: "ge", value: 1200 }` 匹配长视频，配合 `action: "badge", text: "长视频"`。复合条件用 `and` 或 `or`。
- `theme.skin` 用 `skin.surfaces` 选择位置。首页顶栏用 `HOME_TOP_CHROME`，底栏用 `HOME_BOTTOM_BAR`，进度条用 `PLAYER_PROGRESS`。颜色写入 `skin.tokens`，附上授权说明。

## 视频、评论与推荐

- `detail.companion` 提供半屏文档。流式更新时每次传完整的 `{ blocks }`。时间点用 `timestamps` 块中的 `items: [{timeSec, label}]`。
- `player.track` 提供结构化章节、字幕和弹幕。章节用 `markers`，字幕文本先转换为 `{fromSec, toSec, content}` 数组。
- `home.lens` 为已有视频打分，在 `reasonBadge` 中写简短推荐理由。需申请 `candidates`。
- `community.craft` 处理当前评论快照。用 `pinnedCard` 展示摘要，`foldRpids` 只包含需要折叠的评论 ID。

## 评论输入 {#composer}

从[评论排版示例](/playground?recipe=comment-formatter)开始。常用语和颜文字可直接使用 JSON 的 `composer.tabs`。脚本按键仅在用户点击后执行，`entry` 优先选按键自己的函数，其次选挂载函数。读取草稿需声明 `draftRead`，整段改写要经过用户确认。详见[评论输入指南](https://github.com/jay3-yy/BiliPai-Plugins/blob/main/docs/COMMENT_COMPOSER.md)。

## 快捷菜单 {#menu}

[随手摘录示例](/playground?recipe=menu-notes) 用多个入口分别处理视频、评论与当前播放时间。省略 `entry` 时使用 `onAction`。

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
