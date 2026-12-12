<template>
  <section class="multi-search" :aria-label="t('Tìm nhiều nguồn')">
    <form class="multi-search-form" @submit.prevent="search">
      <label>{{ t('Tên truyện hoặc tác giả…') }}
        <input v-model="input" type="search" maxlength="200" :placeholder="t('Tên truyện hoặc tác giả…')" />
      </label>
      <button type="submit" :disabled="!input.trim() || !sources.length">{{ t('Tìm truyện') }}</button>
      <button v-if="running" type="button" @click="stop">{{ t('Dừng tìm') }}</button>
    </form>
    <p class="muted">{{ t('Có {count} nguồn hỗ trợ tìm. Mỗi lượt thử tối đa {max} nguồn, lấy {limit} kết quả đầu mỗi nguồn.', { count: sources.length, max: MULTI_MAX_SOURCES, limit: MULTI_PAGE_LIMIT }) }}</p>
    <p v-if="sources.length > MULTI_MAX_SOURCES" class="muted">{{ t('Dùng ô Lọc nguồn để thu hẹp danh sách trước khi tìm.') }}</p>
    <p v-if="!sources.length" class="empty-state">{{ t('Không có nguồn hỗ trợ tìm theo bộ lọc này.') }}</p>
    <template v-if="attempt">
      <h2>{{ t('Kết quả cho') }} “{{ attempt }}”</h2>
      <p role="status">{{ t('Đã phản hồi {done}/{total} nguồn · Lỗi {failed}', { done: results.length, total, failed: failures.length }) }}
        <span v-if="stopped"> · {{ t('Đã dừng tìm') }}</span>
      </p>
      <details v-if="failures.length" class="multi-search-errors">
        <summary>{{ t('Xem lỗi theo nguồn') }}</summary>
        <ul><li v-for="row in failures" :key="row.source.id"><strong>{{ row.source.name }}:</strong> {{ describeError(row.error) }}</li></ul>
      </details>
      <p v-if="!running && !stopped && !groups.length" class="empty-state">
        {{ failures.length === total ? t('Không tải được kết quả từ các nguồn đã chọn.') : t('Chưa tìm thấy truyện trong các nguồn phản hồi thành công.') }}
      </p>
      <div v-if="groups.length" class="discovery-grid" :data-layout="libraryLayout">
        <article v-for="group in groups" :key="group.key" class="discovery-book multi-search-book">
          <div class="book-description">
            <h3>{{ group.name }}</h3>
            <p class="muted">{{ group.author || t('Chưa rõ tác giả') }}</p>
            <ul class="multi-search-variants">
              <li v-for="variant in group.variants" :key="variant.source.id + ':' + variant.book.id">
                <router-link :to="{ name:'discoveryBook', params:{ id:variant.book.id } }"
                  :aria-label="`${t('Xem')} ${group.name} · ${variant.source.name}`">
                  {{ variant.source.name }}<span v-if="variant.book.reader"> · {{ t('Đã có trong tủ sách') }}</span>
                </router-link>
              </li>
            </ul>
          </div>
        </article>
      </div>
    </template>
  </section>
</template>

<script lang="ts">
import type { SourceResult } from '@/utils/multiSourceSearch.mjs'
// Avoid persisting session-scoped book IDs in browser storage.
let lastSearch: { server: string; timestamp: number; query: string; total: number; rows: SourceResult[]; stopped: boolean } | undefined
</script>

<script setup lang="ts">
import { computed, onUnmounted, ref, shallowRef } from 'vue'
import { getExploreBooks, type ExploreSource } from '@/api/discovery'
import { libraryLayout } from '@/config/libraryLayout'
import { t } from '@/config/uiLanguage'
import { groupSourceBooks, runSourceSearch, MULTI_MAX_SOURCES, MULTI_PAGE_LIMIT } from '@/utils/multiSourceSearch.mjs'

const props = defineProps<{ sources: ExploreSource[]; server: string }>()
const recent = lastSearch?.server === props.server && Date.now() - lastSearch.timestamp < 300_000 ? lastSearch : undefined
const input = ref(recent?.query ?? '')
const attempt = ref(recent?.query ?? '')
const total = ref(recent?.total ?? 0)
const running = ref(false)
const stopped = ref(recent?.stopped ?? false)
const results = shallowRef<SourceResult[]>(recent?.rows ?? [])
let timestamp = recent?.timestamp ?? 0
const failures = computed(() => results.value.filter(row => !row.books))
const groups = computed(() => groupSourceBooks(results.value))
let controller: AbortController | undefined

function stop() {
  if (!controller) return
  controller.abort()
  controller = undefined
  running.value = false
  stopped.value = true
}
async function search() {
  const query = input.value.trim()
  if (!query || !props.sources.length) return
  stop()
  const chosen = props.sources.slice(0, MULTI_MAX_SOURCES)
  const active = new AbortController()
  controller = active
  timestamp = Date.now()
  attempt.value = query
  total.value = chosen.length
  running.value = true
  stopped.value = false
  results.value = []
  try {
    await runSourceSearch(chosen, active.signal, async (source, signal) => {
      const result = await getExploreBooks({ sourceId:source.id, query, page:1, limit:MULTI_PAGE_LIMIT }, signal)
      return result.books
    }, row => {
      if (controller === active) results.value = [...results.value, row]
    })
  } finally {
    if (controller === active) {
      controller = undefined
      running.value = false
    }
  }
}
const describeError = (error: unknown) => {
  if (error instanceof Error && error.name !== 'AxiosError') return error.message
  if (typeof error === 'object' && error && 'code' in error &&
      (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT')) return t('Nguồn phản hồi quá lâu.')
  return t('Không kết nối được để lấy kết quả.')
}
onUnmounted(() => {
  if (attempt.value && Date.now() - timestamp < 300_000)
    lastSearch = { server:props.server, timestamp, query:attempt.value, total:total.value, rows:results.value, stopped:stopped.value || running.value }
  controller?.abort()
  controller = undefined
})
</script>

<style scoped>
.multi-search { margin-top:20px; }
.multi-search-form { display:flex; align-items:end; flex-wrap:wrap; gap:10px; }
.multi-search-form label { display:grid; gap:6px; flex:1 1 220px; }
.multi-search-form input { min-height:42px; width:100%; padding:9px 12px; border:var(--border-ui); border-radius:var(--radius-control); background:var(--page); color:var(--ink); }
.multi-search-errors { margin-bottom:16px; overflow-wrap:anywhere; }
.multi-search-book { align-items:stretch; }
.multi-search-variants { list-style:none; padding:0; margin:0; display:grid; gap:4px; }
.multi-search-variants a { display:inline-flex; align-items:center; min-height:40px; padding:4px 0; line-height:1.4; }
</style>
