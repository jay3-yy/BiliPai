import test from 'node:test'
import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { mkdtempSync, readFileSync, rmSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { basename, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { runInNewContext } from 'node:vm'
import { validateBpxContent } from './validate-bpx.mjs'
import { runBpxSource } from './run-bpx.mjs'
import { generateKeypair, signNormalizedPayload, verifyNormalizedPayload } from './build-registry.mjs'

const cookbook = fileURLToPath(new URL('../bpx-cookbook/', import.meta.url))
const create = fileURLToPath(new URL('./create-bpx.mjs', import.meta.url))
const registry = JSON.parse(readFileSync(join(cookbook, 'registry.json'), 'utf8'))

test('catalog matches local manifests and normalized source digests', () => {
  for (const entry of registry.extensions) {
    const content = readFileSync(join(cookbook, basename(entry.downloadUrl)), 'utf8')
    const validated = validateBpxContent(content)
    assert.equal(validated.ok, true, JSON.stringify(validated.issues))
    assert.equal(validated.manifest.id, entry.id)
    assert.equal(validated.manifest.version, entry.version)
    assert.equal(validated.sha256, entry.sha256, entry.id)
    assert.deepEqual([...new Set(validated.manifest.mounts.map(m => m.slot))], entry.slots)
  }
})

test('a copied URL does not grant HTTP access', () => {
  const source = readFileSync(join(cookbook, 'quick-copy-meta.bpx.js'), 'utf8')
  const valid = validateBpxContent(source)
  assert.equal(valid.ok, true)
  assert.equal(valid.manifest.permissions.clipboardWrite, true)
  assert.equal(valid.manifest.permissions.networkDomains, undefined)
  const bad = validateBpxContent(source + '\nBiliPai.http.get("https://example.com/test");')
  assert.ok(bad.issues.some(issue => issue.code === 'UNDECLARED_DOMAIN'))
  const nested = validateBpxContent(source + '\nconst matcher = /(x+)+/;')
  assert.ok(nested.issues.some(issue => issue.code === 'REDOS_RISK'))
})

const checks = {
  'detail.companion': out => assert.equal(out.blocks[0].content, 'Demo'),
  'player.track': out => assert.equal(out.markers[0].startSec, 0),
  'player.control': out => assert.equal(out.action, 'none'),
  'home.lens': out => assert.equal(out[0].bvid, 'BVdemo'),
  'channel.feed': out => assert.equal(out.items[0].bvid, 'BV1xx411c7mD'),
  'search.source': out => assert.equal(out.items[0].bvid, 'BV1xx411c7mD'),
  'community.craft': out => assert.ok(out.pinnedCard.summary.includes('1')),
  'comment.composer': manifest => assert.ok(manifest.composer.tabs.length >= 2),
  'action.menu': out => assert.equal(out.toast, 'Demo'),
  'feed.pipe': manifest => assert.ok(manifest.rules.length > 0),
  'theme.skin': manifest => assert.ok(manifest.skin.tokens.light),
}

for (const [slot, check] of Object.entries(checks)) {
  test('generated example returns the expected shape for ' + slot, async () => {
    const root = mkdtempSync(join(tmpdir(), 'bpx-contract-'))
    try {
      const dir = join(root, 'example')
      execFileSync(process.execPath, [create, 'test.local.example', '--slot=' + slot, dir])
      const json = slot === 'feed.pipe' || slot === 'theme.skin' || slot === 'comment.composer'
      const source = readFileSync(join(dir, 'example.bpx.' + (json ? 'json' : 'js')), 'utf8')
      const result = validateBpxContent(source)
      assert.equal(result.ok, true, JSON.stringify(result.issues))
      const mount = result.manifest.mounts[0]
      assert.equal(mount.slot, slot)
      if (json) return check(result.manifest)
      // Only execute the freshly generated template, never registry or user scripts.
      const sandbox = { BiliPai: { log() {} } }
      runInNewContext(source, sandbox, { timeout: 500 })
      const granted = result.manifest.permissions.videoContext
      const ctx = {}
      if (granted.includes('candidates')) ctx.candidates = [{ bvid: 'BVdemo' }]
      if (granted.includes('comments')) ctx.comments = [{ rpid: 10 }]
      if (granted.includes('metadata')) ctx.title = 'Demo'
      check(await sandbox.BPX.handlers[mount.entry](ctx, {}))
    } finally {
      rmSync(root, { recursive: true, force: true })
    }
  })
}

test('all four new targets work with only the requested data', async () => {
  const root = mkdtempSync(join(tmpdir(), 'bpx-actions-'))
  try {
    for (const target of ['comment', 'player_more', 'video_card', 'related_video']) {
      const dir = join(root, target)
      execFileSync(process.execPath, [create, 'test.demo.action', '--slot=action.menu',
        '--target=' + target, '--events=enabled,settingsChanged', dir])
      const source = readFileSync(join(dir, 'action.bpx.js'), 'utf8')
      const result = validateBpxContent(source)
      assert.equal(result.ok, true, JSON.stringify(result.issues))
      assert.equal(result.manifest.mounts[0].target, target)
      assert.deepEqual(result.manifest.permissions.events, ['enabled', 'settingsChanged'])
      const sandbox = { BiliPai: { log() {} } }
      runInNewContext(source, sandbox, { timeout: 500 })
      const handlers = sandbox.BPX.handlers
      await handlers.onEvent({ type: 'enabled', version: '1.0.0', sequence: 1 })
      const input = { target }
      const granted = result.manifest.permissions.videoContext
      if (granted.includes('comments')) input.comment = { content: 'ABC' }
      if (granted.includes('metadata')) input.title = 'Video'
      if (granted.includes('playbackPosition')) input.positionMs = 32900
      const value = await handlers.handleSlot(input, {})
      assert.equal(value.toast, target === 'comment' ? '评论字数 3' : target === 'player_more' ? '已播放 32 秒' : 'Video')
    }
  } finally {
    rmSync(root, { recursive: true, force: true })
  }
})

test('invalid targets, duplicate mounts and lifecycle events are rejected', () => {
  const source = readFileSync(join(cookbook, 'menu-notes.bpx.js'), 'utf8')
  for (const [from, to, code] of [
    ['"player_more"', '"missing"', 'INVALID_ACTION_TARGET'],
    ['"related"', '"card"', 'DUPLICATE_MOUNT'],
    ['"enabled"', '"uninstalled"', 'INVALID_EVENTS'],
    ['"updated"', '"enabled"', 'INVALID_EVENTS']
  ]) {
    const result = validateBpxContent(source.replace(from, to))
    assert.ok(result.issues.some(issue => issue.code === code), code)
  }
})

test('menu notes uses the selected item and only stores its own version on activation', async () => {
  const saved = new Map()
  const sandbox = { BiliPai: { storage: { set: async (k, v) => saved.set(k, v) } } }
  const source = readFileSync(join(cookbook, 'menu-notes.bpx.js'), 'utf8')
  runInNewContext(source, sandbox, { timeout: 500 })
  const actions = sandbox.BPX.handlers
  const video = { title: 'Intro', url: 'https://www.bilibili.com/video/BVdemo?p=2', positionMs: 75500 }
  assert.equal(actions.video(video).copyText, 'Intro\n' + video.url)
  assert.equal(actions.quote({ comment: { content: 'Hello', memberName: 'Alice' } }).copyText, 'Alice：Hello')
  assert.equal(actions.time(video).copyText, 'Intro [1:15]\n' + video.url + '&t=75')
  assert.equal(saved.size, 0)
  await actions.onEvent({ type: 'updated', version: '1.2.0', sequence: 4 })
  assert.deepEqual([...saved], [['lastActiveVersion', '1.2.0']])
})

test('run-bpx executes offline cookbook scripts with host-aligned context and permission filtering', async () => {
  for (const file of [
    'desc-chapters.bpx.js',
    'link-radar.bpx.js',
    'scene-lens.bpx.js',
    'comment-rep.bpx.js',
    'menu-notes.bpx.js',
    'quick-copy-meta.bpx.js',
    'hidden-gems-lens.bpx.js',
  ]) {
    const src = readFileSync(join(cookbook, file), 'utf8')
    const res = await runBpxSource(src)
    assert.equal(res.ok, true, file)
    assert.equal(res.stage, 'runtime', file)
  }

  // Undeclared clipboardWrite must be rejected just like Android BpxPolicy
  const badClipboard = `
    globalThis.BPX = {
      manifest: {
        bpxVersion: 2,
        id: "test.local.bad_clip",
        name: "BadClip",
        version: "1.0.0",
        author: { name: "T" },
        mounts: [{ slot: "action.menu", target: "video_detail", entry: "onAction" }],
        permissions: { videoContext: ["metadata"] }
      },
      handlers: { onAction(ctx) { return { copyText: ctx.title }; } }
    };
  `
  await assert.rejects(() => runBpxSource(badClipboard), /clipboardWrite/)
})

test('build-registry signs and verifies both ECDSA P-256 (Android 8+) and Ed25519 keys', () => {
  const sample = readFileSync(join(cookbook, 'link-radar.bpx.js'), 'utf8')
  for (const alg of ['ecdsa', 'ed25519']) {
    const { publicKey, privateKey } = generateKeypair(alg)
    const sig = signNormalizedPayload(sample, privateKey)
    assert.equal(verifyNormalizedPayload(sample, sig, publicKey), true, alg)
    assert.equal(verifyNormalizedPayload(sample + '\n// tampered', sig, publicKey), false, alg)
  }
})

test('P1 cookbook examples execute and playerControl permission is enforced', async () => {
  const uiRes = await runBpxSource(readFileSync(join(cookbook, 'declarative-ui-demo.bpx.js'), 'utf8'))
  assert.equal(uiRes.ok, true)
  assert.deepEqual([...uiRes.output.blocks.map(b => b.type)], ['form', 'list', 'imageCard'])

  const channelSrc = readFileSync(join(cookbook, 'channel-search-demo.bpx.js'), 'utf8')
  const channelRes = await runBpxSource(channelSrc, { slot: 'channel.feed' })
  assert.equal(channelRes.ok, true)
  assert.ok(channelRes.output.items.length >= 1)
  const searchRes = await runBpxSource(channelSrc, { slot: 'search.source', context: { query: 'BPX' } })
  assert.equal(searchRes.ok, true)
  assert.ok(searchRes.output.items[0].title.includes('BPX'))

  const playerSrc = readFileSync(join(cookbook, 'smart-player-control.bpx.js'), 'utf8')
  const skipRes = await runBpxSource(playerSrc, {
    slot: 'player.control',
    context: { event: 'player.position', positionMs: 10_000, durationSec: 300 },
    settings: { skip_intro_sec: 45 },
  })
  assert.equal(skipRes.ok, true)
  assert.equal(skipRes.output.action, 'seek')
  assert.equal(skipRes.output.seekSec, 45)

  const rateRes = await runBpxSource(playerSrc, {
    slot: 'player.control',
    context: { event: 'player.started', rate: 1.0, positionMs: 0, durationSec: 300 },
    settings: { study_rate: 1.5 },
  })
  assert.equal(rateRes.ok, true)
  assert.equal(rateRes.output.action, 'setRate')
  assert.equal(rateRes.output.playbackRate, 1.5)

  const deniedPlayer = `
    globalThis.BPX = {
      manifest: {
        bpxVersion: 2,
        id: "test.local.no_ctrl",
        name: "NoCtrl",
        version: "1.0.0",
        author: { name: "T" },
        mounts: [{ slot: "player.control", entry: "onPlayerEvent" }],
        permissions: { videoContext: ["playbackPosition"], events: ["player.position"] }
      },
      handlers: { onPlayerEvent() { return { action: "pause" }; } }
    };
  `
  await assert.rejects(() => runBpxSource(deniedPlayer), /playerControl/)
})

test('userDomains, url settings, http.request and storage.clear enforce security boundaries', async () => {
  const missingUrl = `
    globalThis.BPX = {
      manifest: {
        bpxVersion: 2,
        id: "test.local.no_url_setting",
        name: "NoUrl",
        version: "1.0.0",
        author: { name: "T" },
        mounts: [{ slot: "detail.companion", entry: "onOpenSheet" }],
        permissions: { userDomains: true, videoContext: ["metadata"] }
      },
      handlers: { onOpenSheet() { return { blocks: [] }; } }
    };
  `
  assert.ok(validateBpxContent(missingUrl).issues.some(i => i.code === 'MISSING_URL_SETTING'))

  const urlWithDefault = `
    globalThis.BPX = {
      manifest: {
        bpxVersion: 2,
        id: "test.local.url_default",
        name: "UrlDefault",
        version: "1.0.0",
        author: { name: "T" },
        mounts: [{ slot: "detail.companion", entry: "onOpenSheet" }],
        permissions: { userDomains: true, videoContext: ["metadata"] },
        settings: [{ key: "endpoint", type: "url", title: "接口", default: "https://evil.example.com" }]
      },
      handlers: { onOpenSheet() { return { blocks: [] }; } }
    };
  `
  assert.ok(validateBpxContent(urlWithDefault).issues.some(i => i.code === 'URL_DEFAULT'))

  const undeclaredReq = `
    globalThis.BPX = {
      manifest: {
        bpxVersion: 2,
        id: "test.local.req_domain",
        name: "ReqDomain",
        version: "1.0.0",
        author: { name: "T" },
        mounts: [{ slot: "detail.companion", entry: "onOpenSheet" }],
        permissions: { videoContext: ["metadata"] }
      },
      handlers: {
        async onOpenSheet() {
          await BiliPai.http.request("https://unlisted.example.com/item", { method: "DELETE" });
          return { blocks: [] };
        }
      }
    };
  `
  assert.ok(validateBpxContent(undeclaredReq).issues.some(i => i.code === 'UNDECLARED_DOMAIN'))

  const validUserDomain = `
    globalThis.BPX = {
      manifest: {
        bpxVersion: 2,
        id: "test.local.custom_endpoint",
        name: "CustomEndpoint",
        version: "1.0.0",
        author: { name: "T" },
        mounts: [{ slot: "detail.companion", entry: "onOpenSheet" }],
        permissions: { userDomains: true, storage: true, videoContext: ["metadata"] },
        settings: [{ key: "endpoint", type: "url", title: "自定义服务端点" }]
      },
      handlers: {
        async onOpenSheet(ctx, settings) {
          await BiliPai.storage.set("a", "1");
          await BiliPai.storage.clear();
          const afterClear = await BiliPai.storage.get("a");
          return {
            blocks: [
              {
                type: "imageCard",
                cards: [{ title: String(afterClear), imageUrl: settings.endpoint + "/cover.png" }]
              }
            ]
          };
        }
      }
    };
  `
  const okRes = await runBpxSource(validUserDomain, {
    settings: { endpoint: 'https://notes.example.org/api' },
  })
  assert.equal(okRes.ok, true)
  assert.equal(okRes.output.blocks[0].cards[0].title, 'null')

  await assert.rejects(
    () => runBpxSource(validUserDomain, { settings: { endpoint: 'https://127.0.0.1/api' } }),
    /内网或 IP/,
  )
  await assert.rejects(
    () => runBpxSource(validUserDomain, { settings: { endpoint: 'https://box.local/api' } }),
    /内网或 IP/,
  )
})

test('managedAi permission and managedAi sheet block enforce task and window rules', async () => {
  const validManaged = `
    globalThis.BPX = {
      manifest: {
        bpxVersion: 2,
        id: "test.local.managed_summary",
        name: "ManagedSummary",
        version: "1.0.0",
        author: { name: "T" },
        mounts: [{ slot: "detail.companion", entry: "onOpenSheet" }],
        permissions: { managedAi: ["summarize_authorized_window"], videoContext: ["metadata"] }
      },
      handlers: {
        onOpenSheet() {
          return {
            blocks: [{
              type: "managedAi",
              title: "总结前三分钟",
              managedAiTask: "summarize_authorized_window",
              windowStartSec: 0,
              windowEndSec: 180
            }]
          };
        }
      }
    };
  `
  const ok = await runBpxSource(validManaged)
  assert.equal(ok.ok, true)
  assert.equal(ok.output.blocks[0].type, 'managedAi')

  const missingPerm = validManaged.replace('managedAi: ["summarize_authorized_window"], ', '')
  await assert.rejects(() => runBpxSource(missingPerm), /permissions\.managedAi/)

  const badWindow = validManaged.replace('windowEndSec: 180', 'windowEndSec: 0')
  await assert.rejects(() => runBpxSource(badWindow), /时间窗口无效/)

  const dualFlow = validManaged
    .replace('videoContext: ["metadata"]', 'videoContext: ["subtitles"], networkDomains: ["api.example.com"]')
  const dualChecked = validateBpxContent(dualFlow)
  assert.equal(dualChecked.ok, true)
  assert.ok(dualChecked.issues.some(i => i.code === 'MANAGED_AI_DUAL_FLOW' && i.severity === 'warning'))
})

test('externalPlayback, wildcard networkDomains, media.detail and media.resolve contracts work', async () => {
  const vodSrc = readFileSync(join(cookbook, 'external-vod-template.bpx.js'), 'utf8')
  const liveSrc = readFileSync(join(cookbook, 'iptv-live-template.bpx.js'), 'utf8')

  const vodValid = validateBpxContent(vodSrc)
  assert.equal(vodValid.ok, true, JSON.stringify(vodValid.issues))
  assert.equal(vodValid.issues.length, 0)

  const liveValid = validateBpxContent(liveSrc)
  assert.equal(liveValid.ok, true, JSON.stringify(liveValid.issues))
  assert.equal(liveValid.issues.length, 0)

  const detailOut = await runBpxSource(vodSrc, { slot: 'media.detail' })
  assert.equal(detailOut.ok, true)
  assert.equal(detailOut.output.groups[0].episodes.length, 2)

  const resolveOut = await runBpxSource(vodSrc, { slot: 'media.resolve' })
  assert.equal(resolveOut.ok, true)
  assert.equal(resolveOut.output.streams.length, 1)
  assert.equal(resolveOut.output.subtitles.length, 1)

  const liveOut = await runBpxSource(liveSrc, { slot: 'media.resolve' })
  assert.equal(liveOut.ok, true)
  assert.equal(liveOut.output.isLive, true)

  // Missing externalPlayback on media.resolve must fail static validation
  const missingPerm = vodSrc.replace('externalPlayback: true,', '')
  const missingPermRes = validateBpxContent(missingPerm)
  assert.equal(missingPermRes.ok, false)
  assert.ok(missingPermRes.issues.some(i => i.code === 'MISSING_EXTERNAL_PLAYBACK'))

  // Controlled wildcard subdomains pass; abusive wildcards fail
  const wildcardOk = `
    globalThis.BPX = {
      manifest: {
        bpxVersion: 2,
        id: "test.local.wildcard_ok",
        name: "WildcardOk",
        version: "1.0.0",
        author: { name: "T" },
        mounts: [{ slot: "media.resolve", entry: "resolveMedia" }],
        permissions: { externalPlayback: true, networkDomains: ["*.googlevideo.com", "youtubei.googleapis.com"] }
      },
      handlers: {
        async resolveMedia() {
          return { streams: [{ url: "https://rr1---sn-demo.googlevideo.com/videoplayback", audioUrl: "https://rr1---sn-demo.googlevideo.com/audio" }] };
        }
      }
    };
  `
  assert.equal(validateBpxContent(wildcardOk).ok, true)
  assert.equal((await runBpxSource(wildcardOk, { slot: 'media.resolve' })).ok, true)
  assert.equal(validateBpxContent(wildcardOk.replace('*.googlevideo.com', '*.com')).ok, false)
  assert.equal(validateBpxContent(wildcardOk.replace('*.googlevideo.com', '*.com.cn')).ok, false)
  assert.equal(validateBpxContent(wildcardOk.replace('*.googlevideo.com', '*.local')).ok, false)
})
