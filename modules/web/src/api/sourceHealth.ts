import ajax from './axios'
import type { LeagdoApiResponse } from './api'

export type HealthStageId = 'search' | 'detail' | 'catalog' | 'content'
export type HealthResult = 'ok' | 'slow' | 'failed'
export interface HealthSource { id: string; name: string; group?: string; enabled: boolean }
export interface HealthStep {
  id: HealthStageId
  status: 'ok' | 'failed' | 'skipped'
  elapsedMs: number
  reason?: string
  count?: number
  sample?: string
  missing?: Array<'title' | 'author' | 'intro' | 'cover'>
}
export interface HealthReport { checkedAt: number; elapsedMs: number; status: HealthResult; steps: HealthStep[] }

export async function getHealthSources() {
  const { data } = await ajax.get<LeagdoApiResponse<HealthSource[]>>('getSourceHealthSources')
  if (!data.isSuccess || !Array.isArray(data.data)) throw new Error('unavailable')
  return data.data
}
export async function checkHealthSource(id: string, keyword: string) {
  const { data } = await ajax.post<LeagdoApiResponse<HealthReport>>('checkSourceHealth', { id, keyword }, { timeout: 55_000 })
  if (!data.isSuccess || !Array.isArray(data.data?.steps)) throw new Error(data.errorMsg || 'unavailable')
  return data.data
}

export function healthStorageKey() {
  return 'legado_source_health_v1:' + new URL(ajax.defaults.baseURL || location.origin, location.origin).href
}
