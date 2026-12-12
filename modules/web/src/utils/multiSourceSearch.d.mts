import type { ExploreBook, ExploreSource } from '@/api/discovery'
export const MULTI_MAX_SOURCES: number
export const MULTI_PAGE_LIMIT: number
export const MULTI_CONCURRENCY: number
export type SourceResult = { source: ExploreSource; books: ExploreBook[]; error?: never } | { source: ExploreSource; books?: never; error: unknown }
export function runSourceSearch(
  sources: readonly ExploreSource[], signal: AbortSignal,
  load: (source: ExploreSource, signal: AbortSignal) => Promise<ExploreBook[]>,
  onResult: (result: SourceResult) => void
): Promise<void>
export function groupSourceBooks(results: readonly SourceResult[]): {
  key: string; name: string; author?: string; variants: { source: ExploreSource; book: ExploreBook }[]
}[]
