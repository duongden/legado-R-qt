import test from 'node:test'
import assert from 'node:assert/strict'
import { literalHits, debugEvent, readBookmark } from '../src/utils/readerTools.mjs'

test('literal, case-insensitive searches preserve Unicode offsets', () => {
  assert.deepEqual(literalHits('🌙 Ánh trăng và ánh trăng', ' ÁNH '), [[3, 6], [16, 19]])
  assert.deepEqual(literalHits('x .+ .+', '.+', 1), [[2, 4]])
  assert.deepEqual(literalHits('hello', ' '), [])
})
test('maps real debugger markers, including skipped detail', () => {
  assert.deepEqual(debugEvent('︾开始解析搜索页'), { stage: 'search', status: 'running' })
  assert.deepEqual(debugEvent('︽正文页解析完成'), { stage: 'content', status: 'done' })
  assert.deepEqual(debugEvent('≡已获取目录链接,跳过详情页'), { stage: 'detail', status: 'skipped' })
  assert.equal(debugEvent('normal log includes 目录'), null)
})
test('rejects invalid bookmarks and accepts chapter zero', () => {
  assert.deepEqual(readBookmark('{"index":0,"title":"Mở đầu"}'), { index: 0, title: 'Mở đầu' })
  for (const invalid of [null, '{', '{"index":-1,"title":"x"}', '{"index":2}']) assert.equal(readBookmark(invalid), null)
})
