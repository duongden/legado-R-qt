export function literalHits(text: string, input: string, limit?: number): [number, number][]
export type DebugStage = 'search' | 'detail' | 'catalog' | 'content'
export type DebugStatus = 'running' | 'done' | 'skipped'
export const debugStages: readonly DebugStage[]
export function debugEvent(line: string): { stage: DebugStage; status: DebugStatus } | null
export function readBookmark(raw: string | null): { index: number; title: string } | null
