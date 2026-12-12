<template>
  <el-input
    v-if="isBookSource"
    id="debug-key"
    v-model="searchKey"
    :placeholder="t('Tìm tên sách, tác giả')"
    :prefix-icon="Search"
    @keydown.enter="startDebug"
  />
  <div v-if="isBookSource" class="debug-stages" :aria-label="t('Các bước kiểm tra nguồn')">
    <button v-for="stage in debugStages" :key="stage" type="button"
      :aria-pressed="selected === stage" @click="selected = selected === stage ? null : stage">
      {{ t(stageNames[stage]) }} · {{ t(statusNames[status[stage] || 'idle']) }}
      <span v-if="elapsed[stage] !== undefined"> ({{ elapsed[stage] }} ms)</span>
    </button>
  </div>
  <p v-if="selected"><button type="button" @click="selected = null">{{ t('Xem toàn bộ log') }}</button></p>
  <p v-if="failure" role="alert">{{ failure }}</p>
  <el-input id="debug-text" :model-value="visibleLog" type="textarea" readonly :rows="25"
    :placeholder="t('Kết quả gỡ lỗi hiển thị tại đây')" />
</template>

<script setup lang="ts">
import { t } from '@/config/uiLanguage'
import API from '@api'
import { Search } from '@element-plus/icons-vue'
import { debugStages, debugEvent, type DebugStage } from '@/utils/readerTools.mjs'

const store = useSourceStore()
const searchKey = ref('')
const status = ref<Partial<Record<DebugStage, 'running' | 'done' | 'skipped' | 'failed'>>>({})
const elapsed = ref<Partial<Record<DebugStage, number>>>({})
const selected = ref<DebugStage | null>(null)
const lines = ref<{ text: string; stage: DebugStage | null }[]>([])
const visibleLog = computed(() => lines.value.filter(line => !selected.value || line.stage === selected.value).map(line => line.text).join('\n'))
const failure = ref('')
const stageNames = { search: 'Tìm kiếm', detail: 'Chi tiết', catalog: 'Mục lục', content: 'Nội dung' }
const statusNames = { idle: 'Chưa chạy', running: 'Đang chạy', done: 'Hoàn tất', skipped: 'Bỏ qua', failed: 'Chưa hoàn tất' }
let active: DebugStage | null = null
let timer = 0
let running = false
let alive = true
let socket: WebSocket | undefined
const isBookSource = computed(() => store.bookMode)

function appendDebugMsg(message: string) {
  for (const text of message.split('\n')) {
    const event = isBookSource.value ? debugEvent(text) : null
    if (event) {
      if (event.status === 'running') { active = event.stage; timer = performance.now() }
      if (event.status === 'done' && active === event.stage) elapsed.value[event.stage] = Math.round(performance.now() - timer)
      status.value[event.stage] = event.status
    }
    lines.value.push({ text, stage: event?.stage ?? active })
    if (event?.status === 'done' && active === event.stage) active = null
  }
  if (lines.value.length > 3000) lines.value.splice(0, lines.value.length - 3000)
}

function finishDebug() {
  if (!alive) return
  if (active) {
    elapsed.value[active] = Math.round(performance.now() - timer)
    status.value[active] = 'failed'
    failure.value = t('Bước chưa hoàn tất. Xem log để biết chi tiết.')
  }
  running = false
  active = null
  store.debugFinish()
}

async function startDebug() {
  if (running) return
  running = true
  lines.value = []
  status.value = {}
  elapsed.value = {}
  selected.value = null
  failure.value = ''
  try {
    const { currentSource, currentSourceUrl, bookMode } = store
    const key = searchKey.value || store.searchKey
    if (!currentSourceUrl?.trim()) throw new Error(t('Hãy chọn nguồn hoặc nhập URL nguồn trước khi gỡ lỗi'))
    const { data } = await API.saveSource(currentSource, bookMode)
    if (!data.isSuccess) throw new Error(data.errorMsg || t('Không lưu được nguồn'))
    if (alive && bookMode === store.bookMode) socket = API.debug(currentSourceUrl, key, appendDebugMsg, finishDebug, bookMode)
  } catch (error) {
    if (!alive) return
    failure.value = error instanceof Error ? error.message : String(error)
    finishDebug()
  }
}
watch(() => store.isDebuging, value => { if (value) void startDebug() })
onUnmounted(() => {
  alive = false
  if (socket && socket.readyState < WebSocket.CLOSING) socket.close()
  if (running) store.debugFinish()
})
</script>

<style scoped>
.debug-stages { display:flex; gap:6px; flex-wrap:wrap; padding:8px 0; }
button { font:inherit; color:var(--ink); background:var(--surface); border:var(--border-ui); border-radius:var(--radius-control); padding:6px; }
button[aria-pressed=true] { background:var(--accent-soft); }
:deep(#debug-text) { height:calc(100dvh - 330px); min-height:190px; }
</style>
