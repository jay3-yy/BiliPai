import declickbaitSource from '../../../plugins/bpx-cookbook/declickbait.bpx.json?raw'
import aisummarySource from '../../../plugins/bpx-cookbook/ai-summary.bpx.js?raw'
import externaldanmakuSource from '../../../plugins/bpx-cookbook/external-danmaku.bpx.js?raw'
import hiddengemslensSource from '../../../plugins/bpx-cookbook/hidden-gems-lens.bpx.js?raw'
import commentrepSource from '../../../plugins/bpx-cookbook/comment-rep.bpx.js?raw'
import threematerialskinSource from '../../../plugins/bpx-cookbook/three-material-skin.bpx.json?raw'
import menuSource from '../../../plugins/bpx-cookbook/menu-notes.bpx.js?raw'
import composerSource from '../../../plugins/bpx-cookbook/comment-formatter.bpx.js?raw'
import playerControlSource from '../../../plugins/bpx-cookbook/smart-player-control.bpx.js?raw'
import channelSearchSource from '../../../plugins/bpx-cookbook/channel-search-demo.bpx.js?raw'
import declarativeUiSource from '../../../plugins/bpx-cookbook/declarative-ui-demo.bpx.js?raw'

const lineCount = (source: string) => source.trim().split('\n').length

export type BpxSlotId =
  | 'action.menu'
  | 'comment.composer'
  | 'feed.pipe'
  | 'detail.companion'
  | 'player.track'
  | 'player.control'
  | 'home.lens'
  | 'channel.feed'
  | 'search.source'
  | 'community.craft'
  | 'theme.skin'

export interface BpxRecipe {
  id: string
  title: string
  slot: BpxSlotId
  slotLabel: string
  mountPreview: string
  format: 'json' | 'js'
  lines: number
  summary: string
  highlights: string[]
  docLink: string
  code: string
}

export const SLOT_META: Record<
  BpxSlotId,
  { label: string; mountLocation: string; contractHint: string }
> = {
  'action.menu': {
    label: '快捷菜单 (action.menu)',
    mountLocation: '详情、卡片、相关视频、评论、播放器更多菜单',
    contractHint: 'onAction 返回 toast、copyText、openUri 或 sheet。复制需 clipboardWrite，外链需 openExternalLink。'
  },
  'comment.composer': {
    label: '评论输入 (comment.composer)',
    mountLocation: '评论输入面板的扩展键盘',
    contractHint: '声明 composer.tabs。脚本按键指定 entry，读取草稿需 draftRead。返回 insertText、replaceText、choices 或 toast。'
  },
  'feed.pipe': {
    label: '推荐流净化与角标 (feed.pipe)',
    mountLocation: '首页推荐 / 热门 / 搜索卡片管线',
    contractHint:
      '在 rules 中声明 hide、fold、badge 或 rewriteTitle。只支持声明式规则。'
  },
  'detail.companion': {
    label: '详情页 AI 与伴侣面板 (detail.companion)',
    mountLocation: '视频简介下方「扩展胶囊」→ 同窗半屏玻璃面板',
    contractHint:
      '导出 async onOpenSheet(ctx, settings, emit)，支持 emit 流式输出 markdown / timestamps（点击直跳秒数）/ kv / callout / table / form / list / imageCard / managedAi（宿主托管区间摘要，需 permissions.managedAi） / actions，以及 navigation: "push" | "pop" | "replace" 多级页面。'
  },
  'player.track': {
    label: '播放器时间轴与外挂轨 (player.track)',
    mountLocation: '播放器进度条区间层 / 弹幕混流层 / 字幕菜单',
    contractHint:
      '导出 async loadTracks(ctx, settings)，返回 { markers?, danmaku?, subtitles? } 纯数据轨道，不直接操作播放器实例。'
  },
  'player.control': {
    label: '智能播放控制 (player.control)',
    mountLocation: '播放器事件监听（离线 2s 超时）',
    contractHint:
      '仅 BPX v2 脚本，订阅 player.started / player.position / player.paused / player.ended / player.rateChanged；导出 onPlayerEvent(ctx, settings) 返回 { action: "none" | "seek" | "setRate" | "pause" | "toast", seekSec?, playbackRate?, toast?, reason? }；seek/setRate/pause 需 permissions.playerControl = true。'
  },
  'home.lens': {
    label: '首页推荐重排 (home.lens)',
    mountLocation: '首页已有候选视频',
    contractHint:
      'mode="rerank" 导出 rerankCandidates(req, settings) 返回重排分数与推荐签。'
  },
  'channel.feed': {
    label: '独立频道内容源 (channel.feed)',
    mountLocation: '首页推荐流顶部频道条与插件中心「浏览频道」',
    contractHint:
      '仅 BPX v2 脚本，导出 async loadChannelFeed(ctx, settings) 返回 { items: BpxFeedItem[], hasMore?, nextCursor?, emptyHint? }（coverUrl 须匹配授权域名，openUri 须 openExternalLink: true，bvid 须合法 BV 号）。'
  },
  'search.source': {
    label: '聚合搜索源 (search.source)',
    mountLocation: '主搜索页扩展搜索条与插件中心「试搜」',
    contractHint:
      '仅 BPX v2 脚本，导出 async search(ctx, settings) 接收 { query, page, pageSize } 返回 { items: BpxFeedItem[], hasMore?, total? }。'
  },
  'community.craft': {
    label: '评论提炼与折叠 (community.craft)',
    mountLocation: '评论区顶部置顶摘要卡 / 刷屏折叠层',
    contractHint:
      '导出 enhanceComments(snapshot, settings)，返回 { pinnedCard?: { title, timestamps?, summary? }, foldRpids?: (string | number)[] }。'
  },
  'theme.skin': {
    label: '三材质光学主题装扮 (theme.skin)',
    mountLocation: '首页顶底栏 / 液态玻璃折射染色 / 进度条游标',
    contractHint:
      '纯 JSON 声明 skin.tokens.{light, dark, liquidGlass}，其中 liquidGlass.tintOpacity 须在 0.08..0.45 之间以保留实时折射采样，且必填 licenseNote。'
  }
}

export const STARTER_RECIPES: BpxRecipe[] = [
  {
    id: 'declickbait',
    title: '去标题党与热点刷屏折叠',
    slot: 'feed.pipe',
    slotLabel: 'FeedPipe · 规则快路径',
    mountPreview: '首页推荐卡片标题与推荐理由',
    format: 'json',
    lines: lineCount(declickbaitSource),
    summary: '正则剥离「震惊！」「家人们谁懂」等夸张前缀，温和折叠低赞超短视频，并为 30 分钟以上长视频打上「深度长片」角标。',
    highlights: ['使用原生规则引擎', '支持一键改词扫码直装'],
    docLink: '/cookbook/declickbait',
    code: declickbaitSource
  },
  {
    id: 'ai-summary',
    title: '视频页 AI 省流课代表',
    slot: 'detail.companion',
    slotLabel: 'DetailSheet · 流式玻璃面板',
    mountPreview: '视频简介下方「省流课代表」胶囊 → 半屏玻璃弹窗',
    format: 'js',
    lines: lineCount(aisummarySource),
    summary: '读取当前视频 CC 字幕，通过用户自配的 DeepSeek 接口流式输出核心要点，点击 [秒数] 芯片直接跳转播放器对应画面。',
    highlights: ['BYOK 自带密钥本地加密保存', 'SSE 逐字流式渲染 + 时间戳直跳'],
    docLink: '/cookbook/ai-summary',
    code: aisummarySource
  },
  {
    id: 'external-danmaku',
    title: '弹弹Play 外挂弹幕混流',
    slot: 'player.track',
    slotLabel: 'PlayerTrack · 外挂轨道混流',
    mountPreview: '播放器弹幕层',
    format: 'js',
    lines: lineCount(externaldanmakuSource),
    summary: '观看港澳台番剧或冷门生肉时，按视频标题与时长自动匹配第三方公开弹幕池，与原生弹幕轨无缝合流渲染。',
    highlights: ['精确域名白名单隔离', '不触碰 ExoPlayer 线程安全'],
    docLink: '/cookbook/external-danmaku',
    code: externaldanmakuSource
  },
  {
    id: 'hidden-gems-lens',
    title: '「冷门宝藏」推荐流透镜',
    slot: 'home.lens',
    slotLabel: 'HomeLens · 算法重排透镜',
    mountPreview: '首页推荐流与推荐理由',
    format: 'js',
    lines: lineCount(hiddengemslensSource),
    summary: '打破信息茧房：自动压低超大体量常看号权重，挖掘点赞/播放比极高的中小 UP 主精品长视频并附上推荐理由。',
    highlights: ['0 网络请求纯本地计算', '可调整播放量偏好'],
    docLink: '/cookbook/hidden-gems-lens',
    code: hiddengemslensSource
  },
  {
    id: 'comment-rep',
    title: '评论区「指路课代表」置顶卡',
    slot: 'community.craft',
    slotLabel: 'CommunityCraft · 社区精炼',
    mountPreview: '评论区首屏顶栏「指路速览卡」+ 刷屏折叠',
    format: 'js',
    lines: lineCount(commentrepSource),
    summary: '自动识别热评中的时间轴指路（如 02:15 正片开始）并提炼为评论顶栏可跳转卡片，同时温和折叠重复刷屏的抽奖评论。',
    highlights: ['评论指路秒变可点章节', '本地处理热评快照'],
    docLink: '/cookbook/comment-rep',
    code: commentrepSource
  },
  {
    id: 'three-material-skin',
    title: '三材质光学主题装扮（霜樱玻璃）',
    slot: 'theme.skin',
    slotLabel: 'ThemeSkin · 三材质自适应',
    mountPreview: '首页顶底栏氛围 + 液态玻璃折射染色 + 进度条游标',
    format: 'json',
    lines: lineCount(threematerialskinSource),
    summary: '严格遵循 MD3 / Miuix / 液态玻璃正交分工：亮暗双色语义适配，开启液态玻璃时自动退让为 0.22 透光折射染色。',
    highlights: ['0 代码纯数据安全包', '液态玻璃实时折射不糊底'],
    docLink: '/cookbook/three-material-skin',
    code: threematerialskinSource
  },
  {
    id: 'menu-notes', title: '随手摘录', slot: 'action.menu', slotLabel: '快捷菜单',
    mountPreview: '视频卡片、相关推荐、评论、播放器更多菜单', format: 'js',
    lines: lineCount(menuSource), code: menuSource,
    summary: '从不同菜单复制当前选中的视频、评论或时间点。',
    highlights: ['按入口选择上下文', '订阅启用与更新事件'],
    docLink: '/guides/slots#menu'
  },
  {
    id: 'comment-formatter', title: '评论排版与防剧透助手', slot: 'comment.composer', slotLabel: '评论输入',
    mountPreview: '评论扩展键盘', format: 'js', lines: lineCount(composerSource), code: composerSource,
    summary: '把草稿中的时间点整理为目录，确认后再替换。',
    highlights: ['按键单独指定处理函数', '仅在用户触发时读取草稿'],
    docLink: '/guides/slots#composer'
  },
  {
    id: 'smart-player-control', title: '智能倍速与片头跳过', slot: 'player.control', slotLabel: 'PlayerControl · 智能播控',
    mountPreview: '播放器事件受控调度（带防循环冷却）', format: 'js', lines: lineCount(playerControlSource), code: playerControlSource,
    summary: '在片头自动跳过或根据视频时长切换默认倍速，全程离线执行并由宿主强制冷却保护。',
    highlights: ['离线 2s 快速回调', 'permissions.playerControl 显式授权'],
    docLink: '/reference/spec'
  },
  {
    id: 'channel-feed-demo', title: '独立频道内容源示例', slot: 'channel.feed', slotLabel: 'ChannelFeed · 独立频道',
    mountPreview: '扩展卡片「浏览频道」分页列表', format: 'js', lines: lineCount(channelSearchSource), code: channelSearchSource,
    summary: '返回带封面图、角标和 BV 号跳转的分页内容流，适合专题榜单与第三方内容源。',
    highlights: ['支持游标/页码分页', '点击直跳站内视频或 HTTPS 外链'],
    docLink: '/reference/spec'
  },
  {
    id: 'search-source-demo', title: '聚合搜索源示例', slot: 'search.source', slotLabel: 'SearchSource · 聚合搜索',
    mountPreview: '主搜索页扩展搜索条 + 试搜面板', format: 'js', lines: lineCount(channelSearchSource), code: channelSearchSource,
    summary: '接入主搜索页关键词，扩展站外索引、词条或专题视频检索。',
    highlights: ['主搜索页一键直达', '与 channel.feed 共享 BpxFeedItem 契约'],
    docLink: '/reference/spec'
  },
  {
    id: 'declarative-ui-demo', title: '声明式表单与多级页面示例', slot: 'detail.companion', slotLabel: 'DetailSheet · 表单/列表/多级页',
    mountPreview: '视频详情伴侣多级玻璃面板', format: 'js', lines: lineCount(declarativeUiSource), code: declarativeUiSource,
    summary: '演示 form 表单收集、list 列表、imageCard 图文卡片与 push/pop 多级页面返回栈。',
    highlights: ['无需编写 Android UI', '自动适配 MD3 / Miuix / 液态玻璃'],
    docLink: '/reference/spec'
  }
]

export function buildCapsuleAiPrompt(slot: BpxSlotId, userGoal: string): string {
  const meta = SLOT_META[slot]
  const sample = STARTER_RECIPES.find((r) => r.slot === slot) || STARTER_RECIPES[0]
  const goalText =
    userGoal.trim() || '请在下方样板基础上帮我设计一个实用、简洁且符合规范的扩展'

  return `你现在是 BiliPai 扩展系统 2.0 (BPX v2) 专家开发者。请根据我的需求，输出一份**可直接粘贴进 BiliPai 在线校验台**的单文件扩展代码（不要省略任何字段，不要输出多余解释）。

## 我的创作需求
- 目标挂载插槽：${meta.label}（挂载位置：${meta.mountLocation}）
- 具体功能想法：${goalText}

## 必须严格遵守的硬性契约（违反任意一条将被校验器拦截）
1. 输出格式：纯规则、静态键盘或主题装扮输出单个 JSON 代码块（.bpx.json）；含动态逻辑输出单个 JS 代码块（使用 \`globalThis.BPX = { manifest: {...}, handlers: {...} }\`）。
2. 清单字段：\`bpxVersion\` 固定为 \`2\`；\`id\` 必须匹配 \`^[a-z0-9]+(\\.[a-z0-9_]+){1,4}$\`；\`version\` 为语义化版本（如 \`1.0.0\`）；包含 \`author: { name }\`，主题须有 \`licenseNote\`。
3. 严禁浏览器全局对象：代码运行在独立 QuickJS 沙盒，**禁止使用 \`window\`、\`document\`、\`fetch\`、\`XMLHttpRequest\`、\`localStorage\`、\`eval\`**。所有网络/解析/存储必须调用 \`BiliPai.http.{get,post,request,streamSse}\`、\`BiliPai.html.parse\`、\`BiliPai.crypto\`、\`BiliPai.storage.{get,set,remove,clear}\`。
4. 精确域名白名单：代码中访问的每一个固定外部域名，必须精确写入 \`manifest.permissions.networkDomains\`（禁止 \`*\` 通配符）；若需用户自填自定义 HTTPS 服务，请声明 \`permissions.userDomains: true\` 并添加无默认值的 \`{ type: "url" }\` 设置项。
5. 宿主垄断 UI：禁止返回 HTML 界面，必须按插槽契约返回结构化数据块（宿主会自动按 Material 3 / Miuix / 液态玻璃三材质渲染）。
6. 插槽专属提示：${meta.contractHint}

## 该插槽官方标准参考样板（若样板为 v1，请按上面的 v2 规范迁移）
\`\`\`${sample.format}
${sample.code}
\`\`\`

请直接给出完整可用的代码：`
}
