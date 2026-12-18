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
import { actionTargets, eventNames } from './bpx-capabilities.mjs'
import fs from 'node:fs'
import path from 'node:path'

const ID_REGEX = /^[a-z0-9]+(\.[a-z0-9_]+){1,4}$/
const SLOTS = ['feed.pipe', 'detail.companion', 'player.track', 'home.lens', 'community.craft', 'theme.skin', 'action.menu']

const args = process.argv.slice(2)
const slotArg = args.find((a) => a.startsWith('--slot='))
const positional = args.filter((a) => !a.startsWith('--'))

const extId = positional[0]
const slot = slotArg ? slotArg.split('=')[1] : 'detail.companion'

if (!extId || !ID_REGEX.test(extId)) {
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
if (events.length && (['theme.skin', 'feed.pipe'].includes(slot) || events.some(e => !eventNames.includes(e)) ||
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

const dts = `// BiliPai Extension 2.0 (.bpx v2 QuickJS) 本地类型定义
type BpxActionTarget = ${actionTargets.map(t => JSON.stringify(t)).join(' | ')};
interface BpxLifecycleEvent {
  type: ${eventNames.map(e => JSON.stringify(e)).join(' | ')};
  version: string;
  sequence: number;
}
interface BpxActionContext {
  target: BpxActionTarget;
  bvid?: string;
  cid?: number;
  title?: string;
  url?: string;
  positionMs?: number;
  comment?: { rpid: string; memberName: string; content: string };
}
declare namespace BiliPai {
  const http: {
    get(url: string, headers?: Record<string, string>): Promise<{ status: number; body: string; headers: Record<string, string> }>;
    post(url: string, body: string, headers?: Record<string, string>): Promise<{ status: number; body: string; headers: Record<string, string> }>;
    streamSse(
      url: string,
      init: { method?: 'GET' | 'POST'; headers?: Record<string, string>; body?: string },
      onEvent: (ev: { data: string }) => void | Promise<void>
    ): Promise<void>;
  };
  interface HtmlElementSnapshot {
    tagName: string;
    text: string;
    html: string;
    attrs: Record<string, string>;
    attr(name: string): string | null;
  }
  const html: {
    parse(markup: string, baseUri?: string): {
      title: string;
      text: string;
      select(selector: string, limit?: number): HtmlElementSnapshot[];
      selectOne(selector: string): HtmlElementSnapshot | null;
    };
  };
  const crypto: {
    md5(text: string): string;
    sha256(text: string): string;
    hmacSha256(key: string, msg: string): string;
    base64Encode(text: string): string;
    base64Decode(b64: string): string;
  };
  const storage: {
    get(key: string): Promise<string | null>;
    set(key: string, value: string): Promise<void>;
    remove(key: string): Promise<void>;
  };
  function log(level: 'debug' | 'info' | 'warn' | 'error', message: string): void;
  function log(message: string): void;
}
`

const isDeclarative = slot === 'feed.pipe' || slot === 'theme.skin'
const mainFileName = isDeclarative ? `${shortName}.bpx.json` : `${shortName}.bpx.js`

const contextGrant = {
  'action.menu': target === 'comment' ? 'comments' : target === 'player_more' ? 'playbackPosition' : 'metadata',
  'community.craft': 'comments',
  'home.lens': 'candidates',
}[slot] || 'metadata'
const handlerExample = {
  'home.lens': 'return ctx.candidates.map((item, index) => ({ bvid: item.bvid, score: -index }));',
  'player.track': 'return { markers: [{ startSec: 0, label: "开场" }], subtitles: [], danmaku: [] };',
  'community.craft': 'return { pinnedCard: { title: "评论速览", summary: "共 " + ctx.comments.length + " 条评论" }, foldRpids: [] };',
  'action.menu': target === 'comment'
    ? 'return { toast: "评论字数 " + Array.from(ctx.comment.content).length };'
    : target === 'player_more'
      ? 'return { toast: "已播放 " + Math.floor(ctx.positionMs / 1000) + " 秒" };'
      : 'return { toast: ctx.title || "视频" };',
  'detail.companion': 'return { blocks: [{ type: "markdown", content: ctx.title || "当前视频" }] };'
}[slot]

const mainContent =
  slot === 'theme.skin'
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
              liquidGlass: { surfaceTint: '#BDD8FF', refractionAccent: '#7DB0FF', tintOpacity: 0.2 }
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
                text: '长视频',
                tone: 'accent'
              }
            ]
          },
          null,
          2
        ) + '\n'
      : `/// <reference path="./bpx.d.ts" />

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
      videoContext: ["${contextGrant}"]${events.length ? ',\n      events: ' + JSON.stringify(events) : ''}
    }
  },
  handlers: {
    ${events.length ? 'async onEvent(event) {\n      // 离线处理本扩展的状态变更。\n      return {};\n    },\n    ' : ''}async handleSlot(ctx, settings) {
      BiliPai.log("info", "Running ${extId} on " + (ctx?.bvid || "context"));
      ${handlerExample}
    }
  }
};
`

fs.writeFileSync(path.join(outDir, 'bpx.d.ts'), dts, 'utf8')
fs.writeFileSync(path.join(outDir, mainFileName), mainContent, 'utf8')
console.log(`✨ 已创建 BiliPai .bpx 扩展工程: ${outDir}`)
console.log(`   主文件: ${path.join(outDir, mainFileName)}`)
console.log(`   本地体检命令: node plugins/tools/validate-bpx.mjs ${outDir}`)
