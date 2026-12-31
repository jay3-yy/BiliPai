#!/usr/bin/env node
/**
 * BiliPai Extension 2.0 (.bpx v2) 工程脚手架（带完整 TypeScript 类型补全）
 *
 * 用法:
 *   node plugins/tools/create-bpx.mjs <扩展ID> [--slot=detail.companion] [输出目录]
 *
 * 示例:
 *   node plugins/tools/create-bpx.mjs community.demo.quick_note --slot=detail.companion
 */
import { actionTargets, eventNames, slots as SLOTS } from './bpx-capabilities.mjs'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const ID_REGEX = /^[a-z0-9]+(\.[a-z0-9_]+){1,4}$/

const args = process.argv.slice(2)
const slotArg = args.find((a) => a.startsWith('--slot='))
const positional = args.filter((a) => !a.startsWith('--'))

const extId = positional[0]
const slot = slotArg ? slotArg.split('=')[1] : 'detail.companion'

if (!extId || extId.length > 64 || !ID_REGEX.test(extId)) {
  console.error('用法: node plugins/tools/create-bpx.mjs <反向域名ID> [--slot=detail.companion] [输出目录]')
  console.error('示例: node plugins/tools/create-bpx.mjs community.myname.note_helper --slot=detail.companion')
  process.exit(1)
}
if (!SLOTS.includes(slot)) {
  console.error(`不支持的 --slot="${slot}"，可选值: ${SLOTS.join(' | ')}`)
  process.exit(1)
}

const targetArg = args.find(a => a.startsWith('--target='))
const target = targetArg?.slice('--target='.length) ?? 'video_detail'
const eventsArg = args.find(a => a.startsWith('--events='))
const events = eventsArg ? eventsArg.slice('--events='.length).split(',') : []
if (targetArg && (slot !== 'action.menu' || !actionTargets.includes(target))) {
  console.error('请为 action.menu 选择有效位置', actionTargets.join(', '))
  process.exit(1)
}
if (events.length && (['theme.skin', 'feed.pipe', 'comment.composer'].includes(slot) || events.some(e => !eventNames.includes(e)) ||
    events.length !== new Set(events).size)) {
  console.error('仅脚本可订阅事件，可选事件为', eventNames.join(', '))
  process.exit(1)
}

const shortName = extId.split('.').pop()
const outDir = path.resolve(positional[1] || shortName)
if (fs.existsSync(outDir)) {
  console.error(`输出目录已存在: ${outDir}`)
  process.exit(1)
}
fs.mkdirSync(outDir, { recursive: true })

const dtsPath = fileURLToPath(new URL('../types/bpx-env.d.ts', import.meta.url))
const dts = fs.readFileSync(dtsPath, 'utf8')

const isDeclarative = slot === 'feed.pipe' || slot === 'theme.skin' || slot === 'comment.composer'
const mainFileName = isDeclarative ? `${shortName}.bpx.json` : `${shortName}.bpx.js`

const contextGrant = {
  'action.menu': target === 'comment' ? 'comments' : target === 'player_more' ? 'playbackPosition' : 'metadata',
  'community.craft': 'comments',
  'home.lens': 'candidates',
  'player.control': 'playbackPosition',
}[slot] || 'metadata'
const handlerExample = {
  'home.lens': 'return ctx.candidates.map((item, index) => ({ bvid: item.bvid, score: -index }));',
  'player.track': 'return { markers: [{ startSec: 0, label: "开场" }], subtitles: [], danmaku: [] };',
  'player.control': 'return { action: "none" };',
  'channel.feed': 'return { items: [{ id: "1", title: "频道示例条目", bvid: "BV1xx411c7mD" }], hasMore: false };',
  'search.source': 'return { items: [{ id: "1", title: "搜索结果：" + (ctx.query || ""), bvid: "BV1xx411c7mD" }], hasMore: false, total: 1 };',
  'media.detail': 'return { id: ctx.detailId || "demo", title: ctx.itemTitle || "示例剧集", groups: [{ id: "s1", title: "第 1 季", episodes: [{ id: "ep1", title: "第 1 话", mediaId: "ep1" }] }] };',
  'media.resolve': 'return { title: ctx.itemTitle || "示例流", streams: [{ id: "hd", title: "超清", url: "https://example.com/demo.m3u8", mimeType: "application/x-mpegURL" }] };',
  'community.craft': 'return { pinnedCard: { title: "评论速览", summary: "共 " + ctx.comments.length + " 条评论" }, foldRpids: [] };',
  'action.menu': target === 'comment'
    ? 'return { toast: "评论字数 " + Array.from(ctx.comment.content).length };'
    : target === 'player_more'
      ? 'return { toast: "已播放 " + Math.floor(ctx.positionMs / 1000) + " 秒" };'
      : 'return { toast: ctx.title || "视频" };',
  'detail.companion': 'return { blocks: [{ type: "markdown", content: ctx.title || "当前视频" }] };'
}[slot]

const mainContent =
  slot === 'comment.composer'
    ? JSON.stringify(
        {
          bpxVersion: 2,
          id: extId,
          name: shortName,
          version: '1.0.0',
          description: '自定义评论键盘与常用语模板示例',
          license: 'MIT',
          author: { name: 'YourName', biliMid: 10000 },
          mounts: [{ slot: 'comment.composer', id: 'composer_main', title: shortName, priority: 5 }],
          settings: [
            { key: 'custom_phrases', type: 'stringList', title: '常用语（每行一条）', default: ['感谢课代表省流，已三连！', '蹲一个出处/BGM {{cursor}}'] }
          ],
          composer: {
            tabs: [
              {
                id: 'quick_keys',
                title: '快捷键盘',
                layout: 'keyboard',
                columns: 4,
                keys: [
                  { label: '时间点', insert: '{{time}} ', style: 'accent', span: 2 },
                  { label: '「」', insert: '「{{selection}}{{cursor}}」', variants: ['【{{selection}}{{cursor}}】', '（{{selection}}{{cursor}}）'] },
                  { label: '退格', action: 'backspace', style: 'muted' },
                  { label: '@对方', insert: '{{replyTo}} {{cursor}}' },
                  { label: '日期', insert: '{{date}} ' },
                  { label: '换行', action: 'newline', style: 'muted' },
                  { label: '撤销', action: 'undo', style: 'muted' }
                ]
              },
              {
                id: 'phrases',
                title: '我的常用语',
                layout: 'kaomoji',
                settingsKey: 'custom_phrases',
                keys: []
              }
            ]
          }
        },
        null,
        2
      ) + '\n'
    : slot === 'theme.skin'
    ? JSON.stringify(
        {
          bpxVersion: 2,
          id: extId,
          name: shortName,
          version: '1.0.0',
          description: '三材质自适应光学主题示例',
          license: 'CC-BY-4.0',
          licenseNote: '原创配色方案，采用 CC-BY-4.0 协议允许社区分享',
          author: { name: 'YourName', biliMid: 10000 },
          mounts: [{ slot: 'theme.skin', id: 'skin_main', title: shortName }],
          skin: {
            surfaces: ['HOME_TOP_CHROME', 'HOME_BOTTOM_BAR'],
            tokens: {
              light: { topAtmosphereTint: '#F4F8FD', bottomBarTrimTint: '#EAF2FC', bottomBarSelectedTint: '#3668B0' },
              dark: { topAtmosphereTint: '#161B24', bottomBarTrimTint: '#1B2230', bottomBarSelectedTint: '#7DB0FF' },
              liquidGlass: { surfaceTint: '#BDD8FF', tintOpacity: 0.2 }
            }
          }
        },
        null,
        2
      ) + '\n'
    : slot === 'feed.pipe'
      ? JSON.stringify(
          {
            bpxVersion: 2,
            id: extId,
            name: shortName,
            version: '1.0.0',
            description: '自定义推荐流净化与角标管线',
            license: 'MIT',
            licenseNote: 'MIT 开源规则包',
            author: { name: 'YourName', biliMid: 10000 },
            mounts: [{ slot: 'feed.pipe', id: 'pipe_main', title: shortName }],
            rules: [
              {
                condition: { field: 'durationSec', op: 'ge', value: 1200 },
                action: 'badge',
                text: '长视频'
              }
            ]
          },
          null,
          2
        ) + '\n'
      : `/// <reference path="./bpx-env.d.ts" />

/** @type {BpxPackage} */
globalThis.BPX = {
  manifest: {
    bpxVersion: 2,
    id: "${extId}",
    name: "${shortName}",
    version: "1.0.0",
    description: "一句话说明你的扩展解决什么痛点",
    license: "MIT",
    licenseNote: "MIT 开源脚本",
    author: {
      name: "YourName",
      biliMid: 10000,
      bio: "BiliPai 社区共创者"
    },
    mounts: [
      { slot: "${slot}", ${slot === 'action.menu' ? 'target: "' + target + '", ' : ''}id: "main", title: "${shortName}", entry: "handleSlot" }
    ],
    permissions: {
      videoContext: ["${contextGrant}"]${slot === 'player.control' ? ',\n      playerControl: true' : ''}${slot === 'media.detail' || slot === 'media.resolve' ? ',\n      externalPlayback: true' : ''}${events.length ? ',\n      events: ' + JSON.stringify(events) : ''}
    }
  },
  handlers: {
    ${events.length ? 'async onEvent(event) {\n      // 离线处理本扩展的状态变更。\n      return;\n    },\n    ' : ''}async handleSlot(ctx, settings) {
      BiliPai.log("INFO", "Running ${extId} on " + (ctx?.bvid || "context"));
      ${handlerExample}
    }
  }
};
`

fs.writeFileSync(path.join(outDir, 'bpx-env.d.ts'), dts, 'utf8')
fs.writeFileSync(path.join(outDir, mainFileName), mainContent, 'utf8')
console.log(`✨ 已创建 BiliPai .bpx 扩展工程: ${outDir}`)
console.log(`   主文件: ${path.join(outDir, mainFileName)}`)
const validator = fileURLToPath(new URL("./validate-bpx.mjs", import.meta.url))
console.log(`   本地体检命令: node "${validator}" "${outDir}"`)
