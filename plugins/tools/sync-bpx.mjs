// Run from any directory. Default is read-only. Only mirror named developer assets.
import { existsSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const main = resolve(dirname(fileURLToPath(import.meta.url)), '../..')
const tools = join(main, 'plugins/tools')
const write = process.argv.includes('--write')
const external = process.argv.find(a => a.startsWith('--registry='))?.slice(11)
const read = path => readFileSync(path, 'utf8')
function sync(path, content) {
  if (existsSync(path) && read(path) === content) return
  if (write) writeFileSync(path, content)
  else process.exitCode = 1
  console.log(write ? 'Updated' : 'Out of sync', path)
}

const spec = read(join(main, 'docs-site/reference/spec.md'))
const types = read(join(main, 'plugins/types/bpx-env.d.ts'))
const version = read(join(main, 'app/build.gradle.kts')).match(/^\s*versionCode\s*=\s*(\d+)/m)?.[1]
if (!version) throw new Error('Missing Android versionCode')
const caps = join(tools, 'bpx-capabilities.mjs')
sync(caps, read(caps).replace(/referenceAppVersionCode = \d+/, 'referenceAppVersionCode = ' + version))
const scripts = ['bpx-cases.json', 'bpx-capabilities.mjs', 'bpx-validation.mjs', 'validate-bpx.mjs', 'create-bpx.mjs',
  'build-registry.mjs', 'run-bpx.mjs', 'bpx-compatibility.test.mjs']
function mirror(root) {
  if (!existsSync(join(root, 'scripts/validate-bpx.mjs'))) throw new Error('Unknown registry: ' + root)
  for (const script of scripts) sync(join(root, 'scripts', script), read(join(tools, script)))
  sync(join(root, 'types/bpx-env.d.ts'), types)
}
mirror(join(main, 'plugins/community-registry'))
if (external) {
  mirror(external)
  sync(join(external, 'docs/SLOTS_AND_RUNTIME.md'), spec
    .replace('以下命令从主仓库根目录执行', '以下命令从独立仓库根目录执行')
    .replaceAll('node plugins/tools/', 'node scripts/'))
}
sync(join(main, 'docs-site/public/llms-full.txt'), spec + '\n## TypeScript API\n\n' + types)
