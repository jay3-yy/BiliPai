# BPX v2 扩展开发契约

新扩展使用 BPX v2。宿主负责渲染界面，作者提供规则或脚本。传统内容源 `.bilipai.js` 使用独立的 `BiliPaiPlugin` 和 `requiredApi`（当前支持 1、2）。传统接口使用同步 HTTP、`response.code` 和 `BiliPai.dom.parse`，请勿直接套用 BPX 示例。

## 最小示例

保存为 `hello.bpx.js`。在插件中心导入并启用后，从视频详情快捷菜单触发。省略 `entry` 时，宿主调用 `onAction`。

```js
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "community.example.hello",
    name: "查看标题",
    version: "1.0.0",
    author: { name: "示例作者" },
    mounts: [{ slot: "action.menu" }],
    permissions: { videoContext: ["metadata"] }
  },
  handlers: {
    onAction(ctx) { return { toast: ctx.title || "暂无标题" } }
  }
}
```

脚本用可静态提取的字面量声明 `manifest`。纯声明式 `.bpx.json` 顶层直接写清单字段。单文件上限 192 KiB。ID 匹配 `^[a-z0-9]+(\.[a-z0-9_]+){1,4}$`，最多 64 个字符。填写非空 `name`、`author.name` 和至少一个 `mounts`。同一插槽内的挂载 `id` 唯一，默认 `main`。可以补充 `description`、`license` 和 `licenseNote`。

## 版本兼容与迁移

| 字段 | 作用 | 处理方式 |
| --- | --- | --- |
| `bpxVersion` | 协议版本 | 支持 1 和 2。v1 进入兼容维护期，工具给出 `DEPRECATED_BPX_VERSION` 提示，仍可安装。未知协议拒绝加载。历史清单缺省时按 2 处理。 |
| `minAppVersionCode` | 可选的最低应用版本码 | 正整数，上限 2147483647。取作者要求、功能要求与订阅源下限的最大值。v2 源条目下限为 685，评论输入为 686。v1 未指定时 1 表示没有额外要求。 |
| `version` | 扩展自己的发行版本 | 使用 `1.2.0`、`1.2.0-rc.2` 等版本号。相同核心版本下，正式版高于预发布版，数字标识按数值排序，忽略 `+build`。历史清单缺省按 `1.0.0` 处理。 |
| `registryVersion` | 订阅源格式 | 目前为 1，独立于 BPX 协议。缺省按 1 处理。 |

升级扩展时保留原 ID，提高 `version`。使用新增能力时，声明所需最低版本码。订阅列表先检查条目，下载后再检查源码清单。本地文件、粘贴、回退和恢复也检查清单。不兼容的更新不能覆盖当前安装。老客户端可能忽略清单新增字段，发布时务必保留源条目的最低版本码。

- v1 迁移到 v2 时，先保留原处理函数与权限，再分别启用新入口。非详情菜单、生命周期事件和评论脚本按键要求 v2。
- `BiliPai.bpxVersion` 表示宿主支持的最高协议版本，`BiliPai.appVersionCode` 表示应用版本码。早期客户端可能没有这两个属性，可选功能应先检测对应方法是否存在。
- 兼容版本仅新增可选字段。弃用时先在校验器和类型说明中给出替代方案，保留旧协议读取能力。破坏性变更须升级协议并提供迁移说明。当前没有 v1 停用日期。
- 旧皮肤的 `PLAYER_CHROME` 映射到 `PLAYER_PROGRESS`。弹幕时间优先写 `timeSec`，旧 `timeMs` 仍可读取。请勿同时提供两种时间单位。

## 十三个插槽

脚本处理函数接收按权限裁剪的 `ctx` 和类型化 `settings`。下表前十项可以省略 `mount.entry`，也可指定自定义函数名。所有函数都放在 `handlers` 中。

| 插槽 | 默认入口与时限 | 输入与返回 |
| --- | --- | --- |
| `detail.companion` | `onOpenSheet`，25 秒 | 视频元数据、字幕。返回 `{ blocks, title?, pageId?, navigation? }`，可用第三个参数 `emit` 推送完整文档。支持 `markdown`、`timestamps`、`kv`、`callout`、`table`、`form`、`list`、`imageCard`、`managedAi`、`actions`。交互按钮/列表/卡片可用 `callbackAction` 和 `callbackPayload` 回传到 `ctx.callback`；`navigation: "push" | "pop" | "replace"` 支持多级页面返回栈。 |
| `action.menu` | `onAction`，10 秒 | 根据 `target` 提供上下文。返回至少一个有效的 `toast`、`copyText`、`openUri`、`sheet`。 |
| `player.track` | `loadTracks`，12 秒 | 视频元数据。返回章节 `markers[{startSec,endSec,label}]`、字幕 `subtitles[{fromSec,toSec,content}]` 或弹幕 `danmaku[{timeSec,text}]`。 |
| `player.control` | `onPlayerEvent`，2 秒（离线） | 仅 BPX v2 脚本。订阅 `player.started`、`player.position`（每 5 秒节流）、`player.paused`、`player.ended`、`player.rateChanged`。返回 `{ action: "none" | "seek" | "setRate" | "pause" | "toast", seekSec?, playbackRate?, toast?, reason? }`。`seek`/`setRate`/`pause` 需声明 `permissions.playerControl: true`，倍速限制 `0.25..3.0` 并执行 1.5 秒冷却与 3 秒去重。 |
| `home.lens` | `rerankCandidates`，2.5 秒 | 最多 60 条 `candidates` 和可选 `consumedBvids`。返回 `[{bvid,score,reasonBadge}]`。仅重排已有候选，不创建频道。 |
| `channel.feed` | `loadChannelFeed`，15 秒 | 仅 BPX v2 脚本。接收 `{ channelId, page, pageSize, cursor?, filter? }`，返回 `{ items: BpxFeedItem[], categories?, layout?, hasMore?, nextCursor?, emptyHint? }`（最多 200 条）。宿主渲染全屏频道页（支持分类筛选、列表/网格/海报布局、常看收藏、断点续播与频道内搜索）。条目可返回 `bvid`、`openUri` 或声明 `externalPlayback: true` 后返回外部媒体字段（`mediaKind`、`mediaId`、`detailId`、`playable`、`isLive`、`epgNow`、`streams`、`meta`）。 |
| `search.source` | `search`，10 秒 | 仅 BPX v2 脚本。接收 `{ query, page, pageSize }`，返回 `{ items: BpxFeedItem[], layout?, hasMore?, total? }`（校验规则同 `channel.feed`，支持直达站内外部媒体播放或详情）。 |
| `media.detail` | `loadMediaDetail`，15 秒 | 仅 BPX v2 脚本，需 `permissions.externalPlayback: true`。接收 `{ detailId, mediaId?, itemTitle?, mediaKind?, meta? }`，返回 `{ id?, title, subtitle?, description?, coverUrl?, backdropUrl?, authorName?, mediaKind?, statusText?, tags?, isLive?, epgList?, groups, related?, openUri?, meta? }`，用于番剧多季选集、剧集与直播 EPG 节目单。 |
| `media.resolve` | `resolveMedia`，15 秒（不缓存） | 仅 BPX v2 脚本，需 `permissions.externalPlayback: true`。接收 `{ mediaId, episodeId?, itemTitle?, mediaKind?, isLive?, preferredQuality?, meta? }`，返回 `{ title?, subtitle?, coverUrl?, isLive?, streams, subtitles?, danmaku?, chapters?, defaultStreamIndex? }`。支持多线路、音画分离（`url` + `audioUrl` 自动 `MergingMediaSource` 合成）、HLS/DASH/FLV/MP4、远程与内嵌字幕、外挂弹幕、章节打点，以及过期/断流自动重新解析。 |
| `community.craft` | `enhanceComments`，2.5 秒 | 根据 `comments` 返回 `pinnedCard` 和 `foldRpids`。保留字符串形式的长评论 ID。 |
| `comment.composer` | `composer.tabs`，脚本按键 10 秒 | JSON 支持键盘、颜文字和表情。JS 的 `action: "script"` 按键先用按键 `entry`，否则用挂载 `entry`，至少指定一处。返回 `insertText`、`replaceText`、`choices` 或 `toast`。只编辑草稿，发送由用户决定。 |
| `feed.pipe` | 声明式 `rules` | 使用 hide、fold、badge、rewriteTitle。`fold` 与 `hide` 都会从主列表过滤命中项，`badge` 写入推荐理由。最多 256 条规则，条件深度最多 16，正则最多 512 字符。不调用 JS 批处理函数。 |
| `theme.skin` | 声明式 `skin` | 设置 `surfaces` 与 `tokens.light`、`tokens.dark`、`tokens.liquidGlass`。填写至少 4 字符的 `licenseNote`。若指定 `tintOpacity`，范围为 0.08 至 0.45。 |

## 权限与运行时

- `permissions.videoContext` 允许 `metadata`、`subtitles`、`comments`、`candidates`、`historySummary`、`playbackPosition`。只传当前入口可用的内容。`historySummary` 仅提供已消费的视频 ID 摘要。
- 菜单 `target` 可选 `video_detail`（默认）、`video_card`、`related_video`、`comment`、`player_more`。评论入口需要 `comments` 才能读 `ctx.comment`，播放器入口需要 `playbackPosition` 才能读 `positionMs`。
- `draftRead` 仅在用户点击评论脚本按键时提供 `draft` 与 `selection`。复制和打开 HTTPS 外链分别需要 `clipboardWrite`、`openExternalLink`。`managedAi`（目前支持 `["summarize_authorized_window"]`，要求应用版本码 ≥ 701 开放宿主推理）允许 `detail.companion` 返回 `type: "managedAi"` 区块，由宿主复用 BiliPai AI 配置并在用户确认后完成区间字幕摘要，脚本不接触模型密钥或任意提示词。`externalPlayback`（仅 BPX v2 脚本）授权扩展使用 `media.detail` / `media.resolve` 及在频道/搜索中返回可播放外部媒体条目，宿主经独立无 B 站凭证播放器渲染，支持画中画、手势、字幕、弹幕、换台与断点续播。
- `BiliPai.http.get/post/request` 异步返回 `{status,ok,body,headers,finalUrl}`，`request(url, { method?, body?, headers?, followRedirects? })` 支持 `GET`/`POST`/`PUT`/`PATCH`/`DELETE`/`HEAD` 与可选受控重定向（最多 5 跳，逐跳校验白名单并跨域剥离 `Authorization`），单次响应体上限 6 MiB。`streamSse(url, init, onEvent)` 通过回调传递 `{data}`，完成时不返回响应对象。`networkDomains` 最多 64 项，支持精确公网域名与受控公网多级通配子域（如 `*.googlevideo.com`、`*.ytimg.com`，禁止 `*` 与顶级/公共二级后缀通配）；若需接入用户自建服务，可声明 `permissions.userDomains: true` 并搭配 `type: "url"` 设置项（无默认值），宿主仅对用户手动填写并校验通过的公网 HTTPS 域名放行。脚本 HTTP 仅允许 HTTPS 且阻断本机/内网 SSRF；外部媒体流 URL 独立允许公网 HTTP/HTTPS 且同样阻断本机/内网与凭据注入。宿主不提供 B 站登录 Cookie。
- `BiliPai.html.parse(html, baseUri?)` 支持 `select`、`selectOne`。`BiliPai.crypto` 提供 md5、sha256、hmacSha256、base64Encode、base64Decode。`storage: true` 开放异步 `BiliPai.storage.get/set/remove/clear`，按账号与扩展隔离，单值最多 64 KiB，最多 128 个键。
- 使用 `BiliPai.log` 或 `console` 记录非敏感信息。独立 QuickJS 进程限制为 24 MiB 内存、1 MiB 栈。没有浏览器 DOM、fetch、WebSocket 或 `BiliPai.ws`。
- `settings` 控件支持 header、divider、switch、segment、select、slider、text、secret、url、stringList。用 `visibleWhen: {key, equals}` 控制显示。可编辑项的 key 唯一。`secret` 与 `url` 禁止默认值。密钥不写进源码或日志。
- `permissions.events` 可订阅 installed、updated、enabled、settingsChanged、restored、accountChanged、resumed。实现 `handlers.onEvent({type, version, sequence})`。回调离线运行，限时 2 秒，不提供设置或身份信息，不保证重放。

## 自检与发布

主仓库使用 `plugins/tools/`，独立仓库使用 `scripts/`。以下命令从主仓库根目录执行。

```bash
node plugins/tools/create-bpx.mjs community.example.demo --slot=detail.companion
node plugins/tools/validate-bpx.mjs ./demo --target-app-code=686
node plugins/tools/run-bpx.mjs ./demo/demo.bpx.js --target-app-code=686
```

静态检查不执行扩展。社区工具额外检查源码可读性、疑似混淆和正则风险。使用 `node --test plugins/tools/bpx-compatibility.test.mjs` 可单独检查兼容行为。错误阻止通过，警告保留预览和投稿能力。未提供目标版本时，校验器报告最低要求，试跑器按参考应用版本执行。仅试跑可信代码，Node 模拟器无法代替 QuickJS 的隔离、网络和原生渲染。发布工具 `build-registry.mjs` 自动计算每个条目的最低版本，`--min-app-version-code` 只能提高下限。签名覆盖规范化扩展源码，请把硬性要求写入源码清单。
