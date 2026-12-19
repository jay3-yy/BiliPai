#!/usr/bin/env node
/**
 * BiliPai BPX v2 本地热重载推送工具（配合应用内 DevServer 127.0.0.1:42691）
 *
 * 使用步骤:
 *   1. 在 BiliPai 插件中心开启「本地热重载 DevServer」
 *   2. adb forward tcp:42691 tcp:42691
 *   3. 将插件中心显示的配对凭证填入环境变量 BPX_DEV_TOKEN，推送后在应用内确认安装。
 *   4. node plugins/tools/dev-push-bpx.mjs <扩展文件路径> [--port=42691] [--watch]
 */
import fs from 'node:fs'
import net from 'node:net'
import path from 'node:path'

const args = process.argv.slice(2)
const watch = args.includes('--watch')
const portArg = args.find((a) => a.startsWith('--port='))
const port = portArg ? Number(portArg.split('=')[1]) : 42691
const targetFile = args.find((a) => !a.startsWith('--'))

if (!targetFile) {
  console.error('用法: node plugins/tools/dev-push-bpx.mjs <扩展文件> [--port=42691] [--watch]')
  process.exit(2)
}

const token = process.env.BPX_DEV_TOKEN?.trim()
if (!token) {
  console.error('请先设置插件中心显示的临时 BPX_DEV_TOKEN')
  process.exit(2)
}

const resolvedPath = path.resolve(targetFile)

function sendCommand(payload) {
  return new Promise((resolve, reject) => {
    const client = net.createConnection({ host: '127.0.0.1', port }, () => {
      client.write(JSON.stringify({ ...payload, token }) + '\n')
    })
    client.setTimeout(12000, () => client.destroy(new Error('连接超时')))
    let buf = ''
    client.setEncoding('utf8')
    client.on('data', (chunk) => {
      buf += chunk
      if (buf.includes('\n')) {
        client.end()
      }
    })
    client.on('end', () => {
      try {
        resolve(JSON.parse(buf.trim()))
      } catch (e) {
        reject(new Error(`响应解析失败`))
      }
    })
    client.on('error', reject)
  })
}

async function pushOnce() {
  try {
    const source = fs.readFileSync(resolvedPath, 'utf8')
    const res = await sendCommand({ cmd: 'push', source })
    if (res.ok) {
      console.log(`✅ [${new Date().toLocaleTimeString()}] ${res.message} (${res.id}@${res.version})`)
    } else {
      console.error(`❌ [${new Date().toLocaleTimeString()}] 推送失败: ${res.message}`)
    }
  } catch (err) {
    console.error(`❌ 连接 127.0.0.1:${port} 失败（请确认已开启 DevServer 并执行 adb forward tcp:${port} tcp:${port}）: ${err.message}`)
  }
}

await pushOnce()
if (watch) {
  console.log(`👀 正在监听文件变更: ${resolvedPath}`)
  let timer = null
  fs.watch(resolvedPath, () => {
    clearTimeout(timer)
    timer = setTimeout(pushOnce, 180)
  })
}
