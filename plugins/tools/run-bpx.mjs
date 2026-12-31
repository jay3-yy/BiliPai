#!/usr/bin/env node
/**
 * BiliPai BPX v2 电脑端本地沙盒试跑器（零依赖，兼容 Node 18+ / Bun）
 *
 * 在不连手机、不编译 App 的情况下，按与 Android 宿主一致的权限过滤与输出契约试跑 `.bpx.js` 扩展：
 *   node plugins/tools/run-bpx.mjs <扩展文件路径> [选项]
 *
 * 常用选项:
 *   --target-app-code=686  指定模拟的宿主版本码
 *   --slot=<slot>           指定挂载槽（默认取首个脚本槽位）
 *   --mount=<id>            指定挂载 ID
 *   --context=<file.json>   从 JSON 文件加载自定义上下文
 *   --settings=<json|file>  覆盖扩展配置（JSON 字符串或文件路径）
 *   --event=<eventName>     试跑 handlers.onEvent 生命周期事件
 *   --allow-network         允许向 permissions.networkDomains 声明的域名发起真实 HTTPS 请求
 *   --json                  以 JSON 格式输出试跑结果
 */
import { currentBpxVersion, defaultHandlers, referenceAppVersionCode } from './bpx-capabilities.mjs'
import crypto from 'node:crypto'
import fs from 'node:fs'
import path from 'node:path'
import vm from 'node:vm'
import { fileURLToPath } from 'node:url'
import { validateBpxContent } from './validate-bpx.mjs'

function parseArgs(argv) {
  const flags = {}
  const positional = []
  for (const arg of argv) {
    if (!arg.startsWith('--')) {
      positional.push(arg)
      continue
    }
    const eq = arg.indexOf('=')
    if (eq === -1) flags[arg.slice(2)] = true
    else flags[arg.slice(2, eq)] = arg.slice(eq + 1)
  }
  return { flags, positional }
}

export function buildSampleContext(mount) {
  const slot = mount.slot
  if (slot === 'action.menu') {
    const target = mount.target?.trim() || 'video_detail'
    if (target === 'comment') {
      return {
        target,
        comment: {
          rpid: '245678901234567890',
          memberName: '热心课代表',
          content: '01:20 原理拆解 05:45 实战演示，讲得太清楚了！',
        },
      }
    }
    return {
      target,
      bvid: 'BV1xx411c7mD',
      aid: 170001,
      cid: 279786,
      title: 'BiliPai BPX v2 样例视频：QuickJS 沙盒与插件开发',
      ownerName: 'BiliPai 测试UP主',
      ownerMid: 233333,
      url: 'https://www.bilibili.com/video/BV1xx411c7mD',
      durationSec: 645,
      ...(target === 'video_detail'
        ? {
            desc: '00:00 开场简介\n01:20 架构拆解 https://github.com/jay3-yy/BiliPai\n05:45 论文参考 https://arxiv.org/abs/2401.00001\n关联视频 BV1GJ411x7h7',
          }
        : {}),
      ...(target === 'player_more' ? { positionMs: 80_000 } : {}),
    }
  }
  if (slot === 'home.lens') {
    return {
      candidates: [
        {
          bvid: 'BV1xx411c7mD',
          title: '【深度硬核】QuickJS 嵌入式引擎与移动沙盒实践',
          ownerName: '硬核架构师',
          durationSec: 1240,
          playCount: 18500,
          likeCount: 2600,
        },
        {
          bvid: 'BV1GJ411x7h7',
          title: '30秒看懂今天热点',
          ownerName: '速食剪辑号',
          durationSec: 32,
          playCount: 520000,
          likeCount: 4100,
        },
      ],
      consumedBvids: [],
    }
  }
  if (slot === 'comment.composer') {
    return {
      keyLabel: '时间轴排版',
      draft: '1:20 开头 3:05 反转 7:40 总结',
      selection: '',
      positionMs: 80_000,
      replyTo: '热心课代表',
      bvid: 'BV1xx411c7mD',
      title: 'BiliPai BPX v2 样例视频：QuickJS 沙盒与插件开发',
      ownerName: 'BiliPai 测试UP主',
    }
  }
  if (slot === 'channel.feed') {
    return { channelId: mount.id || 'main', page: 1, pageSize: 10 }
  }
  if (slot === 'search.source') {
    return { query: 'BiliPai', page: 1, pageSize: 10 }
  }
  if (slot === 'media.detail') {
    return { detailId: 'demo_series_1', itemTitle: '示例剧集', mediaKind: 'series', meta: {} }
  }
  if (slot === 'media.resolve') {
    return { mediaId: 'demo_ep_1', itemTitle: '第 1 话', mediaKind: 'vod', isLive: false, meta: {} }
  }
  if (slot === 'player.control') {
    return {
      event: 'player.position',
      bvid: 'BV1xx411c7mD',
      aid: 170001,
      cid: 279786,
      durationSec: 645,
      positionMs: 80_000,
      rate: 1.0,
      isPlaying: true,
    }
  }
  if (slot === 'community.craft') {
    return {
      bvid: 'BV1xx411c7mD',
      comments: [
        {
          rpid: 10001,
          memberName: '热心课代表',
          content: '省流指路\n00:30 介绍背景\n02:15 核心演示\n06:40 总结建议',
          likeCount: 428,
        },
        {
          rpid: 10002,
          memberName: '路人甲',
          content: '拉低中奖率，前排打卡',
          likeCount: 2,
        },
      ],
    }
  }
  return {
    bvid: 'BV1xx411c7mD',
    aid: 170001,
    cid: 279786,
    title: 'BiliPai BPX v2 样例视频：QuickJS 沙盒与插件开发',
    desc: '00:00 开场\n01:20 核心实现 https://github.com/jay3-yy/BiliPai\n05:45 总结',
    ownerName: 'BiliPai 测试UP主',
    ownerMid: 233333,
    url: 'https://www.bilibili.com/video/BV1xx411c7mD',
    durationSec: 645,
    subtitles: [
      { fromSec: 0, toSec: 12.5, content: '大家好，欢迎来到本期视频。' },
      { fromSec: 80, toSec: 95, content: '下面我们看插件沙盒的权限与隔离机制。' },
    ],
  }
}

export function filterContextByPermissions(input, permissions = {}) {
  const scopes = new Set(permissions.videoContext || [])
  const out = {}
  for (const [key, value] of Object.entries(input || {})) {
    if (
      key === 'target' || key === 'callback' || key === 'keyLabel' ||
      ['channelId', 'page', 'pageSize', 'cursor', 'filter', 'query', 'event', 'rate', 'isPlaying'].includes(key)
    ) out[key] = value
    else if (
      ['detailId', 'mediaId', 'episodeId', 'mediaKind', 'isLive', 'preferredQuality', 'meta', 'itemTitle'].includes(key) &&
      permissions.externalPlayback
    ) out[key] = value
    else if ((key === 'draft' || key === 'selection') && permissions.draftRead) out[key] = value
    else if (key === 'replyTo' && (permissions.draftRead || scopes.has('comments'))) out[key] = value
    else if ((key === 'comments' || key === 'comment') && scopes.has('comments')) out[key] = value
    else if (key === 'positionMs' && scopes.has('playbackPosition')) out[key] = value
    else if (key === 'subtitles' && scopes.has('subtitles')) out[key] = value
    else if (key === 'candidates' && scopes.has('candidates')) out[key] = value
    else if (key === 'consumedBvids' && scopes.has('historySummary')) out[key] = value
    else if (
      ['bvid', 'aid', 'cid', 'title', 'desc', 'durationSec', 'ownerMid', 'ownerName', 'url'].includes(key) &&
      scopes.has('metadata')
    ) {
      out[key] = value
    }
  }
  return out
}

function buildDefaultSettings(manifest, overrides = {}) {
  const out = {}
  for (const field of manifest.settings || []) {
    if (field.type === 'header' || field.type === 'divider') continue
    if (field.type === 'secret' || field.type === 'url') out[field.key] = ''
    else if (field.default !== undefined) out[field.key] = field.default
    else if (field.type === 'segment' || field.type === 'select') out[field.key] = field.options[0].value
    else if (field.type === 'switch') out[field.key] = false
    else if (field.type === 'stringList') out[field.key] = []
    else if (field.type === 'slider') out[field.key] = field.min ?? 0
    else out[field.key] = ''
  }
  return { ...out, ...overrides }
}

const ALLOWED_HTTP_METHODS = new Set(['GET', 'POST', 'PUT', 'PATCH', 'DELETE', 'HEAD'])

function extractValidatedPublicHttpsHost(rawUrl) {
  let parsed
  try {
    parsed = new URL(String(rawUrl).trim())
  } catch {
    throw new Error(`无效的 HTTPS 地址: ${rawUrl}`)
  }
  if (parsed.protocol !== 'https:') throw new Error('仅允许使用 HTTPS 协议的自定义端点')
  if (parsed.username || parsed.password) throw new Error('自定义端点不能包含账号凭据')
  const host = parsed.hostname.toLowerCase().replace(/\.+$/, '')
  const rawHost = host.replace(/^\[|\]$/g, '')
  if (
    !host ||
    host.length > 253 ||
    !/^[a-z0-9.-]+$/.test(host) ||
    !host.includes('.') ||
    /^[\d.]+$/.test(rawHost) ||
    rawHost.includes(':') ||
    /(^|\.)(localhost|local|internal|home\.arpa|lan)$/.test(host)
  ) {
    throw new Error(`自定义端点不允许指向本机、内网或 IP 地址: ${host}`)
  }
  return host
}

function isSettingFieldVisible(field, values) {
  const cond = field?.visibleWhen
  if (!cond) return true
  return String(values?.[cond.key] ?? '').trim().toLowerCase() === String(cond.equals ?? '').trim().toLowerCase()
}

function resolveEffectiveAllowedDomains(manifest, resolvedSettings) {
  const permissions = manifest.permissions || {}
  const domains = new Set((permissions.networkDomains || []).map(d => d.toLowerCase().replace(/\.+$/, '')))
  if (permissions.userDomains) {
    for (const field of manifest.settings || []) {
      if (field.type !== 'url' || !isSettingFieldVisible(field, resolvedSettings)) continue
      const raw = String(resolvedSettings?.[field.key] ?? '').trim()
      if (!raw) continue
      domains.add(extractValidatedPublicHttpsHost(raw))
    }
  }
  return domains
}

function validateUrlAgainstAllowlist(rawUrl, allowedDomains) {
  let parsed
  try {
    parsed = new URL(String(rawUrl))
  } catch {
    throw new Error(`无效 URL: ${rawUrl}`)
  }
  if (parsed.protocol !== 'https:') {
    throw new Error(`沙盒网络仅允许 HTTPS: ${rawUrl}`)
  }
  if (parsed.username || parsed.password) throw new Error('URL 不能带用户凭据')
  const host = parsed.hostname.toLowerCase().replace(/\.+$/, '')
  let matched = false
  for (const pattern of allowedDomains) {
    if (pattern.startsWith('*.')) {
      if (host.endsWith('.' + pattern.slice(2))) { matched = true; break }
    } else if (host === pattern) {
      matched = true; break
    }
  }
  if (!matched) {
    throw new Error(`域名 ${host} 未在 permissions.networkDomains 中声明`)
  }
  return parsed
}

function validatePublicMediaUrl(rawUrl) {
  let parsed
  try {
    parsed = new URL(String(rawUrl))
  } catch {
    throw new Error(`无效媒体流 URL: ${rawUrl}`)
  }
  if (parsed.protocol !== 'https:' && parsed.protocol !== 'http:') {
    throw new Error(`媒体流仅允许 HTTP/HTTPS: ${rawUrl}`)
  }
  if (parsed.username || parsed.password) throw new Error('媒体流 URL 不能带用户凭据')
  const host = parsed.hostname.toLowerCase().replace(/\.+$/, '')
  if (!host || host === 'localhost' || host === '0.0.0.0' || host === '::1' ||
      /(^|\.)(localhost|local|internal|home\.arpa|lan)$/.test(host) ||
      /^(127\.|10\.|192\.168\.|169\.254\.|172\.(1[6-9]|2\d|3[01])\.)/.test(host)) {
    throw new Error(`已拦截指向本机或内网的媒体流地址: ${host}`)
  }
  return parsed
}

function createLightweightHtmlDoc(html) {
  const src = String(html || '')
  const titleMatch = src.match(/<title[^>]*>([\s\S]*?)<\/title>/i)
  const stripTags = (s) => String(s || '').replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim()
  const parseAttrs = (raw) => {
    const attrs = {}
    const re = /([a-zA-Z0-9_:-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))/g
    let m
    while ((m = re.exec(raw))) attrs[m[1].toLowerCase()] = m[2] ?? m[3] ?? m[4] ?? ''
    return attrs
  }
  const selectIn = (fragment, selector, limit = 100) => {
    const simpleTag = String(selector || '').trim().match(/^([a-zA-Z0-9]+)(?:\.([a-zA-Z0-9_-]+))?$/)
    if (!simpleTag) return []
    const [, tag, cls] = simpleTag
    const re = new RegExp(`<${tag}\\b([^>]*)>([\\s\\S]*?)<\\/${tag}>`, 'gi')
    const results = []
    let m
    while ((m = re.exec(fragment)) && results.length < limit) {
      const attrs = parseAttrs(m[1])
      if (cls && !String(attrs.class || '').split(/\s+/).includes(cls)) continue
      const innerHtml = m[2]
      results.push({
        tagName: tag.toLowerCase(),
        text: stripTags(innerHtml),
        html: innerHtml,
        attrs,
        attr: (name) => (Object.prototype.hasOwnProperty.call(attrs, name) ? attrs[name] : null),
        select: (sel, lim) => selectIn(innerHtml, sel, lim),
        selectOne: (sel) => selectIn(innerHtml, sel, 1)[0] || null,
      })
    }
    return results
  }
  return {
    title: titleMatch ? stripTags(titleMatch[1]) : '',
    text: stripTags(src),
    select: (selector, limit) => selectIn(src, selector, limit),
    selectOne: (selector) => selectIn(src, selector, 1)[0] || null,
  }
}

function checkActionPermissions(action, permissions) {
  if (action?.copyText && !permissions.clipboardWrite) {
    throw new Error('返回了 copyText，但未声明 permissions.clipboardWrite = true')
  }
  if (action?.openUri) {
    if (!permissions.openExternalLink) {
      throw new Error('返回了 openUri，但未声明 permissions.openExternalLink = true')
    }
    const url = new URL(action.openUri)
    if (url.protocol !== 'https:') {
      throw new Error(`openUri 必须使用 HTTPS: ${action.openUri}`)
    }
  }
}

function validateSlotOutput(slot, output, permissions = {}, allowedDomainsOverride = null) {
  const effectiveDomains = allowedDomainsOverride ?? new Set((permissions.networkDomains || []).map(d => d.toLowerCase().replace(/\.+$/, '')))
  if (slot === 'detail.companion') {
    if (!output || !Array.isArray(output.blocks)) {
      throw new Error('detail.companion 必须返回 { blocks: BpxSheetBlock[] }')
    }
    for (const block of output.blocks) {
      for (const btn of block?.buttons || []) checkActionPermissions(btn, permissions)
      for (const card of block?.cards || []) {
        if (card?.imageUrl) validateUrlAgainstAllowlist(card.imageUrl, effectiveDomains)
        checkActionPermissions(card, permissions)
      }
      for (const item of block?.listItems || []) checkActionPermissions(item, permissions)
      if (block?.type === 'managedAi') {
        const task = String(block.managedAiTask || '').trim()
        if (task !== 'summarize_authorized_window') {
          throw new Error(`不支持的托管 AI 任务: ${task}`)
        }
        if (!Array.isArray(permissions.managedAi) || !permissions.managedAi.includes(task)) {
          throw new Error(`返回了托管 AI 块，但未声明 permissions.managedAi: ["${task}"]`)
        }
        const s = Number(block.windowStartSec)
        const e = Number(block.windowEndSec)
        if (!Number.isFinite(s) || !Number.isFinite(e) || s < 0 || e <= s || (e - s) > 3600) {
          throw new Error('托管 AI 摘要时间窗口无效（需满足 0 <= windowStartSec < windowEndSec 且跨度 <= 3600 秒）')
        }
      }
    }
    return
  }
  if (slot === 'action.menu') {
    if (!output || typeof output !== 'object') {
      throw new Error('action.menu 必须返回 BpxActionMenuResult 对象')
    }
    checkActionPermissions(output, permissions)
    if (output.sheet) validateSlotOutput('detail.companion', output.sheet, permissions, effectiveDomains)
    const hasEffect =
      Boolean(output.toast) ||
      Boolean(output.copyText) ||
      Boolean(output.openUri) ||
      Boolean(output.sheet?.blocks?.length)
    if (!hasEffect) {
      throw new Error('action.menu 未返回任何有效操作（toast / copyText / openUri / sheet）')
    }
    return
  }
  if (slot === 'home.lens') {
    if (!Array.isArray(output)) throw new Error('home.lens 必须返回 BpxLensScoreItem[] 数组')
    for (const item of output) {
      if (!item || typeof item.bvid !== 'string' || typeof item.score !== 'number') {
        throw new Error('home.lens 数组元素必须包含 { bvid: string, score: number }')
      }
    }
    return
  }
  if (slot === 'player.track') {
    if (!output || typeof output !== 'object') throw new Error('player.track 必须返回 BpxPlayerTrackResult 对象')
    for (const k of ['danmaku', 'markers', 'subtitles']) {
      if (output[k] !== undefined && !Array.isArray(output[k])) {
        throw new Error(`player.track.${k} 必须为数组`)
      }
    }
    return
  }
  if (slot === 'comment.composer') {
    if (!output || typeof output !== 'object') throw new Error('comment.composer 必须返回对象')
    const hasChoices = Array.isArray(output.choices) && output.choices.length > 0
    if (output.replaceText == null && output.insertText == null && !output.toast && !hasChoices) {
      throw new Error('comment.composer 未返回任何有效操作（replaceText / insertText / toast / choices）')
    }
    for (const choice of Array.isArray(output.choices) ? output.choices : []) {
      if (typeof choice?.label !== 'string' || !choice.label.trim()) throw new Error('候选结果缺少 label')
      if (choice.imageUrl) validateUrlAgainstAllowlist(choice.imageUrl, effectiveDomains)
    }
    if (output.choices !== undefined && !Array.isArray(output.choices)) {
      throw new Error('comment.composer.choices 必须为数组')
    }
    return
  }
  if (slot === 'channel.feed' || slot === 'search.source') {
    if (!output || !Array.isArray(output.items)) throw new Error(`${slot} 必须返回 { items: BpxFeedItem[] }`)
    for (const item of output.items) {
      if (!item || typeof item.title !== 'string' || !item.title.trim()) throw new Error('条目缺少 title')
      if (item.coverUrl) {
        if (permissions.externalPlayback) validatePublicMediaUrl(item.coverUrl)
        else validateUrlAgainstAllowlist(item.coverUrl, effectiveDomains)
      }
      if (item.openUri) checkActionPermissions({ openUri: item.openUri }, permissions)
      if (item.bvid && !/^BV[0-9A-Za-z]{10}$/.test(item.bvid)) throw new Error(`无效的视频 BV 号: ${item.bvid}`)
      if (item.playable || item.mediaId || item.detailId || (Array.isArray(item.streams) && item.streams.length > 0)) {
        if (!permissions.externalPlayback) throw new Error('返回外部媒体条目必须声明 permissions.externalPlayback = true')
      }
      for (const s of Array.isArray(item.streams) ? item.streams : []) {
        validatePublicMediaUrl(s.url)
        if (s.audioUrl) validatePublicMediaUrl(s.audioUrl)
      }
    }
    return
  }
  if (slot === 'media.detail') {
    if (!permissions.externalPlayback) throw new Error('media.detail 必须声明 permissions.externalPlayback = true')
    if (!output || typeof output.title !== 'string' || !output.title.trim()) throw new Error('media.detail 缺少 title')
    if (output.coverUrl) validatePublicMediaUrl(output.coverUrl)
    if (output.backdropUrl) validatePublicMediaUrl(output.backdropUrl)
    for (const g of Array.isArray(output.groups) ? output.groups : []) {
      for (const ep of Array.isArray(g?.episodes) ? g.episodes : []) {
        if (!ep || typeof ep.title !== 'string' || !ep.title.trim()) throw new Error('选集条目缺少 title')
        for (const s of Array.isArray(ep.streams) ? ep.streams : []) {
          validatePublicMediaUrl(s.url)
          if (s.audioUrl) validatePublicMediaUrl(s.audioUrl)
        }
      }
    }
    return
  }
  if (slot === 'media.resolve') {
    if (!permissions.externalPlayback) throw new Error('media.resolve 必须声明 permissions.externalPlayback = true')
    if (!output || !Array.isArray(output.streams) || output.streams.length === 0) {
      throw new Error('media.resolve 必须返回非空 streams 数组')
    }
    for (const s of output.streams) {
      validatePublicMediaUrl(s.url)
      if (s.audioUrl) validatePublicMediaUrl(s.audioUrl)
    }
    for (const sub of Array.isArray(output.subtitles) ? output.subtitles : []) {
      if (sub?.url) validatePublicMediaUrl(sub.url)
    }
    return
  }
  if (slot === 'player.control') {
    if (!output || typeof output !== 'object') throw new Error('player.control 必须返回对象')
    const action = output.action || 'none'
    if (!['none', 'seek', 'setRate', 'pause', 'toast'].includes(action)) {
      throw new Error(`不支持的播放器控制动作: ${action}`)
    }
    if (['seek', 'setRate', 'pause'].includes(action) && !permissions.playerControl) {
      throw new Error('返回了受控操作，但未声明 permissions.playerControl = true')
    }
    return
  }
  if (slot === 'community.craft') {
    if (!output || typeof output !== 'object') throw new Error('community.craft 必须返回 BpxCommentCraftResult 对象')
    if (output.foldRpids !== undefined && !Array.isArray(output.foldRpids)) {
      throw new Error('community.craft.foldRpids 必须为数组')
    }
  }
}

export async function runBpxSource(
  source,
  { slot = null, mountId = null, context = null, settings = {}, eventName = null, allowNetwork = false, targetAppVersionCode = referenceAppVersionCode, timeoutMs = 8000 } = {}
) {
  const staticCheck = validateBpxContent(source, "<stdin>", targetAppVersionCode)
  if (!staticCheck.ok) {
    return { ok: false, stage: 'validate', issues: staticCheck.issues }
  }
  const manifest = staticCheck.manifest
  if (eventName && !manifest.permissions?.events?.includes(eventName)) throw new Error('未订阅事件 ' + eventName)
  if (staticCheck.format === 'json') {
    return {
      ok: true,
      stage: 'declarative',
      manifest,
      note: '声明式 .bpx.json 无需 JS 运行时，静态契约已通过',
    }
  }

  const scriptMounts = (manifest.mounts || []).filter((m) => m.slot !== 'feed.pipe' && m.slot !== 'theme.skin')
  const mount =
    scriptMounts.find((m) => (!slot || m.slot === slot) && (!mountId || (m.id || 'main') === mountId)) || null
  if (!eventName && !mount) {
    throw new Error(`找不到匹配的脚本挂载位 (slot=${slot || 'any'}, mount=${mountId || 'any'})`)
  }

  const permissions = manifest.permissions || {}
  const resolvedSettings = buildDefaultSettings(manifest, settings)
  const allowedDomains = (eventName || mount?.slot === 'player.control')
    ? new Set()
    : resolveEffectiveAllowedDomains(manifest, resolvedSettings)
  const storageMap = new Map()
  const logs = []
  const emitted = []

  async function performHttpRequest(url, init = {}) {
    validateUrlAgainstAllowlist(url, allowedDomains)
    const method = String(init.method || 'GET').trim().toUpperCase() || 'GET'
    if (!ALLOWED_HTTP_METHODS.has(method)) {
      throw new Error(`不支持的 HTTP 方法: ${method}（仅支持 GET / POST / PUT / PATCH / DELETE / HEAD）`)
    }
    if (!allowNetwork) {
      throw new Error(`离线试跑模式已拦截网络请求 ${url}（如需真实联网请加 --allow-network）`)
    }
    const headers = init.headers || {}
    const hasBody = method === 'POST' || method === 'PUT' || method === 'PATCH' || (method === 'DELETE' && init.body != null && init.body !== '')
    const resp = await fetch(url, {
      redirect: 'error',
      method,
      headers,
      body: hasBody ? String(init.body ?? '') : undefined,
    })
    const body = method === 'HEAD' ? '' : await resp.text()
    const outHeaders = {}
    resp.headers.forEach((v, k) => { outHeaders[k] = v })
    return { status: resp.status, ok: resp.ok, body, headers: outHeaders }
  }

  const bridge = Object.freeze({
    bpxVersion: currentBpxVersion,
    appVersionCode: targetAppVersionCode,
    http: Object.freeze({
      get: (url, headers = {}) => performHttpRequest(url, { method: 'GET', headers }),
      post: (url, body = '', headers = {}) => performHttpRequest(url, { method: 'POST', body, headers }),
      request: (url, init = {}) => performHttpRequest(url, init),
      async streamSse(url, init = {}, onEvent) {
        validateUrlAgainstAllowlist(url, allowedDomains)
        if (!allowNetwork) {
          throw new Error(`离线试跑模式已拦截 SSE 请求 ${url}（如需真实联网请加 --allow-network）`)
        }
        const resp = await fetch(url, { redirect: 'error',
          method: init.method || 'POST',
          headers: init.headers || {},
          body: init.method === 'GET' ? undefined : String(init.body ?? ''),
        })
        if (!resp.ok) throw new Error(`HTTP ${resp.status}`)
        const text = await resp.text()
        for (const line of text.split(/\r?\n/)) {
          if (line.startsWith('data:')) {
            const data = line.slice(5).trim()
            if (data && typeof onEvent === 'function') onEvent({ data })
          }
        }
      },
    }),
    html: Object.freeze({
      parse: (html) => createLightweightHtmlDoc(html),
    }),
    crypto: Object.freeze({
      md5: (s) => crypto.createHash('md5').update(String(s ?? ''), 'utf8').digest('hex'),
      sha256: (s) => crypto.createHash('sha256').update(String(s ?? ''), 'utf8').digest('hex'),
      hmacSha256: (k, m) => crypto.createHmac('sha256', String(k ?? '')).update(String(m ?? ''), 'utf8').digest('hex'),
      base64Encode: (s) => Buffer.from(String(s ?? ''), 'utf8').toString('base64'),
      base64Decode: (s) => Buffer.from(String(s ?? ''), 'base64').toString('utf8'),
    }),
    storage: Object.freeze({
      async get(key) {
        if (!permissions.storage) throw new Error('拦截未授权存储访问：请在 permissions.storage 中声明 true')
        return storageMap.has(String(key)) ? storageMap.get(String(key)) : null
      },
      async set(key, value) {
        if (!permissions.storage) throw new Error('拦截未授权存储访问：请在 permissions.storage 中声明 true')
        const val = String(value ?? '')
        if (Buffer.byteLength(val, 'utf8') > 64 * 1024) throw new Error('单条存储值超过 64 KiB 限制')
        if (!storageMap.has(String(key)) && storageMap.size >= 128) throw new Error('扩展存储键数量超过上限（128）')
        storageMap.set(String(key), val)
      },
      async remove(key) {
        if (!permissions.storage) throw new Error('拦截未授权存储访问：请在 permissions.storage 中声明 true')
        storageMap.delete(String(key))
      },
      async clear() {
        if (!permissions.storage) throw new Error('拦截未授权存储访问：请在 permissions.storage 中声明 true')
        storageMap.clear()
      },
    }),
    log(levelOrMsg, maybeMsg) {
      if (maybeMsg === undefined) logs.push({ level: 'INFO', message: String(levelOrMsg ?? '') })
      else logs.push({ level: String(levelOrMsg || 'INFO').toUpperCase(), message: String(maybeMsg ?? '') })
    },
  })

  const sandboxConsole = {
    debug: (...a) => logs.push({ level: 'DEBUG', message: a.map(String).join(' ') }),
    log: (...a) => logs.push({ level: 'INFO', message: a.map(String).join(' ') }),
    info: (...a) => logs.push({ level: 'INFO', message: a.map(String).join(' ') }),
    warn: (...a) => logs.push({ level: 'WARN', message: a.map(String).join(' ') }),
    error: (...a) => logs.push({ level: 'ERROR', message: a.map(String).join(' ') }),
  }

  const sandbox = {
    BiliPai: bridge,
    console: sandboxConsole,
    BPX: undefined,
  }
  sandbox.globalThis = sandbox

  const startedAt = Date.now()
  vm.runInNewContext(source, sandbox, { timeout: timeoutMs })
  const pkg = sandbox.BPX
  if (!pkg || !pkg.handlers) {
    throw new Error('脚本未正确挂载 globalThis.BPX.handlers')
  }

  if (eventName) {
    const fn = pkg.handlers.onEvent
    if (typeof fn !== 'function') throw new Error('未定义 handlers.onEvent')
    const out = await fn({ type: eventName, sequence: 1, version: manifest.version })
    return {
      ok: true,
      stage: 'event',
      id: manifest.id,
      event: eventName,
      durationMs: Date.now() - startedAt,
      output: out ?? {},
      logs,
    }
  }

  const key = mount.slot === 'comment.composer'
    ? manifest.composer.tabs.flatMap(tab => tab.keys ?? []).find(k =>
      k.action === 'script' && (!context?.keyLabel || k.label === context.keyLabel))
    : undefined
  if (mount.slot === 'comment.composer' && !key) throw new Error('没有匹配的 script 按键，请检查 keyLabel')
  const entryName = key?.entry?.trim() ?? (mount.entry?.trim() || defaultHandlers[mount.slot])
  const fn = pkg.handlers[entryName]
  if (typeof fn !== 'function') {
    throw new Error(`未找到插槽处理函数: handlers.${entryName}`)
  }

  const rawCtx = context ?? buildSampleContext(mount)
  if (mount.slot === 'action.menu' && rawCtx.target !== undefined && rawCtx.target !== (mount.target?.trim() || 'video_detail')) {
    throw new Error('动作位置与授权不一致')
  }
  const filteredCtx = filterContextByPermissions(rawCtx, permissions)
  if (key) filteredCtx.keyLabel = key.label
  if (mount.slot === 'action.menu') filteredCtx.target = mount.target?.trim() || 'video_detail'
  const emit = (partialDoc) => {
    if (mount.slot === 'detail.companion') {
      validateSlotOutput('detail.companion', partialDoc, permissions, allowedDomains)
    }
    emitted.push(partialDoc)
  }

  const output = await fn(filteredCtx, resolvedSettings, emit)
  validateSlotOutput(mount.slot, output, permissions, allowedDomains)

  return {
    ok: true,
    stage: 'runtime',
    id: manifest.id,
    slot: mount.slot,
    mountId: mount.id || 'main',
    entry: entryName,
    durationMs: Date.now() - startedAt,
    emittedCount: emitted.length,
    logs,
    output,
  }
}

const isMain = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)

if (isMain) {
  const { flags, positional } = parseArgs(process.argv.slice(2))
  const filePath = positional[0]
  if (!filePath) {
    console.error('用法: node plugins/tools/run-bpx.mjs <扩展文件路径> [--slot=...] [--mount=...] [--context=file.json] [--settings=json] [--event=enabled] [--allow-network] [--json]')
    process.exit(2)
  }
  const resolved = path.resolve(filePath)
  const source = fs.readFileSync(resolved, 'utf8')
  let context = null
  if (flags.context) {
    context = JSON.parse(fs.readFileSync(path.resolve(flags.context), 'utf8'))
  }
  let settings = {}
  if (flags.settings) {
    const raw = String(flags.settings)
    settings = fs.existsSync(raw) ? JSON.parse(fs.readFileSync(raw, 'utf8')) : JSON.parse(raw)
  }

  try {
    const result = await runBpxSource(source, {
      targetAppVersionCode: flags['target-app-code'] === undefined ? referenceAppVersionCode : Number(flags['target-app-code']),
      slot: flags.slot || null,
      mountId: flags.mount || null,
      context,
      settings,
      eventName: flags.event || null,
      allowNetwork: Boolean(flags['allow-network']),
    })
    if (flags.json) {
      console.log(JSON.stringify(result, null, 2))
      if (!result.ok) process.exitCode = 1
    } else if (!result.ok) {
      console.error('❌ 静态体检未通过:')
      for (const issue of result.issues || []) {
        console.error(`  - [${issue.code}] ${issue.message}${issue.hint ? ` -> ${issue.hint}` : ''}`)
      }
      process.exit(1)
    } else if (result.stage === 'declarative') {
      console.log(`✅ ${result.manifest.id}@${result.manifest.version}: ${result.note}`)
    } else {
      console.log(`✅ 试跑通过: ${result.id} · ${result.slot || result.event} (${result.durationMs}ms)`)
      if (result.logs?.length) {
        console.log('--- 日志 ---')
        for (const l of result.logs) console.log(`[${l.level}] ${l.message}`)
      }
      console.log('--- 输出 ---')
      console.log(JSON.stringify(result.output, null, 2))
    }
    process.exit(result.ok ? 0 : 1)
  } catch (err) {
    if (flags.json) {
      console.log(JSON.stringify({ ok: false, stage: 'runtime', error: err?.message || String(err) }, null, 2))
    } else {
      console.error(`❌ 试跑失败: ${err?.message || err}`)
    }
    process.exit(1)
  }
}
