import { inspectBpxSource } from '../../../plugins/tools/bpx-validation.mjs'

export interface ValidationIssue {
  severity: 'error' | 'warning'
  code: string
  message: string
  fixHint: string
}

export interface ParsedBpxSummary {
  format: 'json' | 'js'
  manifest: Record<string, any> | null
  issues: ValidationIssue[]
  rawBytes: number
  minAppVersionCode?: number
}

export function validateBpxSource(rawSource: string): ParsedBpxSummary {
  const { format, manifest, issues, rawBytes, minAppVersionCode } = inspectBpxSource(rawSource)
  return {
    format, manifest, rawBytes, minAppVersionCode,
    issues: issues.map(({ severity, code, message, hint }) => ({
      severity, code, message, fixHint: hint ?? "",
    })),
  }
}

export function buildAiFixPrompt(source: string, issues: ValidationIssue[]): string {
  const problemList = issues
    .map((it, idx) => `${idx + 1}. [${it.code}] ${it.message}\n   修复要求：${it.fixHint}`)
    .join('\n')

  return `我把你生成的 BiliPai 扩展代码放进了官方 .bpx v2 校验台，发现了以下问题，请按修复要求直接输出修正后的完整单文件代码（不要省略任何部分）：

## 校验器报错清单
${problemList}

## 当前待修复代码
\`\`\`
${source}
\`\`\``
}

function bytesToBase64Url(bytes: Uint8Array): string {
  let binary = ''
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i])
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

export async function encodeBpxOfflineUri(
  source: string,
  format: 'json' | 'js'
): Promise<{ uri: string; compressedBytes: number; withinQrBudget: boolean }> {
  const inputBytes = new TextEncoder().encode(source.trim())
  let compressed = inputBytes
  let codec = 'raw'

  let cs: CompressionStream | undefined
  if (typeof CompressionStream !== 'undefined') {
    try {
      cs = new CompressionStream('deflate-raw')
    } catch (error) {
      // Some browsers support only gzip and deflate. The host also accepts raw bytes.
      if (!(error instanceof TypeError)) throw error
    }
  }
  if (cs) {
    const stream = new Blob([inputBytes]).stream().pipeThrough(cs)
    const buf = await new Response(stream).arrayBuffer()
    compressed = new Uint8Array(buf)
    codec = 'deflate'
  }

  const payload = bytesToBase64Url(compressed)
  const uri = `bilipai://ext/preview?v=1&f=${format}&c=${codec}&payload=${payload}`
  return {
    uri,
    compressedBytes: compressed.byteLength,
    withinQrBudget: compressed.byteLength <= 2048
  }
}
