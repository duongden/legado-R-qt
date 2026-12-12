<template>
  <section class="health" :aria-label="t('Kiểm tra nguồn')">
    <p>{{ t('Chỉ kiểm tra nguồn truyện chữ đã lưu. Không đổi nhóm, tắt nguồn hay thêm sách vào kệ.') }}</p>
    <form class="controls" @submit.prevent="start([...chosen])">
      <label>{{ t('Từ khóa thử') }} <input v-model.trim="keyword" maxlength="200" required /></label>
      <button type="submit" :disabled="busy || !keyword || !chosen.size">{{ t('Kiểm tra lựa chọn') }} ({{ chosen.size }}/5)</button>
      <button v-if="busy" type="button" :disabled="stop" @click="stop = true">{{ t('Dừng sau nguồn hiện tại') }}</button>
      <button type="button" :disabled="loading || busy" @click="loadSources">{{ t('Tải lại') }}</button>
    </form>
    <div class="controls">
      <label>{{ t('Lọc nguồn') }} <input v-model.trim="filter" type="search" /></label>
      <label>{{ t('Trạng thái') }}
        <select v-model="statusFilter">
          <option v-for="(label, key) in labels" :key="key" :value="key">{{ t(label) }}</option>
        </select>
      </label>
    </div>
    <p v-if="runningName" role="status">{{ t('Đang kiểm tra') }}: {{ runningName }}</p>
    <p v-if="error" role="alert">{{ t(error) }}</p>
    <p v-if="loading" role="status">{{ t('Đang tải') }}</p>
    <p v-else-if="!filtered.length">{{ t('Không có nguồn phù hợp.') }}</p>
    <ul class="sources">
      <li v-for="source in visible" :key="source.id">
        <div class="source-line">
        <input type="checkbox" :aria-label="source.name" :checked="chosen.has(source.id)"
          :disabled="busy || !source.enabled || (!chosen.has(source.id) && chosen.size >= 5)"
          @change="choose(source.id)" />
        <button type="button" class="source-row" :aria-expanded="openId === source.id" @click="openId = openId === source.id ? '' : source.id">
          <strong>{{ source.name }}</strong>
          <small>{{ [source.group, t(labels[sourceStatus(source)])].filter(Boolean).join(' · ') }}</small>
          <small v-if="reports[source.id]">{{ new Date(reports[source.id]!.checkedAt).toLocaleString() }} · {{ reports[source.id]!.elapsedMs }} ms</small>
        </button>
        <button type="button" :disabled="busy || !source.enabled || !keyword" @click="start([source.id], true)">{{ t('Kiểm tra') }}</button>
        </div>
        <article v-if="openId === source.id" class="result" :aria-label="source.name">
          <h3>{{ source.name }}</h3>
          <p v-if="!openReport">{{ t('Chưa có kết quả kiểm tra.') }}</p>
          <details v-for="step in openReport?.steps ?? []" :key="step.id" :open="step.status !== 'skipped'">
            <summary>{{ t(stageLabels[step.id]) }} · {{ t(stepLabels[step.status]) }}<span v-if="step.status !== 'skipped'"> · {{ step.elapsedMs }} ms</span></summary>
            <p v-if="step.reason">{{ t(reasons[step.reason] ?? reasons.sourceError!) }}</p>
            <p v-if="step.count !== undefined">{{ t('Số kết quả') }}: {{ step.count }}</p>
            <p v-if="step.missing?.length">{{ t('Trường thiếu') }}: {{ step.missing.map(field => t(fieldLabels[field])).join(', ') }}</p>
            <blockquote v-if="step.sample">{{ step.sample }}</blockquote>
          </details>
        </article>
      </li>
    </ul>
    <div v-if="filtered.length > pageSize" class="controls">
      <button :disabled="page === 1" type="button" @click="page--">{{ t('Trang trước') }}</button>
      <span>{{ page }} / {{ pageCount }}</span>
      <button :disabled="page === pageCount" type="button" @click="page++">{{ t('Trang sau') }}</button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { t } from '@/config/uiLanguage'
import { checkHealthSource, getHealthSources, healthStorageKey, type HealthSource, type HealthReport } from '@/api/sourceHealth'

const labels = { all: 'Tất cả', untested: 'Chưa kiểm tra', ok: 'Đạt', slow: 'Chậm', failed: 'Lỗi', disabled: 'Đã tắt' }
const stepLabels = { ok: 'Đạt', failed: 'Lỗi', skipped: 'Bỏ qua' }
const stageLabels = { search: 'Tìm kiếm', detail: 'Chi tiết', catalog: 'Mục lục', content: 'Nội dung' }
const fieldLabels = { title: 'Tên sách', author: 'Tác giả', intro: 'Giới thiệu', cover: 'Ảnh bìa' }
const reasons: Record<string, string> = {
  timeout: 'Nguồn phản hồi quá lâu.', sourceError: 'Không lấy được dữ liệu ở bước này.',
  noSearch: 'Nguồn này không có rule tìm kiếm.', noBooks: 'Không tìm được truyện với từ khóa thử.',
  noChapters: 'Nguồn không trả về mục lục.', noReadableChapter: 'Không có chương đọc được để thử.',
  noContentRule: 'Nguồn không có rule nội dung.', noContent: 'Chương thử không có văn bản.',
  unsupported: 'Chỉ hỗ trợ truyện chữ.', disabled: 'Nguồn đã tắt.',
  invalidInput: 'Từ khóa hoặc nguồn không hợp lệ.', unavailable: 'Không tải được dữ liệu kiểm tra nguồn.',
  busy: 'Máy chủ đang kiểm tra một nguồn khác.',
}
const sources = ref<HealthSource[]>([])
const reports = ref<Record<string, HealthReport>>({})
const chosen = ref(new Set<string>())
const keyword = ref('')
const filter = ref('')
const statusFilter = ref<keyof typeof labels>('all')
const busy = ref(false)
const loading = ref(false)
const stop = ref(false)
const runningName = ref('')
const error = ref('')
const openId = ref('')
const page = ref(1)
const pageSize = 30
let alive = true

function sourceStatus(source: HealthSource) {
  return !source.enabled ? 'disabled' : reports.value[source.id]?.status ?? 'untested'
}
const filtered = computed(() => {
  const term = filter.value.toLocaleLowerCase()
  return sources.value.filter(source => (statusFilter.value === 'all' || sourceStatus(source) === statusFilter.value)
    && `${source.name} ${source.group || ''}`.toLocaleLowerCase().includes(term))
})
const pageCount = computed(() => Math.max(1, Math.ceil(filtered.value.length / pageSize)))
const visible = computed(() => filtered.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const openReport = computed(() => reports.value[openId.value])
watch([filter, statusFilter], () => { page.value = 1 })
watch(pageCount, value => { page.value = Math.min(page.value, value) })

function choose(id: string) {
  if (chosen.value.has(id)) chosen.value.delete(id)
  else if (chosen.value.size < 5) chosen.value.add(id)
}
function persistReports() {
  try {
    const sanitized = Object.entries(reports.value).sort((a, b) => b[1].checkedAt - a[1].checkedAt).slice(0, 250)
      .map(([id, report]) => [id, { ...report, steps: report.steps.map(step => {
        const safe = { ...step }
        delete safe.sample
        return safe
      }) }])
    localStorage.setItem(healthStorageKey(), JSON.stringify(Object.fromEntries(sanitized)))
  } catch { /* Read history is optional when storage is unavailable. */ }
}
async function loadSources() {
  loading.value = true
  error.value = ''
  try {
    const result = await getHealthSources()
    if (!alive) return
    sources.value = result
    const enabled = new Set(result.filter(source => source.enabled).map(source => source.id))
    chosen.value = new Set([...chosen.value].filter(id => enabled.has(id)))
  } catch {
    if (alive) error.value = reasons.unavailable!
  } finally { if (alive) loading.value = false }
}
async function start(ids: string[], reveal = false) {
  if (busy.value || !keyword.value || !ids.length) return
  busy.value = true
  stop.value = false
  error.value = ''
  const query = keyword.value
  if (reveal) openId.value = ids[0]!
  const failures: string[] = []
  try {
    for (const id of ids.slice(0, 5)) {
      if (!alive || stop.value) break
      const source = sources.value.find(item => item.id === id && item.enabled)
      if (!source) continue
      runningName.value = source.name
      try {
        const report = await checkHealthSource(id, query)
        if (!alive) return
        reports.value[id] = report
        persistReports()
      } catch (e) {
        if (!alive) return
        const key = e instanceof Error ? e.message : ''
        failures.push(`${source.name}: ${t(reasons[key] ?? reasons.unavailable!)}`)
        error.value = failures.join(' · ')
      }
    }
  } finally {
    if (alive) {
      runningName.value = ''
      busy.value = false
    }
  }
}
onMounted(() => {
  try {
    const raw = JSON.parse(localStorage.getItem(healthStorageKey()) || '{}')
    for (const [id, value] of Object.entries(raw)) {
      const report = value as HealthReport
      if (/^[a-f0-9]{24}$/.test(id) && report && Number.isFinite(report.checkedAt) && Array.isArray(report.steps)
        && ['ok', 'slow', 'failed'].includes(report.status)) reports.value[id] = report
    }
  } catch { /* First visit or invalid history. */ }
  void loadSources()
})
onUnmounted(() => { alive = false })
</script>
<style scoped>
.health { padding: 8px 2px 20px; max-height: calc(100dvh - 191px); overflow: auto; overflow-wrap: anywhere; }
.controls { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; margin: 8px 0; }
button, input, select { font: inherit; background: var(--surface); color: var(--ink); border: var(--border-ui); border-radius: var(--radius-control); padding: 5px 8px; max-width: 100%; }
input[type=checkbox] { flex: none; }
button:disabled { opacity: .55; }
.sources { padding: 0; margin: 12px 0; list-style: none; }
.sources li { border-bottom: 1px solid var(--line); padding: 6px 0; }
.source-line { display: flex; gap: 8px; align-items: center; }
.result { padding: 4px 8px; }
.source-row { flex: 1; min-width: 0; text-align: left; }
.source-row small { display: block; }
.source-row[aria-expanded=true] { background: var(--accent-soft); }
.result details { border-bottom: 1px solid var(--line); padding: 6px 0; }
.result blockquote { margin: 8px 0; padding: 6px 8px; background: var(--surface); }
@media (max-width: 900px) { .health { max-height: none; } }
</style>
