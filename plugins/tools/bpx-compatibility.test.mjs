import test from 'node:test'
import assert from 'node:assert/strict'
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { tmpdir } from 'node:os'
import { validateBpxContent } from './validate-bpx.mjs'
import { runBpxSource } from './run-bpx.mjs'
import { buildRegistry, verifyRegistry } from './build-registry.mjs'

const manifest = {
  bpxVersion: 2, id: 'local.example', version: '1.0.0-rc.2+dev', name: 'Example',
  author: { name: 'Example' }, mounts: [{ slot: 'action.menu' }]
}
const source = (overrides = {}, handlers = 'onAction() { return { toast: "ok" } }') =>
  'globalThis.BPX = { manifest: ' + JSON.stringify({ ...manifest, ...overrides }) + ',\n handlers: {' + handlers + '} }'
const check = (overrides, code) => validateBpxContent(source(overrides), 'example', code)
const composer = { mounts: [{ slot: 'comment.composer' }], composer: { tabs: [{
  id: 't', title: 'Tools', keys: [{ label: 'A', action: 'script', entry: 'a' }, { label: 'B', action: 'script', entry: 'b' }]
}] } }

test('v1 and historical defaults remain usable, unknown versions fail', async () => {
  const legacy = check({ bpxVersion: 1 })
  assert.equal(legacy.ok, true)
  assert.ok(legacy.issues.some(i => i.code === 'DEPRECATED_BPX_VERSION' && i.severity === 'warning'))
  assert.equal((await runBpxSource(source({ bpxVersion: 1 }))).output.toast, 'ok')
  const defaults = check({ bpxVersion: undefined, version: undefined })
  assert.equal(defaults.manifest.bpxVersion, 2)
  assert.equal(defaults.manifest.version, '1.0.0')
  for (const v of [0, 3, '2', null, 1.5]) assert.equal(check({ bpxVersion: v }).ok, false)
  for (const v of [0, -1, '686', 2.5, null, 2147483648]) assert.equal(check({ minAppVersionCode: v }).ok, false)
  assert.equal(check({ bpxVersion: 1, mounts: [{ slot: 'action.menu', target: 'comment' }] }).ok, false)
  assert.equal(check({ bpxVersion: 1, permissions: { events: ['enabled'] } }).ok, false)
})

test('minimum host gate runs before JS and exposes version properties at the boundary', async () => {
  const future = check({ minAppVersionCode: 2147483647 })
  assert.ok(future.ok && future.issues.some(i => i.code === 'FUTURE_APP_VERSION' && i.severity === 'warning'))
  const script = source({ minAppVersionCode: 700 },
    'onAction() { return { toast: BiliPai.bpxVersion + "/" + BiliPai.appVersionCode } }')
  const blocked = await runBpxSource(script + '\nthrow Error("must not run")', { targetAppVersionCode: 699 })
  assert.equal(blocked.stage, 'validate')
  assert.equal(blocked.issues[0].code, 'APP_VERSION')
  assert.equal((await runBpxSource(script, { targetAppVersionCode: 700 })).output.toast, '2/700')
  for (const slot of ['detail.companion', 'player.track', 'home.lens', 'community.craft', 'action.menu']) {
    assert.equal(check({ mounts: [{ slot }] }, 685).ok, true)
    assert.equal(check({ mounts: [{ slot }] }, 684).ok, false)
  }
})

test('composer version, key precedence and explicit draft access', async () => {
  assert.equal(check(composer, 685).ok, false)
  assert.equal(check(composer, 686).ok, true)
  assert.equal(check({ ...composer, bpxVersion: 1 }).ok, false)
  const context = { keyLabel: 'B', draft: 'ABC' }
  const handler = 'b(ctx) { return { insertText: ctx.draft || ctx.keyLabel } }'
  assert.equal((await runBpxSource(source(composer, handler), { context })).output.insertText, 'B')
  const allowed = source({ ...composer, permissions: { draftRead: true } }, handler)
  assert.equal((await runBpxSource(allowed, { context })).output.insertText, 'ABC')
})

test('event subscription and permission restrictions apply in the runner', async () => {
  await assert.rejects(runBpxSource(source(), { eventName: 'enabled' }), /未订阅/)
  const events = source({ permissions: { events: ['enabled'], networkDomains: ['example.org'] } },
    'async onEvent() { await BiliPai.http.get("https://example.org/") }')
  await assert.rejects(runBpxSource(events, { eventName: 'enabled' }), /未在/)
  for (const permissions of [{ videoContext: ['unknown'] }, { storage: 'true' },
    { networkDomains: ['host.local'] }, { networkDomains: Array(65).fill('example.org') }]) {
    assert.equal(check({ permissions }).ok, false)
  }
  assert.equal(check({ mounts: [{ slot: 'home.lens', mode: 'channel' }] }).ok, false)
  assert.equal(validateBpxContent(source() + '\nBiliPai.ws.open()').ok, false)
  assert.equal(check({ settings: [{ key: 'x', type: 'text' }, { key: 'x', type: 'secret' }] }).ok, false)
})

test('registry applies the highest minimum and rejects a lowered floor or future format', () => {
  const dir = mkdtempSync(join(tmpdir(), 'bpx-release-'))
  try {
    const path = join(dir, 'registry.json')
    writeFileSync(join(dir, 'example.bpx.js'), source({ minAppVersionCode: 700 }))
    const build = minAppVersionCode => buildRegistry({ extensionsDir: dir, baseUrl: 'https://example.org', minAppVersionCode })
    const registry = build(685)
    assert.equal(registry.extensions[0].minAppVersionCode, 700)
    assert.equal(build(710).extensions[0].minAppVersionCode, 710)
    const verify = value => {
      writeFileSync(path, JSON.stringify(value))
      return verifyRegistry(dir, path).ok
    }
    assert.equal(verify(registry), true)
    assert.equal(verify({ ...registry, registryVersion: 2 }), false)
    registry.extensions[0].minAppVersionCode = 699
    assert.equal(verify(registry), false)
  } finally {
    rmSync(dir, { recursive: true, force: true })
  }
})

const cases = JSON.parse(readFileSync(new URL('./bpx-cases.json', import.meta.url), 'utf8'))
for (const { name, protocol, slot, requires, mode, target, min } of cases) {
  test('shared host case: ' + name, () => {
    const input = { bpxVersion: protocol, name, minAppVersionCode: requires, mounts: [{ slot, target, mode }] }
    if (slot === 'comment.composer') input.composer = { tabs: [{ id: 'x', title: 'X', keys: [{ label: 'A' }] }] }
    const report = check(input)
    assert.equal(report.ok, min !== undefined, JSON.stringify(report.issues))
    if (min !== undefined) {
      assert.equal(report.minAppVersionCode, min)
      assert.equal(check(input, min).ok, true)
      assert.equal(check(input, min - 1).ok, false)
    }
  })
}
