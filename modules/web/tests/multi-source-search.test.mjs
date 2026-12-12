import test from 'node:test'
import assert from 'node:assert/strict'
import { groupSourceBooks, runSourceSearch, MULTI_MAX_SOURCES } from '../src/utils/multiSourceSearch.mjs'

test('groups only equal normalized names, known authors and types, retaining original source IDs', () => {
  const item = (id,name,author,type=8) => ({ id,name,author,type })
  const group = groupSourceBooks([
    {source:{id:'a'}, books:[item('1',' Ánh  Trăng ','A'),item('2','Không rõ',''),item('3','Ánh Trăng','A',64)]},
    {source:{id:'b'}, books:[item('4','ÁNH TRĂNG','a'),item('5','Không rõ',''),item('6','Ánh Trăng','B')]},
  ])
  assert.equal(group.length,5)
  assert.deepEqual(group[0].variants.map(({source,book})=>[source.id,book.id]),[['a','1'],['b','4']])
})

test('bounds parallelism and total sources while retaining successes and errors', async () => {
  const sources = Array.from({length:25},(_,id)=>({id}))
  let active = 0, peak = 0
  const done = []
  await runSourceSearch(sources,new AbortController().signal,async ({id}) => {
    peak = Math.max(peak,++active)
    await new Promise(resolve=>setImmediate(resolve))
    --active
    if (id === 1) throw Error('source failure')
    return [{id}]
  }, result=>done.push(result))
  assert.equal(peak,3)
  assert.equal(done.length,MULTI_MAX_SOURCES)
  assert.equal(done.find(r=>r.source.id===1).error.message,'source failure')
})

test('cancellation retains finished results and ignores late completions', async () => {
  const control = new AbortController()
  const starts = [], done = []
  await runSourceSearch([0,1,2,3,4].map(id=>({id})),control.signal,async ({id}) => {
    starts.push(id)
    await new Promise(resolve=>setImmediate(resolve))
    return [{id}]
  }, result=>{ done.push(result); control.abort() })
  assert.deepEqual(starts,[0,1,2])
  assert.deepEqual(done.map(r=>r.source.id),[0])
})
