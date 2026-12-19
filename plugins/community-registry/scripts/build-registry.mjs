#!/usr/bin/env node
/**
 * BiliPai BPX v2 扩展源构建与签名脚本（默认 ECDSA P-256，原生兼容 Android 8+ 全版本；亦支持 Ed25519）
 *
 * 子命令与参数:
 *   1. 生成签名密钥对（默认 ECDSA P-256 / PKCS#8 私钥 + X.509 SPKI 公钥，全版本兼容 Android BpxSignatureVerifier）:
 *      node build-registry.mjs --keygen [--alg=ecdsa|ed25519] [--key-out-dir=./keys]
 *
 *   2. 扫描校验扩展目录并构建（可选 Ed25519 签名）registry.json:
 *      node build-registry.mjs \
 *        --dir=./extensions \
 *        --out=./registry.json \
 *        --base-url=https://raw.githubusercontent.com/<org>/<repo>/main/extensions \
 *        --name="BiliPai 社区扩展源" \
 *        --maintainer="BiliPai Community" \
 *        --maintainer-url="https://github.com/<org>/<repo>" \
 *        [--revoked-file=./revoked.json] \
 *        [--private-key-env=BPX_REGISTRY_PRIVATE_KEY | --private-key-file=./keys/private.pem]
 *
 *   3. 校验已生成的 registry.json 摘要与 Ed25519 签名:
 *      node build-registry.mjs --verify --dir=./extensions --registry=./registry.json
 */
import { isVersionCode, registryVersion } from './bpx-capabilities.mjs'
import crypto from 'node:crypto'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { validateBpxContent } from './validate-bpx.mjs'

function parseArgs(argv) {
  const flags = {}
  for (const arg of argv) {
    if (!arg.startsWith('--')) continue
    const eq = arg.indexOf('=')
    if (eq === -1) {
      flags[arg.slice(2)] = true
    } else {
      flags[arg.slice(2, eq)] = arg.slice(eq + 1)
    }
  }
  return flags
}

export function generateKeypair(algorithm = 'ecdsa') {
  const alg = String(algorithm || 'ecdsa').toLowerCase()
  if (alg === 'ed25519') {
    return crypto.generateKeyPairSync('ed25519', {
      publicKeyEncoding: { type: 'spki', format: 'pem' },
      privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
    })
  }
  if (alg === 'ecdsa' || alg === 'ec' || alg === 'p256') {
    return crypto.generateKeyPairSync('ec', {
      namedCurve: 'prime256v1',
      publicKeyEncoding: { type: 'spki', format: 'pem' },
      privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
    })
  }
  throw new Error(`不支持的签名算法: ${algorithm}（可选 ecdsa | ed25519）`)
}

export function generateEd25519Keypair() {
  return generateKeypair('ed25519')
}

function digestForKey(keyObject) {
  return keyObject.asymmetricKeyType === 'ed25519' ? null : 'sha256'
}

export function describeKeyAlgorithm(keyPem) {
  const key = crypto.createPublicKey(keyPem)
  switch (key.asymmetricKeyType) {
    case 'ec':
      return 'ECDSA P-256'
    case 'ed25519':
      return 'Ed25519'
    case 'rsa':
      return 'RSA-SHA256'
    default:
      return key.asymmetricKeyType || 'unknown'
  }
}

export function signNormalizedPayload(rawSource, privateKeyPem) {
  const payloadBytes = Buffer.from(String(rawSource).trim(), 'utf8')
  const key = crypto.createPrivateKey(privateKeyPem)
  return crypto.sign(digestForKey(key), payloadBytes, key).toString('base64')
}

export function verifyNormalizedPayload(rawSource, signatureBase64, publicKeyPem) {
  const payloadBytes = Buffer.from(String(rawSource).trim(), 'utf8')
  const key = crypto.createPublicKey(publicKeyPem)
  const sigBytes = Buffer.from(String(signatureBase64).trim(), 'base64')
  return crypto.verify(digestForKey(key), payloadBytes, key, sigBytes)
}

export function derivePublicKeyPem(privateKeyPem) {
  const priv = crypto.createPrivateKey(privateKeyPem)
  const pub = crypto.createPublicKey(priv)
  return pub.export({ type: 'spki', format: 'pem' }).toString()
}

function collectExtensionFiles(dir) {
  if (!fs.existsSync(dir)) return []
  return fs
    .readdirSync(dir)
    .filter((f) => f.endsWith('.bpx.js') || f.endsWith('.bpx.json'))
    .sort()
    .map((f) => path.join(dir, f))
}

function readRevokedIds(revokedFile) {
  if (!revokedFile || !fs.existsSync(revokedFile)) return []
  const parsed = JSON.parse(fs.readFileSync(revokedFile, 'utf8'))
  const list = Array.isArray(parsed) ? parsed : parsed?.revokedIds
  if (!Array.isArray(list)) return []
  return [...new Set(list.map((s) => String(s).trim()).filter(Boolean))].sort()
}

export function buildRegistry({
  extensionsDir,
  baseUrl,
  name,
  maintainerName = 'BiliPai Community',
  maintainerUrl = '',
  maintainerBiliMid = null,
  privateKeyPem = null,
  minAppVersionCode = 1,
  revokedIds = [],
  updatedAt = new Date().toISOString().slice(0, 10),
}) {
  const floor = typeof minAppVersionCode === 'boolean' ? NaN : Number(minAppVersionCode)
  if (!isVersionCode(floor)) throw new Error('无效的 --min-app-version-code')
  const normalizedBase = String(baseUrl || '').replace(/\/+$/, '')
  if (!normalizedBase.startsWith('https://')) {
    throw new Error(`--base-url 必须以 https:// 开头，实际为: ${baseUrl}`)
  }

  const files = collectExtensionFiles(extensionsDir)
  const seenIds = new Set()
  const publicKeyPem = privateKeyPem ? derivePublicKeyPem(privateKeyPem).trim() : null
  const extensions = []
  const errors = []

  for (const file of files) {
    const fileName = path.basename(file)
    const rawSource = fs.readFileSync(file, 'utf8')
    const check = validateBpxContent(rawSource)
    if (!check.ok) {
      errors.push(`${fileName}: ${check.issues.map((i) => `[${i.code}] ${i.message}`).join('; ')}`)
      continue
    }
    const manifest = check.manifest
    if (seenIds.has(manifest.id)) {
      errors.push(`${fileName}: 重复的扩展 ID "${manifest.id}"`)
      continue
    }
    seenIds.add(manifest.id)

    const slots = [...new Set(manifest.mounts.map((m) => m.slot))]
    const entry = {
      id: manifest.id,
      name: manifest.name,
      version: manifest.version,
      minAppVersionCode: Math.max(floor, check.minAppVersionCode),
      slots,
      description: manifest.description || '',
      downloadUrl: `${normalizedBase}/${fileName}`,
      sha256: check.sha256,
      authorName: manifest.author?.name || 'Community',
    }
    if (typeof manifest.author?.biliMid === 'number') {
      entry.authorBiliMid = manifest.author.biliMid
    }
    if (privateKeyPem) {
      entry.signature = signNormalizedPayload(rawSource, privateKeyPem)
    }
    extensions.push(entry)
  }

  if (errors.length > 0) {
    throw new Error(`扩展校验失败:\n- ${errors.join('\n- ')}`)
  }

  const manifestObj = {
    registryVersion,
    name: name || 'BiliPai Community Extensions',
    maintainer: {
      name: maintainerName,
      ...(maintainerBiliMid ? { biliMid: Number(maintainerBiliMid) } : {}),
      ...(maintainerUrl ? { url: maintainerUrl } : {}),
    },
    updatedAt,
    ...(publicKeyPem ? { publicKeyPem } : {}),
    ...(revokedIds.length > 0 ? { revokedIds } : {}),
    extensions,
  }
  return manifestObj
}

export function verifyRegistry(extensionsDir, registryJsonPath) {
  const registry = JSON.parse(fs.readFileSync(registryJsonPath, 'utf8'))
  const hasPubKey = Boolean(registry.publicKeyPem && registry.publicKeyPem.trim())
  const errors = []

  if ((registry.registryVersion ?? 1) !== registryVersion) errors.push('不支持的 registryVersion')
  for (const entry of registry.extensions || []) {
    const fileName = path.basename(new URL(entry.downloadUrl).pathname)
    const filePath = path.join(extensionsDir, fileName)
    if (!fs.existsSync(filePath)) {
      errors.push(`${entry.id}: 找不到本地文件 ${fileName}`)
      continue
    }
    const raw = fs.readFileSync(filePath, 'utf8')
    const check = validateBpxContent(raw)
    if (!check.ok) {
      errors.push(`${entry.id}: 静态体检失败 (${check.issues.map((i) => i.code).join(', ')})`)
      continue
    }
    if (entry.id !== check.manifest.id || entry.version !== check.manifest.version) errors.push(entry.id + ': 扩展身份或版本不一致')
    if (!isVersionCode(entry.minAppVersionCode ?? 1) || (entry.minAppVersionCode ?? 1) < check.minAppVersionCode) {
      errors.push(entry.id + ': 最低应用版本低于扩展要求或格式无效')
    }
    if (check.sha256 !== entry.sha256) {
      errors.push(`${entry.id}: SHA-256 不一致 (清单=${entry.sha256}, 实际=${check.sha256})`)
    }
    if (hasPubKey) {
      if (!entry.signature) {
        errors.push(`${entry.id}: 仓库声明了 publicKeyPem，但条目缺少 signature`)
      } else if (!verifyNormalizedPayload(raw, entry.signature, registry.publicKeyPem)) {
        errors.push(`${entry.id}: ${describeKeyAlgorithm(registry.publicKeyPem)} 签名验证失败`)
      }
    }
  }
  return {
    ok: errors.length === 0,
    count: (registry.extensions || []).length,
    signed: hasPubKey,
    algorithm: hasPubKey ? describeKeyAlgorithm(registry.publicKeyPem) : null,
    errors,
  }
}

const isMain = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)

if (isMain) {
  const flags = parseArgs(process.argv.slice(2))

  if (flags.keygen) {
    const alg = String(flags.alg || 'ecdsa').toLowerCase()
    const outDir = path.resolve(flags['key-out-dir'] || './keys')
    fs.mkdirSync(outDir, { recursive: true })
    const { publicKey, privateKey } = generateKeypair(alg)
    const privPath = path.join(outDir, 'bpx-registry-private.pem')
    const pubPath = path.join(outDir, 'bpx-registry-public.pem')
    fs.writeFileSync(privPath, privateKey, { mode: 0o600 })
    fs.writeFileSync(pubPath, publicKey, 'utf8')
    console.log(`🔐 已生成 ${describeKeyAlgorithm(publicKey)} 扩展源密钥对:`)
    console.log(`   私钥（请存入 GitHub Actions Secret: BPX_REGISTRY_PRIVATE_KEY，切勿提交到仓库）: ${privPath}`)
    console.log(`   公钥（会自动嵌入 registry.json 的 publicKeyPem 字段）: ${pubPath}`)
    process.exit(0)
  }

  if (flags.verify) {
    const dir = path.resolve(flags.dir || './extensions')
    const reg = path.resolve(flags.registry || './registry.json')
    const res = verifyRegistry(dir, reg)
    if (!res.ok) {
      console.error('❌ registry.json 校验失败:')
      for (const e of res.errors) console.error('  -', e)
      process.exit(1)
    }
    console.log(`✅ registry.json 校验通过（${res.count} 个扩展 · ${res.signed ? `${res.algorithm} 已验签` : '未签名'}）`)
    process.exit(0)
  }

  const extensionsDir = path.resolve(flags.dir || './extensions')
  const outPath = path.resolve(flags.out || './registry.json')
  const baseUrl = flags['base-url']
  if (!baseUrl) {
    console.error('缺少必需参数 --base-url（例如 --base-url=https://raw.githubusercontent.com/<org>/<repo>/main/extensions）')
    process.exit(2)
  }

  let privateKeyPem = null
  if (flags['private-key-file']) {
    privateKeyPem = fs.readFileSync(path.resolve(flags['private-key-file']), 'utf8')
  } else {
    const envName = flags['private-key-env'] || 'BPX_REGISTRY_PRIVATE_KEY'
    if (process.env[envName] && process.env[envName].trim()) {
      privateKeyPem = process.env[envName].replace(/\\n/g, '\n').trim()
    }
  }

  if (flags['require-signature'] && !privateKeyPem) {
    console.error('❌ 指定了 --require-signature，但未提供私钥环境变量或 --private-key-file')
    process.exit(2)
  }

  const revokedIds = readRevokedIds(flags['revoked-file'] ? path.resolve(flags['revoked-file']) : null)
  const registry = buildRegistry({
    extensionsDir,
    baseUrl,
    name: flags.name || 'BiliPai 社区扩展源',
    maintainerName: flags.maintainer || 'BiliPai Community',
    maintainerUrl: flags['maintainer-url'] || '',
    maintainerBiliMid: flags['maintainer-bili-mid'] || null,
    privateKeyPem,
    minAppVersionCode: flags['min-app-version-code'] ?? 1,
    revokedIds,
  })

  fs.mkdirSync(path.dirname(outPath), { recursive: true })
  fs.writeFileSync(outPath, JSON.stringify(registry, null, 2) + '\n', 'utf8')
  console.log(
    `✅ 已生成 ${outPath}（${registry.extensions.length} 个扩展 · ${
      registry.publicKeyPem ? `${describeKeyAlgorithm(registry.publicKeyPem)} 已签名` : '未签名模式'
    }${revokedIds.length ? ` · 已吊销 ${revokedIds.length} 个` : ''}）`
  )
}
