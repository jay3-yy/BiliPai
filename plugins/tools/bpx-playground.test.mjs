import test from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { inflateRawSync } from 'node:zlib'
import { encodeBpxOfflineUri, validateBpxSource } from '../../docs-site/.vitepress/theme/bpxValidator.ts'
import { validateBpxContent } from './validate-bpx.mjs'

const dir = new URL('../bpx-cookbook/', import.meta.url)
for (const file of readdirSync(dir).filter(name => name.includes('.bpx.'))) {
  test('web and CLI accept ' + file, async () => {
    const source = readFileSync(new URL(file, dir), 'utf8')
    const web = validateBpxSource(source)
    const cli = validateBpxContent(source)
    assert.equal(cli.ok, true)
    assert.equal(web.minAppVersionCode, cli.minAppVersionCode)
    assert.deepEqual(web.manifest, cli.manifest)
    const link = await encodeBpxOfflineUri(source, web.format)
    const params = new URL(link.uri).searchParams
    const bytes = Buffer.from(params.get('payload'), 'base64url')
    const decoded = params.get('c') === 'deflate' ? inflateRawSync(bytes) : bytes
    assert.equal(decoded.toString(), source.trim())
    assert.deepEqual(web.issues.map(i => i.code), cli.issues.map(i => i.code))
  })
}

test('invalid input gives matching web and CLI diagnostics without running handlers', () => {
  const invalid = ['{', '', 'throw Error("not executed")', '{"mounts":[null]}',
    '{"bpxVersion":3,"permissions":{"events":"installed"}}']
  for (const source of invalid) {
    const web = validateBpxSource(source)
    const cli = validateBpxContent(source)
    assert.ok(web.issues.some(i => i.severity === 'error'))
    assert.deepEqual(web.issues.map(i => i.code), cli.issues.map(i => i.code))
  }
})
