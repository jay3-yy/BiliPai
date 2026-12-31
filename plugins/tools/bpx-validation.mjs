// Shared by the web playground, CLI, registry builder and offline runner. No Node imports.
import { actionTargets, currentBpxVersion, declarativeSlots, eventNames, isVersionCode,
  managedAiTasks, referenceAppVersionCode, requiredAppVersionCode, slots, videoScopes } from './bpx-capabilities.mjs'

const ALLOWED_SLOTS = new Set(slots)
const ALLOWED_SETTING_TYPES = new Set([
  'header',
  'divider',
  'switch',
  'segment',
  'select',
  'slider',
  'text',
  'secret',
  'url',
  'stringList'
])

const ID_REGEX = /^[a-z0-9]+(\.[a-z0-9_]+){1,4}$/
const SEMVER_REGEX = /^\d+\.\d+\.\d+(?:-[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?(?:\+[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?$/

const FORBIDDEN_GLOBALS = [
  { pattern: /\b(?:WebSocket|BiliPai\.ws)\b/, name: 'WebSocket', hint: '当前仅支持 HTTP 与 SSE' },
  { pattern: /\bfetch\s*\(/, name: 'fetch()', hint: '请改用 BiliPai.http.get / post / streamSse' },
  { pattern: /\bXMLHttpRequest\b/, name: 'XMLHttpRequest', hint: '请改用 BiliPai.http.*' },
  { pattern: /\blocalStorage\b/, name: 'localStorage', hint: '请改用 await BiliPai.storage.get / set' },
  { pattern: /\bdocument\./, name: 'document.*', hint: '请改用 BiliPai.html.parse(html)' },
  { pattern: /\bwindow\./, name: 'window.*', hint: 'QuickJS 沙盒无 window，请使用 globalThis.BPX' },
  { pattern: /\beval\b/, name: 'eval()', hint: '沙盒严禁动态执行不可信字符串' },
  { pattern: /\b_0x[0-9a-fA-F]{3,}\b/, name: '混淆标识符 (_0x...)', hint: '官方精选源严禁提交混淆压缩代码' }
]

const feedFields = new Set(['title', 'duration', 'durationSec', 'bvid', 'tid', 'tname', 'zoneName',
  'owner.mid', 'owner.name', 'stat.view', 'stat.like', 'stat.reply', 'stat.danmaku', 'stat.coin', 'stat.favorite'])
const feedOperators = new Set(['eq', 'ne', 'lt', 'le', 'gt', 'ge', 'contains', 'startsWith', 'endsWith', 'regex', 'in'])

function validCondition(condition, depth = 0) {
  if (!condition || depth > 16) return false
  for (const op of ['and', 'or']) {
    if (condition[op] !== undefined) return Array.isArray(condition[op]) &&
      condition[op].every(child => validCondition(child, depth + 1))
  }
  if (condition.op === 'regex' && String(condition.value).length > 512) return false
  return feedFields.has(condition.field) && feedOperators.has(condition.op) &&
    (condition.op === 'in' ? Array.isArray(condition.value) : ['number', 'string'].includes(typeof condition.value))
}

function stripCommentsAndStrings(source) {
  let out = ''
  let i = 0
  const n = source.length
  while (i < n) {
    const ch = source[i]
    const next = source[i + 1]
    if (ch === '/' && next === '/') {
      i += 2
      while (i < n && source[i] !== '\n') i++
      out += '\n'
    } else if (ch === '/' && next === '*') {
      i += 2
      while (i + 1 < n && !(source[i] === '*' && source[i + 1] === '/')) {
        if (source[i] === '\n') out += '\n'
        i++
      }
      i += 2
      out += ' '
    } else if (ch === '"' || ch === "'" || ch === '`') {
      const quote = ch
      i++
      while (i < n) {
        if (source[i] === '\\') {
          i += 2
          continue
        }
        if (source[i] === quote) {
          i++
          break
        }
        if (source[i] === '\n') out += '\n'
        i++
      }
      out += ' '
    } else {
      out += ch
      i++
    }
  }
  return out
}

function extractBalancedBlock(source, startIdx) {
  let depth = 0
  let inStr = null
  let escaped = false
  for (let i = startIdx; i < source.length; i++) {
    const ch = source[i]
    if (escaped) {
      escaped = false
      continue
    }
    if (ch === '\\') {
      escaped = true
      continue
    }
    if (inStr) {
      if (ch === inStr) inStr = null
      continue
    }
    if (ch === '"' || ch === "'" || ch === '`') {
      inStr = ch
      continue
    }
    if (ch === '{') depth++
    else if (ch === '}') {
      depth--
      if (depth === 0) return source.slice(startIdx, i + 1)
    }
  }
  return null
}

function jsObjectLiteralToJson(rawObj) {
  let out = ''
  let i = 0
  const n = rawObj.length
  while (i < n) {
    const ch = rawObj[i]
    const next = rawObj[i + 1]
    if (ch === '/' && next === '/') {
      while (i < n && rawObj[i] !== '\n') i++
      continue
    }
    if (ch === '/' && next === '*') {
      i += 2
      while (i < n && !(rawObj[i] === '*' && rawObj[i + 1] === '/')) i++
      i += 2
      continue
    }
    if (ch === '"' || ch === "'") {
      const quote = ch
      out += '"'
      i++
      while (i < n && rawObj[i] !== quote) {
        if (rawObj[i] === '\\') {
          const esc = rawObj[i + 1]
          out += esc === "'" ? "'" : '\\' + (esc ?? '')
          i += 2
          continue
        }
        out += rawObj[i] === '"' ? '\\"' : rawObj[i]
        i++
      }
      out += '"'
      i++
      continue
    }
    if (ch === ',') {
      let j = i + 1
      while (j < n && /\s/.test(rawObj[j])) j++
      if (rawObj[j] === '}' || rawObj[j] === ']') {
        i++
        continue
      }
      out += ','
      i++
      continue
    }
    if (/[A-Za-z_$]/.test(ch)) {
      let j = i + 1
      while (j < n && /[A-Za-z0-9_$]/.test(rawObj[j])) j++
      const ident = rawObj.slice(i, j)
      let k = j
      while (k < n && /\s/.test(rawObj[k])) k++
      if (rawObj[k] === ':') {
        out += `"${ident}":`
        i = k + 1
        continue
      }
      out += ident
      i = j
      continue
    }
    out += ch
    i++
  }
  return out
}

function parseManifestFromJsSource(source) {
  const match =
    /manifest\s*:\s*\{/.exec(source) || /export\s+const\s+manifest\s*=\s*\{/.exec(source)
  if (!match) {
    return { manifest: null, error: '未找到 globalThis.BPX = { manifest: { ... } } 声明' }
  }
  const braceStart = source.indexOf('{', match.index)
  const rawObj = extractBalancedBlock(source, braceStart)
  if (!rawObj) return { manifest: null, error: 'manifest 对象花括号未闭合' }

  try {
    return { manifest: JSON.parse(jsObjectLiteralToJson(rawObj)) }
  } catch (e) {
    return { manifest: null, error: `manifest 需为纯静态字面量对象（${e.message}）` }
  }
}

export function inspectBpxSource(rawSource, fileLabel = '<stdin>', targetAppVersionCode) {
  const rawBytes = new TextEncoder().encode(rawSource.trim()).length
  const report = inspect(rawSource, fileLabel, rawBytes)
  if (!report.ok) return { ...report, rawBytes }
  const minAppVersionCode = requiredAppVersionCode(report.manifest)
  if (targetAppVersionCode === undefined && minAppVersionCode > referenceAppVersionCode) {
    report.issues.push({ severity: 'warning', code: 'FUTURE_APP_VERSION',
      message: '此扩展要求的版本码高于当前参考版本 ' + referenceAppVersionCode,
      hint: '核对 minAppVersionCode，或指定 --target-app-code 测试目标版本' })
  }
  if (targetAppVersionCode !== undefined && (!isVersionCode(targetAppVersionCode) || targetAppVersionCode < minAppVersionCode)) {
    report.issues.push({ severity: 'error', code: 'APP_VERSION', message: '需要 BiliPai 版本码 ≥ ' + minAppVersionCode, hint: '检查目标应用版本码或更新应用' })
    report.ok = false
  }
  return { ...report, rawBytes, minAppVersionCode }
}

function inspect(rawSource, fileLabel, rawBytes) {
  const trimmed = rawSource.trim()
  const issues = []
  const isJson = trimmed.startsWith('{')
  const format = isJson ? 'json' : 'js'
  let manifest = null

  if (!trimmed) {
    issues.push({ severity: 'error', code: 'EMPTY_SOURCE', message: '文件内容为空', hint: '请提供有效 .bpx 源码' })
    return { file: fileLabel, ok: false, format, manifest, issues }
  }

  if (isJson) {
    try {
      manifest = JSON.parse(trimmed)
    } catch (e) {
      issues.push({ severity: 'error', code: 'INVALID_JSON', message: `JSON 解析失败: ${e.message}`, hint: '请检查 JSON 语法与转义字符' })
      return { file: fileLabel, ok: false, format, manifest: null, issues }
    }
  } else {
    const codeWithoutLiterals = stripCommentsAndStrings(trimmed)
    for (const r of FORBIDDEN_GLOBALS) {
      if (r.pattern.test(codeWithoutLiterals)) {
        issues.push({ severity: 'error', code: 'FORBIDDEN_GLOBAL', message: `命中禁用接口或混淆特征: ${r.name}`, hint: r.hint })
      }
    }
    const longestLine = trimmed.split('\n').reduce((m, l) => Math.max(m, l.length), 0)
    if (longestLine > 450) {
      issues.push({ severity: 'error', code: 'MINIFIED_CODE', message: `单行达 ${longestLine} 字符，疑似压缩混淆`, hint: '请保持明文可读格式' })
    }
    const parsed = parseManifestFromJsSource(trimmed)
    if (!parsed.manifest) {
      issues.push({ severity: 'error', code: 'MANIFEST_PARSE_ERROR', message: parsed.error, hint: '请检查 globalThis.BPX.manifest 结构' })
      return { file: fileLabel, ok: false, format, manifest: null, issues }
    }
    manifest = parsed.manifest
  }

  const error = (code, message, hint) => issues.push({ severity: 'error', code, message, hint })
  const warn = (code, message, hint) => issues.push({ severity: 'warning', code, message, hint })
  // Match the Kotlin defaults for old local packages without changing the signed bytes.
  if (manifest.bpxVersion === undefined) {
    manifest.bpxVersion = 2
    warn('IMPLICIT_BPX_VERSION', '未声明协议版本，按 BPX v2 解析', '显式填写 bpxVersion')
  }
  if (manifest.version === undefined) {
    manifest.version = '1.0.0'
    warn('IMPLICIT_VERSION', '未声明扩展版本，按 1.0.0 解析', '发布前填写 version')
  }
  if (manifest.bpxVersion === 1) {
    warn('DEPRECATED_BPX_VERSION', 'BPX v1 仍可运行，已进入兼容维护期', '新扩展使用 bpxVersion: 2，迁移后复测权限与返回值')
  } else if (manifest.bpxVersion !== currentBpxVersion) {
    error('BPX_VERSION', '仅支持 BPX v1 和 v2', '检查协议版本或升级工具')
  }
  if (manifest.minAppVersionCode !== undefined && !isVersionCode(manifest.minAppVersionCode)) {
    error('INVALID_MIN_APP_VERSION', 'minAppVersionCode 必须是正整数，最大 2147483647')
  }
  const permissions = manifest.permissions ?? {}
  if (permissions === null || typeof permissions !== 'object' || Array.isArray(permissions) ||
      ['storage', 'clipboardWrite', 'openExternalLink', 'draftRead', 'externalPlayback', 'playerControl', 'userDomains'].some(k =>
        permissions[k] !== undefined && typeof permissions[k] !== 'boolean')) {
    error('INVALID_PERMISSIONS', 'permissions 必须为对象，开关值必须为布尔值')
  }
  if (permissions.userDomains) {
    if (format !== 'js' || manifest.bpxVersion !== 2) {
      error('BPX_V2_REQUIRED', 'permissions.userDomains 仅支持 BPX v2 脚本扩展')
    }
    if (!Array.isArray(manifest.settings) || !manifest.settings.some(s => s?.type === 'url')) {
      error('MISSING_URL_SETTING', '声明 permissions.userDomains 时至少需要一个 type 为 "url" 的设置项', '在 manifest.settings 中添加 type: "url" 的端点输入框')
    }
  }
  const managedAi = permissions.managedAi === undefined ? [] : permissions.managedAi
  if (!Array.isArray(managedAi) || (managedAi.length && (format !== 'js' || manifest.bpxVersion !== 2 ||
      new Set(managedAi).size !== managedAi.length || managedAi.some(t => !managedAiTasks.includes(t))))) {
    error('INVALID_MANAGED_AI', 'permissions.managedAi 仅支持 BPX v2 脚本且不能重复', managedAiTasks.join(', '))
  } else if (managedAi.length && Array.isArray(permissions.videoContext) && permissions.videoContext.includes('subtitles') &&
      Array.isArray(permissions.networkDomains) && permissions.networkDomains.length > 0) {
    warn('MANAGED_AI_DUAL_FLOW', '同时声明托管 AI、字幕读取与外部联网，宿主将在安装与执行时提示双通道风险')
  }
  if (permissions.externalPlayback && (format !== 'js' || manifest.bpxVersion !== 2)) {
    error('BPX_V2_REQUIRED', 'permissions.externalPlayback 仅支持 BPX v2 脚本扩展')
  }
  if (permissions.videoContext !== undefined && (!Array.isArray(permissions.videoContext) ||
      permissions.videoContext.some(k => !videoScopes.includes(k)))) {
    error('INVALID_CONTEXT', 'videoContext 必须是已支持的权限数组', videoScopes.join(', '))
  }
  if (manifest.settings !== undefined && !Array.isArray(manifest.settings)) error('INVALID_SETTINGS', 'settings 必须是数组')
  if (typeof manifest.id !== 'string' || !ID_REGEX.test(manifest.id) || manifest.id.length > 64) {
    issues.push({ severity: 'error', code: 'INVALID_ID', message: `id "${manifest.id ?? ''}" 格式无效`, hint: '使用小写反向域名如 community.author.ext_name' })
  }
  if (typeof manifest.name !== 'string' || !manifest.name.trim()) {
    issues.push({ severity: 'error', code: 'MISSING_NAME', message: '缺少 name', hint: '补充扩展显示名称' })
  }
  if (typeof manifest.version !== 'string' || !SEMVER_REGEX.test(manifest.version)) {
    issues.push({ severity: 'error', code: 'INVALID_SEMVER', message: `version "${manifest.version ?? ''}" 非标准 SemVer`, hint: '改为 1.0.0 形式' })
  }
  if (!manifest.author || typeof manifest.author.name !== 'string' || !manifest.author.name.trim()) {
    issues.push({ severity: 'error', code: 'MISSING_AUTHOR', message: '缺少 author.name', hint: '填写创作者署名信息' })
  }
  if (!Array.isArray(manifest.mounts) || manifest.mounts.length === 0) {
    issues.push({ severity: 'error', code: 'EMPTY_MOUNTS', message: 'mounts 不能为空', hint: '至少声明 1 个标准插槽' })
  } else {
    const ids = new Set()
    for (const m of manifest.mounts) {
      if (!m || typeof m.slot !== 'string' ||
          (m.id !== undefined && typeof m.id !== 'string') || (m.title !== undefined && typeof m.title !== 'string') ||
          (m.target != null && typeof m.target !== 'string') || (m.mode != null && typeof m.mode !== 'string') ||
          (m.priority !== undefined && (!Number.isInteger(m.priority) || m.priority < -2147483648 || m.priority > 2147483647))) {
        error('INVALID_MOUNT', '挂载项需要字符串 slot，id 和 title 为字符串，priority 为整数')
        continue
      }
      const key = JSON.stringify([m?.slot, m?.id ?? 'main'])
      if (ids.has(key)) issues.push({ severity: 'error', code: 'DUPLICATE_MOUNT', message: '同一插槽内的挂载 ID 必须唯一' })
      ids.add(key)
      if (format === 'json' && !declarativeSlots.includes(m?.slot)) {
        issues.push({ severity: 'error', code: 'SCRIPT_REQUIRED', message: '此插槽需要脚本处理函数' })
      }
      if (['channel.feed', 'search.source', 'media.detail', 'media.resolve', 'player.control'].includes(m?.slot) && (format !== 'js' || manifest.bpxVersion !== 2)) {
        issues.push({ severity: 'error', code: 'BPX_V2_REQUIRED', message: `${m.slot} 仅支持 BPX v2 脚本扩展` })
      }
      if (['media.detail', 'media.resolve'].includes(m?.slot) && !permissions.externalPlayback) {
        error('MISSING_EXTERNAL_PLAYBACK', `声明 ${m.slot} 插槽必须同时启用 permissions.externalPlayback: true`)
      }
      if (m?.slot === 'action.menu') {
        const target = m.target == null || /^\s*$/.test(m.target) ? 'video_detail' : m.target
        if (!actionTargets.includes(target) || (manifest.bpxVersion !== 2 && target !== 'video_detail')) {
          issues.push({ severity: 'error', code: 'INVALID_ACTION_TARGET', message: '未知的动作位置或版本不支持', hint: actionTargets.join(', ') })
        }
      }
      if (!ALLOWED_SLOTS.has(m?.slot)) {
        issues.push({ severity: 'error', code: 'UNKNOWN_SLOT', message: `未知插槽 "${m?.slot}"`, hint: `允许值: ${Array.from(ALLOWED_SLOTS).join(', ')}` })
      }
      if (m?.entry != null && (typeof m.entry !== 'string' || m.entry.length > 128)) {
        error('INVALID_ENTRY', 'entry 应为不超过 128 字符的函数名')
      }
      if (m?.slot === 'home.lens' && m.mode != null && m.mode !== 'rerank') error('UNSUPPORTED_MODE', 'home.lens 仅支持候选重排')
      if (m?.slot === 'feed.pipe') {
        if (manifest.rules === undefined || (Array.isArray(manifest.rules) && !manifest.rules.length)) {
          warn('EMPTY_RULES', '未声明 rules，信息流不会发生变化')
        } else if (!Array.isArray(manifest.rules) || manifest.rules.length > 256 || manifest.rules.some(rule =>
          (rule?.action === 'rewriteTitle' && (typeof rule.pattern !== 'string' || !rule.pattern.trim())) ||
          (rule?.action === 'badge' && (typeof rule.text !== 'string' || !rule.text.trim())) ||
          rule?.pattern?.length > 512 || !['hide', 'fold', 'badge', 'rewriteTitle'].includes(rule?.action) || !validCondition(rule.condition ?? rule))) {
          error('INVALID_RULES', '请检查 rules 的条件和动作，支持 hide、fold、badge、rewriteTitle')
        }
      }
      if (m?.slot === 'theme.skin') {
        if (!manifest.skin || typeof manifest.skin !== 'object' || Array.isArray(manifest.skin)) error('MISSING_SKIN', 'theme.skin 需要声明 skin')
        if (manifest.skin?.surfaces !== undefined && (!Array.isArray(manifest.skin.surfaces) ||
            manifest.skin.surfaces.some(v => typeof v !== 'string'))) error('INVALID_SURFACES', 'skin.surfaces 必须是字符串数组')
        if (Array.isArray(manifest.skin?.surfaces) && manifest.skin.surfaces.includes('PLAYER_CHROME')) warn('DEPRECATED_SURFACE', 'PLAYER_CHROME 将按 PLAYER_PROGRESS 处理', '使用 PLAYER_PROGRESS')
        if (typeof manifest.licenseNote !== 'string' || manifest.licenseNote.trim().length < 4) {
          issues.push({ severity: 'error', code: 'SKIN_LICENSE_REQUIRED', message: '主题装扮缺少 licenseNote 授权说明', hint: '补充原创或可再分发授权声明' })
        }
        const op = manifest.skin?.tokens?.liquidGlass?.tintOpacity
        if (op != null && (typeof op !== 'number' || op < 0.08 || op > 0.45)) {
          issues.push({ severity: 'error', code: 'GLASS_OPACITY_RANGE', message: `liquidGlass.tintOpacity (${op}) 超出 0.08..0.45`, hint: '调整至光学安全区间' })
        }
      }
    }
  }

  const events = permissions.events === undefined ? [] : permissions.events
  if (!Array.isArray(events) || (events.length && (format !== 'js' || manifest.bpxVersion !== 2 ||
      new Set(events).size !== events.length || events.some(event => !eventNames.includes(event))))) {
    issues.push({ severity: 'error', code: 'INVALID_EVENTS', message: '事件名重复或不支持', hint: eventNames.join(', ') })
  }
  const domains = permissions.networkDomains === undefined ? [] : permissions.networkDomains
  const declaredDomains = new Set()
  const disallowedWildcardBases = new Set([
    'com.cn', 'net.cn', 'org.cn', 'gov.cn', 'edu.cn', 'ac.cn',
    'co.uk', 'org.uk', 'co.jp', 'ne.jp', 'or.jp', 'com.hk',
    'com.tw', 'com.au', 'co.kr', 'com.sg', 'com.br',
  ])
  const isValidDomainPattern = (raw) => {
    const pattern = typeof raw === 'string' ? raw.toLowerCase().trim().replace(/\.+$/, '') : ''
    if (!pattern || pattern.length > 253) return false
    const isWildcard = pattern.startsWith('*.')
    const hostPart = isWildcard ? pattern.slice(2) : pattern
    if (!hostPart || hostPart.includes('*') || !/^[a-z0-9.-]+$/.test(hostPart)) return false
    if (hostPart.startsWith('.') || hostPart.endsWith('.') || hostPart.includes('..')) return false
    if (/^[\d.]+$/.test(hostPart)) return false
    if (/(^|\.)(localhost|local|internal|home\.arpa|lan)$/.test(hostPart)) return false
    const labels = hostPart.split('.')
    if (labels.length < 2 || labels.some(l => !l || l.startsWith('-') || l.endsWith('-'))) return false
    if (isWildcard && labels.length === 2 && disallowedWildcardBases.has(hostPart)) return false
    return true
  }
  const matchesDeclaredDomain = (host) => {
    for (const pattern of declaredDomains) {
      if (pattern.startsWith('*.')) {
        if (host.endsWith('.' + pattern.slice(2))) return true
      } else if (host === pattern) {
        return true
      }
    }
    return false
  }
  if (!Array.isArray(domains) || domains.length > 64) {
    error('INVALID_DOMAIN', 'networkDomains 必须为最多包含 64 项的数组')
  } else for (const domain of domains) {
    const pattern = typeof domain === 'string' ? domain.toLowerCase().trim().replace(/\.+$/, '') : ''
    if (!isValidDomainPattern(pattern)) {
      error('INVALID_DOMAIN', '仅允许精确公网域名或受控多级子域通配（如 *.example.com）', '禁止 *、顶级域通配、IP、内网地址和路径')
    } else declaredDomains.add(pattern)
  }
  if (format === 'js') {
    // Links returned for display/copy do not request network access.
    for (const m of trimmed.matchAll(/\bBiliPai\.http\.(?:get|post|request|streamSse)\s*\(\s*["'\x60]https?:\/\/([a-zA-Z0-9.-]+)(?:[:/]|["'`])/g)) {
      const host = m[1].toLowerCase().replace(/\.+$/, '')
      if (host && !matchesDeclaredDomain(host)) {
        issues.push({ severity: 'error', code: 'UNDECLARED_DOMAIN', message: `请求了未声明域名 "${host}"`, hint: `将 "${host}" 加入 permissions.networkDomains` })
      }
    }
  }
  if (manifest.composer != null || (Array.isArray(manifest.mounts) && manifest.mounts.some(m => m?.slot === 'comment.composer'))) {
    const allowedLayouts = new Set(['keyboard', 'kaomoji', 'stickers'])
    const allowedActions = new Set(['insert', 'backspace', 'newline', 'clear_selection', 'undo', 'script'])
    const allowedStyles = new Set(['normal', 'accent', 'muted'])
    const tabs = manifest.composer?.tabs
    const settingsByKey = new Map(
      Array.isArray(manifest.settings) ? manifest.settings.map(s => [s?.key, s]) : []
    )
    if (!Array.isArray(tabs) || tabs.length === 0 || tabs.length > 8) {
      issues.push({ severity: 'error', code: 'INVALID_COMPOSER_TABS', message: 'composer.tabs 需包含 1..8 个标签页', hint: '补充 tabs 数组' })
    } else {
      const seenTabs = new Set()
      for (const tab of tabs) {
        if (typeof tab?.id !== 'string' || !tab.id.trim() || tab.id.length > 64 || seenTabs.has(tab.id)) {
          issues.push({ severity: 'error', code: 'INVALID_COMPOSER_TAB_ID', message: `composer tab id 无效或重复: "${tab?.id}"` })
        }
        seenTabs.add(tab?.id)
        if (typeof tab?.title !== 'string' || tab.title.trim().length === 0 || String(tab.title).length > 24) {
          issues.push({ severity: 'error', code: 'INVALID_COMPOSER_TAB_TITLE', message: `composer tab "${tab?.id}" title 无效` })
        }
        const layout = tab?.layout ?? 'keyboard'
        if (!allowedLayouts.has(layout)) {
          issues.push({ severity: 'error', code: 'INVALID_COMPOSER_LAYOUT', message: `未知 composer layout: "${layout}"`, hint: '允许值: keyboard, kaomoji, stickers' })
        }
        const cols = tab?.columns ?? 4
        if (!Number.isInteger(cols) || cols < 2 || cols > 8) {
          issues.push({ severity: 'error', code: 'INVALID_COMPOSER_COLUMNS', message: `composer tab "${tab?.id}" columns 需在 2..8 之间` })
        }
        const boundKey = typeof tab?.settingsKey === 'string' && tab.settingsKey.trim() ? tab.settingsKey.trim() : null
        if (boundKey) {
          const boundSetting = settingsByKey.get(boundKey)
          if (!boundSetting || boundSetting.type !== 'stringList') {
            issues.push({ severity: 'error', code: 'INVALID_COMPOSER_SETTINGS_KEY', message: `composer tab "${tab?.id}" 的 settingsKey "${boundKey}" 必须引用 stringList 设置项` })
          }
          if (layout === 'stickers') {
            issues.push({ severity: 'error', code: 'INVALID_COMPOSER_SETTINGS_KEY', message: 'stickers 面板暂不支持通过 settingsKey 动态展开' })
          }
        }
        if (tab?.keys !== undefined && !Array.isArray(tab.keys)) error('INVALID_COMPOSER_KEYS', 'keys 必须是数组')
        const keys = Array.isArray(tab?.keys) ? tab.keys : []
        if ((!boundKey && keys.length === 0) || keys.length > 160) {
          issues.push({ severity: 'error', code: 'INVALID_COMPOSER_KEYS', message: `composer tab "${tab?.id}" keys 数量超出允许范围` })
          continue
        }
        for (const k of keys) {
          const action = k?.action ?? 'insert'
          const style = k?.style ?? 'normal'
          const span = k?.span ?? 1
          if (typeof k?.label !== 'string' || k.label.trim().length === 0 || String(k.label).length > 48) {
            issues.push({ severity: 'error', code: 'INVALID_COMPOSER_KEY_LABEL', message: `按键 label 无效 (${tab?.id})` })
          }
          if (k?.insert !== undefined && (typeof k.insert !== 'string' || k.insert.length > 500)) error('INVALID_COMPOSER_INSERT', 'insert 最多 500 字符')
          if (!allowedActions.has(action)) {
            issues.push({ severity: 'error', code: 'INVALID_COMPOSER_KEY_ACTION', message: `未知按键动作: "${action}"` })
          }
          if (action === 'script') {
            const mountEntry = Array.isArray(manifest.mounts)
              ? manifest.mounts.find(m => m?.slot === 'comment.composer')?.entry
              : null
            const entryName = String(k?.entry ?? mountEntry ?? '').trim()
            if (format !== 'js' || manifest.bpxVersion !== 2) {
              issues.push({ severity: 'error', code: 'INVALID_COMPOSER_SCRIPT_FORMAT', message: `script 按键仅支持 BPX v2 脚本扩展 (.bpx.js)` })
            }
            if (!/^[A-Za-z_$][A-Za-z0-9_$]{0,63}$/.test(entryName)) {
              issues.push({ severity: 'error', code: 'INVALID_COMPOSER_SCRIPT_ENTRY', message: `按键 "${k?.label}" 缺少合法的 script 处理函数名 entry` })
            }
          }
          if (!allowedStyles.has(style)) {
            issues.push({ severity: 'error', code: 'INVALID_COMPOSER_KEY_STYLE', message: `未知按键样式: "${style}"` })
          }
          if (!Number.isInteger(span) || span < 1 || span > cols) {
            issues.push({ severity: 'error', code: 'INVALID_COMPOSER_KEY_SPAN', message: `按键 "${k?.label}" span 需在 1..${cols} 之间` })
          }
          if (k?.variants != null) {
            if (!Array.isArray(k.variants) || k.variants.length > 12 ||
                k.variants.some(v => typeof v !== 'string' || !v.length || v.length > 200)) {
              issues.push({ severity: 'error', code: 'INVALID_COMPOSER_KEY_VARIANTS', message: `按键 "${k?.label}" variants 需为最多 12 个非空字符串（单项 ≤ 200 字符）` })
            }
          }
          if (layout === 'stickers' || k?.imageUrl) {
            const rawUrl = String(k?.imageUrl || '').trim()
            if (rawUrl.startsWith('bpx-local://')) {
              const rest = rawUrl.slice('bpx-local://'.length)
              const validLocal = /^[a-z0-9_]{1,40}\/[a-zA-Z0-9_-]{1,48}\.(png|jpg|gif|webp)$/.test(rest)
              if (!validLocal) {
                issues.push({ severity: 'error', code: 'INVALID_LOCAL_STICKER_URL', message: `无效的本地表情路径: "${rawUrl}"` })
              }
            } else {
              let parsed = null
              try { parsed = new URL(rawUrl) } catch { parsed = null }
              const host = parsed ? parsed.hostname.toLowerCase().replace(/\.$/, '') : ''
              if (!parsed || parsed.username || parsed.password || parsed.protocol !== 'https:' || !declaredDomains.has(host)) {
                issues.push({ severity: 'error', code: 'INVALID_STICKER_URL', message: `表情图片 URL 必须为已声明白名单的 HTTPS 域名: "${rawUrl}"`, hint: '将图片域名加入 permissions.networkDomains' })
              }
            }
          }
        }
      }
    }
  }
  if (Array.isArray(manifest.settings)) {
    const keys = new Set()
    for (const s of manifest.settings) {
      if (s && !['header', 'divider'].includes(s.type)) {
        if (keys.has(s.key)) error('DUPLICATE_SETTING', '重复的设置项 key: ' + s.key)
        keys.add(s.key)
      }
      if (s?.type === 'secret' && s.default !== undefined) {
        issues.push({ severity: 'error', code: 'SECRET_DEFAULT', message: '密钥不能包含默认值', hint: '通过用户设置填写' })
      }
      if (s?.type === 'url') {
        if (s.default !== undefined) {
          issues.push({ severity: 'error', code: 'URL_DEFAULT', message: '自定义端点（url）不能包含默认值', hint: '由用户在扩展设置中手动填写公网 HTTPS 地址' })
        }
        if (manifest.bpxVersion !== 2) {
          issues.push({ severity: 'error', code: 'BPX_V2_REQUIRED', message: '自定义端点设置项（url）需要 BPX v2' })
        }
      }
      const isDecorative = s?.type === 'header' || s?.type === 'divider'
      if (!ALLOWED_SETTING_TYPES.has(s?.type) || (!isDecorative && (typeof s?.key !== 'string' || !s.key.trim()))) {
        issues.push({ severity: 'error', code: 'INVALID_SETTING', message: `设置项 "${s?.key ?? ''}" 类型 "${s?.type}" 无效`, hint: '使用标准 Schema 控件类型，可编辑项必须提供非空 key' })
      }
      if (s?.type === 'slider' && ([s.min, s.max, s.step].some(v => v != null && !Number.isFinite(v)) ||
          (s.max ?? 100) <= (s.min ?? 0))) {
        issues.push({ severity: 'error', code: 'INVALID_SLIDER_RANGE', message: `滑块 "${s.key}" max 必须大于 min`, hint: '调整 min/max 区间' })
      }
      if ((s?.type === 'segment' || s?.type === 'select') && (!Array.isArray(s.options) || s.options.length === 0 ||
          s.options.some(o => typeof o?.label !== 'string' || typeof o?.value !== 'string'))) {
        issues.push({ severity: 'error', code: 'MISSING_OPTIONS', message: `选项 "${s.key}" 缺少 options`, hint: '至少声明 1 个 { label, value } 选项' })
      }
    }
  }
  if (/\([^()"\n]*[+*][^()"\n]*\)[+*]/.test(trimmed)) {
    issues.push({ severity: 'error', code: 'REDOS_RISK', message: '检测到嵌套量词高危回溯正则', hint: '改用有界字符类避免卡死线程' })
  }

  if (rawBytes > 192 * 1024) {
    issues.push({ severity: 'error', code: 'TOO_LARGE', message: '源码超过 192 KiB', hint: '缩小文件大小' })
  }
  return { file: fileLabel, ok: !issues.some(i => i.severity === 'error'), format, manifest, issues }
}
