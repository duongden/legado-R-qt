// Literal Unicode search: offsets are UTF-16 indices suitable for DOM Range.
export function literalHits(text, input, limit = 500) {
  const query = input.trim()
  if (!query || limit <= 0) return []
  const pattern = new RegExp(query.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'), 'giu')
  const result = []
  for (const match of text.matchAll(pattern)) {
    result.push([match.index, match.index + match[0].length])
    if (result.length >= limit) break
  }
  return result
}

export const debugStages = ['search', 'detail', 'catalog', 'content']

export function debugEvent(line) {
  line = line.replace(/^\[\d{2}:\d{2}\.\d{3}\]\s*/, '')
  const match = /^\s*(︾开始解析|︽)(搜索|详情|目录|正文)页(?:解析完成)?\s*$/.exec(line)
  if (match) return { stage: debugStages[['搜索', '详情', '目录', '正文'].indexOf(match[2])], status: match[1] === '︽' ? 'done' : 'running' }
  if (/^\s*≡已获取目录链接,跳过详情页/.test(line)) return { stage: 'detail', status: 'skipped' }
  if (/^\s*≡文件类书源跳过解析目录/.test(line)) return { stage: 'catalog', status: 'skipped' }
  return null
}

export function readBookmark(raw) {
  try {
    const value = JSON.parse(raw ?? 'null')
    return Number.isSafeInteger(value?.index) && value.index >= 0 &&
      typeof value.title === 'string' && value.title.length <= 512 ? value : null
  } catch { return null }
}
