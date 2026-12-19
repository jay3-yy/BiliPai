#!/usr/bin/env node
/**
 * BiliPai Extension 2.0 (.bpx v1/v2) 零依赖静态合规体检工具
 *
 * 用法:
 *   node plugins/tools/validate-bpx.mjs <文件或目录> [--json] [--target-app-code=686]
 */
import { fileURLToPath } from 'node:url'
import { isVersionCode } from './bpx-capabilities.mjs'
import { inspectBpxSource } from './bpx-validation.mjs'
import fs from 'node:fs'
import path from 'node:path'
import crypto from 'node:crypto'
import zlib from 'node:zlib'

export function validateBpxContent(rawSource, fileLabel = '<stdin>', targetAppVersionCode) {
  const report = inspectBpxSource(rawSource, fileLabel, targetAppVersionCode)
  if (!report.manifest) return report
  const trimmed = rawSource.trim()
  const { format } = report
  const sha256 = crypto.createHash('sha256').update(trimmed, 'utf8').digest('hex')
  const deflated = zlib.deflateRawSync(Buffer.from(trimmed, 'utf8'))
  const payload = deflated.toString('base64url')
  const previewUri = `bilipai://ext/preview?v=1&f=${format}&c=deflate&payload=${payload}`
  return {
    ...report,
    sha256,
    compressedBytes: deflated.byteLength,
    withinQrBudget: deflated.byteLength <= 2048,
    previewUri: report.ok && deflated.byteLength <= 2048 ? previewUri : null,
  }
}

function collectTargets(targetPath) {
  const stat = fs.statSync(targetPath)
  if (stat.isFile()) return [targetPath]
  const out = []
  for (const entry of fs.readdirSync(targetPath, { withFileTypes: true })) {
    const full = path.join(targetPath, entry.name)
    if (entry.isDirectory()) out.push(...collectTargets(full))
    else if (entry.name.endsWith('.bpx.json') || entry.name.endsWith('.bpx.js')) out.push(full)
  }
  return out.sort()
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const args = process.argv.slice(2)
  const jsonOutput = args.includes('--json')
  const targetArg = args.find((a) => !a.startsWith('--'))

  const target = args.find(a => a === '--target-app-code' || a.startsWith('--target-app-code='))
  const targetCode = target === undefined ? undefined : Number(target.split('=')[1])
  if (!targetArg || (targetCode !== undefined && !isVersionCode(targetCode))) {
    console.error('用法: node plugins/tools/validate-bpx.mjs <文件或目录> [--json] [--target-app-code=686]')
    process.exit(2)
  }

  const files = collectTargets(path.resolve(targetArg))
  const results = files.map((f) => validateBpxContent(fs.readFileSync(f, 'utf8'), path.relative(process.cwd(), f), targetCode))
  const allOk = results.length > 0 && results.every((r) => r.ok)

  if (jsonOutput) {
    console.log(JSON.stringify({ ok: allOk, count: results.length, results }, null, 2))
  } else {
    for (const r of results) {
      const badge = r.ok ? '✅ PASS' : '❌ FAIL'
      console.log(`${badge}  ${r.file}  (${r.manifest?.id || 'unknown'} · 最低版本码 ${r.minAppVersionCode ?? '-'} · 压缩后 ${r.compressedBytes ?? '-'} B)`)
      for (const it of r.issues) {
        console.log(`   [${it.severity.toUpperCase()}:${it.code}] ${it.message}${it.hint ? ' → ' + it.hint : ''}`)
      }
    }
    console.log(`\n共体检 ${results.length} 个扩展包，结果：${allOk ? '全部通过' : '存在未通过项'}`)
  }

  process.exit(allOk ? 0 : 1)
}
