export const MULTI_MAX_SOURCES = 15
export const MULTI_PAGE_LIMIT = 20
export const MULTI_CONCURRENCY = 3

// Start another source only when a slot is free. Cancellation stops scheduling;
// callers also pass the same signal to the in-flight HTTP requests.
export async function runSourceSearch(sources, signal, load, onResult) {
  const list = sources.slice(0, MULTI_MAX_SOURCES)
  let cursor = 0
  async function worker() {
    while (!signal.aborted && cursor < list.length) {
      const source = list[cursor++]
      let result
      try {
        const books = await load(source, signal)
        result = { source, books }
      } catch (error) {
        result = { source, error }
      }
      if (!signal.aborted) onResult(result)
    }
  }
  await Promise.all(Array.from({length:Math.min(MULTI_CONCURRENCY, list.length)}, worker))
}

const normalize = value => value.normalize('NFC').trim().replace(/\s+/gu, ' ').toLowerCase()

// Borrow the grouping idea, not state/IDs: each variant stays independently
// addressable, and a missing author is never incorrectly merged.
export function groupSourceBooks(results) {
  const groups = new Map()
  for (const { source, books } of results) {
    if (!books) continue
    for (const book of books) {
      const name = normalize(book.name)
      const author = normalize(book.author || '')
      const key = name && author ? JSON.stringify([book.type, name, author]) : JSON.stringify([source.id, book.id])
      if (!groups.has(key)) groups.set(key, { key, name: book.name, author: book.author, variants: [] })
      const group = groups.get(key)
      if (!group.variants.some(variant => variant.source.id === source.id && variant.book.id === book.id))
        group.variants.push({ source, book })
    }
  }
  return [...groups.values()]
}
