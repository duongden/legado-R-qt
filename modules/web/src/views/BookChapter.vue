<template>
  <div
    class="chapter-wrapper"
    :style="bodyTheme"
    :class="{ night: isNight, day: !isNight, 'with-catalog': dockedCatalogVisible }"
    @click="showToolBar = !showToolBar"
  >
    <button
      v-if="miniInterface"
      type="button"
      class="toolbar-toggle"
      :style="bodyTheme"
      :aria-expanded="showToolBar"
      aria-controls="reader-tools"
      @click.stop="showToolBar = !showToolBar"
    >{{ showToolBar ? t('Ẩn công cụ') : t('Công cụ đọc') }}</button>
    <div id="reader-tools" class="tool-bar" :style="leftBarTheme" @click.stop @keydown.stop @keyup.stop>
      <div class="tools">
        <button
          v-if="desktopCatalog"
          ref="desktopCatalogButton"
          type="button"
          class="tool-icon"
          :aria-expanded="dockedCatalogVisible"
          aria-controls="reader-catalog"
          @click="desktopCatalogOpen = !desktopCatalogOpen"
        >
          <div class="iconfont" aria-hidden="true">&#58905;</div>
          <div class="icon-text">{{ t("Mục lục") }}</div>
        </button>
        <el-popover
          :placement="miniInterface ? 'bottom' : 'right'"
          :width="popupWidth"
          trigger="click"
          :show-arrow="false"
          v-model:visible="readSettingsVisible"
          popper-class="pop-setting"
        >
          <read-settings v-if="!discoveryId || readSettingsVisible" class="popup" @click.stop @keydown.stop @keyup.stop />
          <template #reference>
            <button type="button" class="tool-icon" :disabled="noPoint" :class="{ 'no-point': noPoint }">
              <div class="iconfont" aria-hidden="true">&#58971;</div>
              <div class="icon-text">{{ t("Cài đặt") }}</div>
            </button>
          </template>
        </el-popover>
        <button v-if="!isRelay && !discoveryId" type="button" class="tool-icon" @click="router.push({ name: 'downloads', query: { bookUrl: store.readingBook.bookUrl } })"><div class="iconfont" aria-hidden="true">↓</div><div class="icon-text">{{ t('Tải / Xuất') }}</div></button>
        <button type="button" class="tool-icon" :aria-expanded="readerToolsOpen" @click="readerToolsOpen = !readerToolsOpen">
          <div aria-hidden="true">⌕</div><div class="icon-text">{{ t('Tìm trong chương') }}</div>
        </button>
        <button type="button" class="tool-icon" @click="leaveReader">
          <div class="iconfont" aria-hidden="true">&#58892;</div>
          <div class="icon-text">{{ t(discoveryId ? "Chi tiết" : "Tủ sách") }}</div>
        </button>
        <button type="button" class="tool-icon" :disabled="noPoint" :class="{ 'no-point': noPoint }" @click="toTop">
          <div class="iconfont" aria-hidden="true">&#58914;</div>
          <div class="icon-text">{{ t("Đầu trang") }}</div>
        </button>
        <button type="button"
          class="tool-icon"
          :disabled="noPoint" :class="{ 'no-point': noPoint }"
          @click="toBottom"
        >
          <div class="iconfont" aria-hidden="true">&#58915;</div>
          <div class="icon-text">{{ t("Cuối trang") }}</div>
        </button>
      </div>
    </div>
    <div class="read-bar" :style="rightBarTheme" @click.stop @keydown.stop @keyup.stop>
      <div class="tools">
        <button type="button"
          class="tool-icon"
          :disabled="noPoint" :class="{ 'no-point': noPoint }"
          :aria-label="t('Chương trước')"
          @click="toPreChapter"
        >
          <div class="iconfont" aria-hidden="true">&#58920;</div>
          <span v-if="miniInterface">{{ t("Chương trước") }}</span>
        </button>
        <button
          v-if="!desktopCatalog"
          ref="mobileCatalogButton"
          type="button"
          class="tool-icon catalog-trigger"
          aria-haspopup="dialog"
          :aria-expanded="mobileCatalogOpen"
          @click="mobileCatalogOpen = true"
        >
          <span class="iconfont" aria-hidden="true">&#58905;</span>
          <span v-if="miniInterface">{{ t("Mục lục") }}</span>
          <span v-else class="visually-hidden">{{ t("Mục lục") }}</span>
        </button>
        <button type="button"
          class="tool-icon"
          :disabled="noPoint" :class="{ 'no-point': noPoint }"
          :aria-label="t('Chương sau')"
          @click="toNextChapter"
        >
          <span v-if="miniInterface">{{ t("Chương sau") }}</span>
          <div class="iconfont" aria-hidden="true">&#58913;</div>
        </button>
      </div>
    </div>
    <aside
      v-if="dockedCatalogVisible"
      id="reader-catalog"
      class="reader-catalog-dock"
      :aria-label="t('Mục lục')"
      @click.stop
      @keydown.esc.stop="closeDesktopCatalog"
    >
      <PopCatalog
        :catalog="catalog" :visible="dockedCatalogVisible" :current-chapter-index="chapterIndex"
        @getContent="selectCatalogChapter" @close="closeDesktopCatalog"
      />
    </aside>
    <el-drawer
      v-if="!desktopCatalog"
      v-model="mobileCatalogOpen"
      :title="t('Mục lục')"
      :with-header="false"
      direction="btt"
      size="min(72dvh, 620px)"
      append-to-body
      destroy-on-close
      class="reader-catalog-sheet"
      @closed="mobileCatalogButton?.focus({ preventScroll: true })"
    >
      <PopCatalog
        :catalog="catalog" :visible="mobileCatalogOpen" :current-chapter-index="chapterIndex"
        @getContent="selectCatalogChapter" @close="mobileCatalogOpen = false"
        @click.stop
      />
    </el-drawer>
    <button v-if="!isRelay && !discoveryId" class="progress-sync-status" type="button"
      :data-status="store.progressSyncStatus" @click.stop="refreshProgress"
      aria-live="polite">{{ syncStatusText }}</button>
    <div class="chapter-bar"></div>
    <div class="chapter" ref="content" :style="chapterTheme">
      <div class="content">
        <div class="top-bar" ref="top"></div>
        <section v-if="readerToolsOpen" class="reader-tools-panel" :aria-label="t('Tìm trong chương')" @click.stop>
          <label>{{ t('Tìm trong chương') }} <input v-model="readerQuery" type="search" @keydown.enter.prevent="moveReaderHit(1)" /></label>
          <span v-if="readerQuery.trim()" role="status">{{ readerHits.length ? (readerHitIndex + 1) + ' / ' + readerHits.length : t('Không tìm thấy') }}</span>
          <button type="button" :disabled="!readerHits.length" :aria-label="t('Kết quả trước')" @click="moveReaderHit(-1)">↑</button>
          <button type="button" :disabled="!readerHits.length" :aria-label="t('Kết quả sau')" @click="moveReaderHit(1)">↓</button>
          <template v-if="bookmarkKey">
            <button type="button" :disabled="!catalog[chapterIndex]" @click="bookmarkCurrentChapter">{{ t('Đánh dấu chương') }}</button>
            <button v-if="bookmark" type="button" @click="openBookmark">{{ t('Đến dấu trang') }}: {{ bookmark.title }}</button>
            <button v-if="bookmark" type="button" @click="writeBookmark(null)">{{ t('Xóa dấu trang') }}</button>
          </template>
        </section>
        <div ref="leadingEdge" class="chapter-edge" aria-hidden="true"></div>
        <div
          v-for="data in chapterData"
          :key="data.index"
          :data-reader-chapter="data.index"
          :chapterIndex="data.index"
          ref="chapter"
        >
          <chapter-content
            ref="chapterRef"
            :chapterIndex="data.index"
            :contents="data.content"
            :plain-text="!!discoveryId"
            :title="data.title"
            :spacing="store.config.spacing"
            :fontSize="fontSize"
            :fontFamily="fontFamily"
            @readedLengthChange="onReadedLengthChange"
            v-if="showContent"
          />
        </div>
        <div v-if="previewError" class="preview-error" @click.stop>
          <p role="alert">{{ previewError }}</p>
          <button type="button" class="tool-icon" @click="retryPreview">{{ t('Thử lại') }}</button>
        </div>
        <div ref="trailingEdge" class="chapter-edge" aria-hidden="true"></div>
        <div class="bottom-bar" ref="bottom"></div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { t } from '@/config/uiLanguage'
import { getExploreChapterList, getExploreBookContent } from '@/api/discovery'
import { literalHits, readBookmark } from '@/utils/readerTools.mjs'
import type { BookChapter } from '@/book'

const { discoveryId } = defineProps<{ discoveryId?: string }>()
import { translationEpoch } from '@/api/translation'
let translationViewAlive = true
const translationViewEpoch = translationEpoch.value
import jump from '@/plugins/jump'
import settings from '@/config/themeConfig'
import API from '@api'
import { useLoading } from '@/hooks/loading'
import { useDebounceFn } from '@vueuse/shared'
import { getRelayBootstrap } from '@/api/relay'
const isRelay = !!getRelayBootstrap()
import { resolvedTheme } from '@/config/appearance'
import { preloadChapters, cancelTransfer, downloadSettings } from '@/api/bookTransfer'
import { isNullOrBlank } from '@/utils/utils'

const content = ref<HTMLElement>()
// loading spinner
const { isLoading, loadingWrapper, showLoading, closeLoading } = useLoading(content, t('Đang tải thông tin'))
const store = useBookStore()

const {
  readSettingsVisible,
  miniInterface,
  theme,
  isNight,
} = storeToRefs(store)

// Discovery uses the same reader and preferences, but never enters the shelf store's
// book/session/progress lifecycle. The opaque chapter id stays in this local catalog.
const previewCatalog = ref<BookChapter[]>([])
const previewIndex = ref(0)
const previewVisible = ref(false)
const previewError = ref('')
const catalog = computed(() => discoveryId ? previewCatalog.value : store.catalog)
const showContent = computed(() => discoveryId ? previewVisible.value : store.showContent)
function setShowContent(visible: boolean) {
  if (discoveryId) previewVisible.value = visible
  else store.setShowContent(visible)
}

const chapterPos = computed({
  get: () => store.readingBook.chapterPos,
  set: value => (store.readingBook.chapterPos = value),
})
const chapterIndex = computed({
  get: () => discoveryId ? previewIndex.value : store.readingBook.chapterIndex,
  set: value => {
    if (discoveryId) previewIndex.value = value
    else store.readingBook.chapterIndex = value
  },
})
const isSeachBook = computed({
  get: () => store.readingBook.isSeachBook,
  set: value => (store.readingBook.isSeachBook = value),
})

// 当前阅读书籍readingBook持久化
watch(
  () => store.readingBook,
  book => {
    if (discoveryId) return
    // 保存localStorage
    // localStorage.setItem(book.bookUrl, JSON.stringify(book));
    // Đọc gần đây
    localStorage.setItem('readingRecent', JSON.stringify(book))
    //保存 sessionStorage
    sessionStorage.setItem('chapterIndex', book.chapterIndex.toString())
    sessionStorage.setItem('chapterPos', book.chapterPos.toString())
  },
  { deep: 1 },
)

const infiniteLoading = computed(() => resolvedTheme.value !== 'eink' && store.config.infiniteLoading)
let scrollObserver: IntersectionObserver | undefined
const restoringPosition = ref(true)
const leadingEdge = ref<HTMLElement>()
const trailingEdge = ref<HTMLElement>()
function observeChapterEdges() {
  scrollObserver?.disconnect()
  if (!infiniteLoading.value) {
    cancelAdjacentRequests()
    return
  }
  if (!showContent.value || restoringPosition.value) return
  if (leadingEdge.value) scrollObserver?.observe(leadingEdge.value)
  if (trailingEdge.value) scrollObserver?.observe(trailingEdge.value)
}
watch([infiniteLoading, showContent, restoringPosition], observeChapterEdges, { flush: 'post' })

// 字体
const fontFamily = computed(() => {
  if (store.config.font >= 0) {
    return settings.fonts[store.config.font]
  }
  return store.config.customFontName
})
const fontSize = computed(() => {
  return store.config.fontSize + 'px'
})

// 主题部分
const bodyColor = computed(() => settings.themes[theme.value].body)
const chapterColor = computed(() => settings.themes[theme.value].content)
const popupColor = computed(() => settings.themes[theme.value].popup)

const catalogDockSpace = 264
const desktopCatalogOpen = ref(true)
const mobileCatalogOpen = ref(false)
const desktopCatalogButton = ref<HTMLButtonElement>()
const mobileCatalogButton = ref<HTMLButtonElement>()
const viewportWidth = ref(window.innerWidth)
const desktopCatalog = computed(() => viewportWidth.value >= 1100)
const dockedCatalogVisible = computed(() => desktopCatalog.value && desktopCatalogOpen.value)
const dockSpace = computed(() => dockedCatalogVisible.value ? catalogDockSpace : 0)
const readerWidth = computed(() => Math.min(store.config.readWidth, viewportWidth.value - dockSpace.value - 136))
const readWidth = computed(() => miniInterface.value ? '100%' : readerWidth.value - 130 + 'px')
watch(desktopCatalog, wide => {
  if (wide) mobileCatalogOpen.value = false
})
function closeDesktopCatalog() {
  desktopCatalogOpen.value = false
  desktopCatalogButton.value?.focus({ preventScroll: true })
}
const popupWidth = computed(() => Math.min(460, viewportWidth.value - 24))
const bodyTheme = computed(() => {
  return {
    background: bodyColor.value,
    '--catalog-space': dockSpace.value + 'px',
  }
})
const chapterTheme = computed(() => {
  return {
    background: chapterColor.value,
    width: readWidth.value,
  }
})
const showToolBar = ref(false)
const leftBarTheme = computed(() => {
  return {
    background: popupColor.value,
    marginLeft: miniInterface.value
      ? 0
      : -(readerWidth.value / 2 + 68) + 'px',
    display: miniInterface.value && !showToolBar.value ? 'none' : 'block',
  }
})
const rightBarTheme = computed(() => {
  return {
    background: popupColor.value,
    marginRight: miniInterface.value
      ? 0
      : -(readerWidth.value / 2 + 52) + 'px',
  }
})

/**
 * pc移动端判断 最大阅读宽度修正
 * 阅读宽度最小为640px 加上工具栏 68px 52px 取较大值 为 776px
 */
const onResize = () => {
  viewportWidth.value = window.innerWidth
  store.setMiniInterface(window.innerWidth < 776)
  const width = store.config.readWidth /**包含padding */
  checkPageWidth(width)
}
/** 判断阅读宽度是否超出页面或者低于默认值640 */
const checkPageWidth = (readWidth: number) => {
  if (store.miniInterface) return
  if (readWidth < 640) store.config.readWidth = 640
  if (readWidth + 2 * 68 > window.innerWidth) store.config.readWidth -= 160
}
watch(
  () => store.config.readWidth,
  width => checkPageWidth(width),
)
// 顶部底部跳转
const top = ref()
const bottom = ref()
const toTop = () => {
  jump(top.value, { duration: resolvedTheme.value === 'eink' ? 0 : store.config.jumpDuration })
}
const toBottom = () => {
  jump(bottom.value, { duration: resolvedTheme.value === 'eink' ? 0 : store.config.jumpDuration })
}

// 书架路由切换
const router = useRouter()
const toShelf = () => { void router.push('/') }
const leaveReader = () => {
  if (discoveryId) void router.push({ name: 'discoveryBook', params: { id: discoveryId } })
  else toShelf()
}

// 获取章节内容
const chapterData = ref<{ index: number; content: string[]; title: string }[]>(
  [],
)
const adjacentRequests = new Map<number, AbortController>()
let anchorCorrections = 0

function captureReadingAnchor() {
  const readingLine = 24
  const nodes = content.value?.querySelectorAll<HTMLElement>('[data-reader-chapter] [data-chapterpos]')
  for (const node of nodes ?? []) {
    const rect = node.getBoundingClientRect()
    if (rect.bottom > readingLine && rect.top < window.innerHeight) {
      const fraction = rect.top < readingLine ? (readingLine - rect.top) / rect.height : 0
      return { node, fraction, viewportY: rect.top + fraction * rect.height }
    }
  }
}

async function restoreReadingAnchor(anchor: ReturnType<typeof captureReadingAnchor>) {
  if (!anchor) return
  anchorCorrections++
  await nextTick()
  if (anchor.node.isConnected) {
    const rect = anchor.node.getBoundingClientRect()
    window.scrollBy({ top: rect.top + anchor.fraction * rect.height - anchor.viewportY, behavior: 'instant' })
  }
  // The progress observer runs after layout. Ignore its transient results during the correction.
  requestAnimationFrame(() => requestAnimationFrame(() => { anchorCorrections-- }))
}

watch(
  [fontSize, fontFamily, readWidth, () => store.config.spacing],
  () => { if (showContent.value && !restoringPosition.value) void restoreReadingAnchor(captureReadingAnchor()) },
  { deep: true },
)

function cancelAdjacentRequests() {
  for (const controller of adjacentRequests.values()) controller.abort()
  adjacentRequests.clear()
}

async function loadAdjacentChapter(direction: -1 | 1) {
  const edge = direction < 0 ? chapterData.value[0] : chapterData.value.at(-1)
  if (!edge || !infiniteLoading.value || !showContent.value || isLoading.value) return
  const index = edge.index + direction
  const item = catalog.value[index]
  if (!item || adjacentRequests.has(index)) return
  const controller = new AbortController()
  adjacentRequests.set(index, controller)
  try {
    let title = item.title
    let text: string
    if (discoveryId) {
      const result = await getExploreBookContent(discoveryId, item.url, controller.signal)
      title = result.title
      text = result.content
    } else {
      const response = await API.getBookContent(store.readingBook.bookUrl, item.index, controller.signal)
      if (!response.data.isSuccess) throw new Error(response.data.errorMsg)
      text = response.data.data
    }
    if (controller.signal.aborted || !translationViewAlive || !infiniteLoading.value ||
        translationViewEpoch !== translationEpoch.value) return
    const data = { index, title, content: text.split(/\n+/) }
    if (direction < 0) {
      const anchor = captureReadingAnchor()
      chapterData.value.unshift(data)
      await restoreReadingAnchor(anchor)
    } else {
      chapterData.value.push(data)
    }
  } catch {
    if (!controller.signal.aborted && translationViewAlive && infiniteLoading.value &&
        translationViewEpoch === translationEpoch.value) {
      ElMessage.error(t('Không tải được nội dung chương'))
    }
  } finally {
    if (adjacentRequests.get(index) === controller) adjacentRequests.delete(index)
  }
}
const readerToolsOpen = ref(false)
const readerQuery = ref('')
const readerHitIndex = ref(0)
const readerHits = shallowRef<{ paragraph: HTMLElement; range: Range }[]>([])
const bookmark = ref<ReturnType<typeof readBookmark>>(null)
const bookmarkKey = computed(() => {
  const url = store.readingBook.bookUrl
  return !discoveryId && !isRelay && url ? 'legado.web.chapterBookmark:' + url : ''
})
const markRegistry = (CSS as typeof CSS & { highlights?: Map<string, unknown> }).highlights
const HighlightSet = (window as Window & { Highlight?: new (...ranges: Range[]) => unknown }).Highlight
let activeParagraph: HTMLElement | undefined
function clearReaderMatch() {
  activeParagraph?.classList.remove('reader-hit-active')
  activeParagraph = undefined
  markRegistry?.delete('legado-reader-hit')
}
function showReaderHit(scroll: boolean) {
  clearReaderMatch()
  const match = readerHits.value[readerHitIndex.value]
  if (!match) return
  if (markRegistry && HighlightSet) markRegistry.set('legado-reader-hit', new HighlightSet(match.range))
  activeParagraph = match.paragraph
  activeParagraph.classList.add('reader-hit-active')
  if (scroll) activeParagraph.scrollIntoView({ block: 'center' })
}
function moveReaderHit(direction: number) {
  const count = readerHits.value.length
  if (!count) return
  readerHitIndex.value = (readerHitIndex.value + direction + count) % count
  showReaderHit(true)
}
watch([readerQuery, readerToolsOpen, chapterIndex, chapterData, showContent], () => {
  const hits: typeof readerHits.value = []
  const root = content.value as HTMLElement | undefined
  if (readerToolsOpen.value && readerQuery.value.trim() && root) {
    for (const para of root.querySelectorAll<HTMLElement>(`[data-reader-chapter="${chapterIndex.value}"] p`)) {
      const nodes: Text[] = []
      const walker = document.createTreeWalker(para, NodeFilter.SHOW_TEXT)
      let textNode: Node | null
      while ((textNode = walker.nextNode())) nodes.push(textNode as Text)
      const fullText = nodes.map(node => node.data).join('')
      for (const [start, end] of literalHits(fullText, readerQuery.value, 500 - hits.length)) {
        const range = document.createRange()
        let offset = 0
        for (const node of nodes) {
          const next = offset + node.length
          if (start >= offset && start < next) range.setStart(node, start - offset)
          if (end > offset && end <= next) { range.setEnd(node, end - offset); break }
          offset = next
        }
        hits.push({ paragraph: para, range })
      }
      if (hits.length >= 500) break
    }
  }
  readerHits.value = hits
  readerHitIndex.value = 0
  showReaderHit(false)
}, { deep: true, flush: 'post' })
onUnmounted(clearReaderMatch)
watch(bookmarkKey, key => {
  try { bookmark.value = key ? readBookmark(localStorage.getItem(key)) : null }
  catch { bookmark.value = null }
}, { immediate: true })
function writeBookmark(value: typeof bookmark.value) {
  const key = bookmarkKey.value
  if (!key) return
  try {
    if (value) localStorage.setItem(key, JSON.stringify(value))
    else localStorage.removeItem(key)
    bookmark.value = value
  } catch { ElMessage.warning(t('Không thể lưu dấu trang trên trình duyệt này')) }
}
function bookmarkCurrentChapter() {
  const current = catalog.value[chapterIndex.value]
  if (current) writeBookmark({ index: chapterIndex.value, title: current.title.slice(0, 512) })
}
function openBookmark() {
  const value = bookmark.value
  if (!value) return
  const match = (chapter: BookChapter) => chapter.title.slice(0, 512) === value.title
  const item = catalog.value[value.index]
  const index = item && match(item) ? value.index : catalog.value.findIndex(match)
  if (index >= 0) getContent(index)
  else ElMessage.warning(t('Không tìm thấy chương đã đánh dấu'))
}
const noPoint = ref(true)
let contentRequest = 0
let restoreTimer: ReturnType<typeof setTimeout> | undefined
const getContent = (index: number, chapterPos = 0, persist = true) => {
  if (!catalog.value[index]) return
  cancelAdjacentRequests()
  if (discoveryId) {
    void readPreviewChapter(discoveryId, index)
    return
  }
  const request = ++contentRequest
  restoringPosition.value = true
  clearTimeout(restoreTimer)
  noPoint.value = true
  setShowContent(false)
  jump(top.value, { duration: 0 })
  saveReadingBookProgressToBrowser(index, chapterPos)
  chapterData.value = []
  const bookUrl = store.readingBook.bookUrl
  const { title, index: chapterIndex } = catalog.value[index]

  loadingWrapper(
    API.getBookContent(bookUrl, chapterIndex).then(
      res => {
        if (!translationViewAlive || translationViewEpoch !== translationEpoch.value || request !== contentRequest) return
        if (res.data.isSuccess) {
          const data = res.data.data
          const content = data.split(/\n+/)
          chapterData.value.push({ index, content, title })
        } else {
          ElMessage({ message: res.data.errorMsg, type: 'error' })
          const content = [res.data.errorMsg]
          chapterData.value.push({ index, content, title })
        }
        store.setContentLoading(true)
        noPoint.value = false
        setShowContent(true)
        if (res.data.isSuccess) {
          void prefetch(index)
          toChapterPos(chapterPos)
          restoreTimer = setTimeout(() => { restoringPosition.value = false }, 250)
          if (persist) {
            store.markReadProgress()
            void store.saveBookProgress()
          }
        }
      },
      () => {
        if (!translationViewAlive || translationViewEpoch !== translationEpoch.value || request !== contentRequest) return
        const content = [t('Không tải được nội dung chương!')]
        chapterData.value.push({ index, content, title })
        setShowContent(true)
        ElMessage.error(t('Không tải được nội dung chương'))
      },
    ),
  )
}

function selectCatalogChapter(index: number) {
  mobileCatalogOpen.value = false
  if (!discoveryId) {
    chapterIndex.value = index
    store.setContentLoading(true)
    void store.saveBookProgress()
  }
  getContent(index)
}

let previewRequest: AbortController | undefined
function abortPreview() {
  previewRequest?.abort()
  previewRequest = undefined
}
async function requestPreview<T>(load: (signal: AbortSignal) => Promise<T>) {
  abortPreview()
  const controller = new AbortController()
  previewRequest = controller
  previewError.value = ''
  let result: T | undefined
  showLoading()
  try {
    const data = await load(controller.signal)
    if (!controller.signal.aborted) result = data
  } catch (error) {
    if (!controller.signal.aborted) {
      previewError.value = error instanceof Error && error.name !== 'AxiosError'
        ? error.message : t('Không tải được truyện')
    }
  } finally {
    if (previewRequest === controller) {
      previewRequest = undefined
      closeLoading()
    }
  }
  return result
}
async function loadPreviewCatalog(id: string) {
  const chapters = await requestPreview(signal => getExploreChapterList(id, signal))
  if (!chapters || !translationViewAlive) return
  previewCatalog.value = chapters.map((item, index) => ({
    title: item.title, index, url: item.id, baseUrl: '', bookUrl: '',
    isVip: false, isPay: false, isVolume: false,
  }))
  if (chapters.length) getContent(0)
  else previewError.value = t('Không có chương')
}
async function readPreviewChapter(id: string, index: number) {
  const { url: chapterId } = catalog.value[index]
  chapterIndex.value = index
  setShowContent(false)
  chapterData.value = []
  jump(top.value, { duration: 0 })
  const result = await requestPreview(signal => getExploreBookContent(id, chapterId, signal))
  if (!result || !translationViewAlive || chapterIndex.value !== index) return
  chapterData.value.push({ index, title: result.title, content: result.content.split(/\n+/) })
  setShowContent(true)
  noPoint.value = false
  restoringPosition.value = false
}
function retryPreview() {
  if (!discoveryId) return
  if (catalog.value.length) getContent(chapterIndex.value)
  else void loadPreviewCatalog(discoveryId)
}

let prefetchId: string | undefined
let prefetchEpoch = 0
async function prefetch(index: number) {
  if (discoveryId || isRelay || !translationViewAlive) return
  const request = ++prefetchEpoch
  try {
    const task = await preloadChapters(store.readingBook.bookUrl, index)
    if (task && task.kind === 'preload') {
      if (!translationViewAlive || request !== prefetchEpoch) { await cancelTransfer(task.id); return }
      prefetchId = task.id
    }
  } catch { /* Prefetch never replaces a chapter or interrupts manual reading. */ }
}
watch(() => downloadSettings.value.preDownloadNum, () => { if (!noPoint.value) void prefetch(chapterIndex.value) })
onUnmounted(() => { prefetchEpoch++; if (prefetchId) void cancelTransfer(prefetchId).catch(() => {}) })

// 章节进度跳转和计算
const chapter = ref()
const chapterRef = ref()
const toChapterPos = (pos: number) => {
  nextTick(() => {
    if (chapterRef.value.length === 1)
      chapterRef.value[0].scrollToReadedLength(pos)
  })
}

const saveBookProgressSoon = useDebounceFn(
  () => store.saveBookProgress(), 700, { maxWait: 2000 },
)

const onReadedLengthChange = (index: number, pos: number) => {
  if (anchorCorrections) return
  if (discoveryId) {
    if (showContent.value && !previewRequest) chapterIndex.value = index
    return
  }
  if (!translationViewAlive || translationViewEpoch !== translationEpoch.value ||
      restoringPosition.value || document.visibilityState === 'hidden') return
  saveReadingBookProgressToBrowser(index, pos)
  store.markReadProgress()
  void saveBookProgressSoon()
}

// 文档标题
watchEffect(() => {
  document.title = catalog.value[chapterIndex.value]?.title || document.title
})

// 阅读记录保存浏览器
const saveReadingBookProgressToBrowser = (index: number, pos: number) => {
  if (!translationViewAlive || translationViewEpoch !== translationEpoch.value) return
  // 保存pinia
  chapterIndex.value = index
  chapterPos.value = pos
}

// 进度同步
// 返回导航变化 同步请求会在获取书架前完成

/**
 * VisibilityChange https://developer.mozilla.org/zh-CN/docs/Web/API/Document/visibilitychange_event
 * 监听关闭页面 切换tab 返回桌面 等操作
 * 注意不用监听点击链接导航变化 不对Safari<14.5兼容处理
 **/
const syncStatusText = computed(() => ({
  loading: t('Đang lấy tiến trình…'), saved: t('Đã đồng bộ'), pending: t('Chờ đồng bộ…'),
  saving: t('Đang đồng bộ…'), offline: t('Chưa đồng bộ · Thử lại'),
}[store.progressSyncStatus]))
let progressRefresh: Promise<void> | undefined
const refreshProgress = () => {
  if (isRelay || !translationViewAlive || document.visibilityState === 'hidden') return
  if (progressRefresh) return progressRefresh
  progressRefresh = store.refreshReadProgress().catch(() => {}).finally(() => {
    progressRefresh = undefined
  })
  return progressRefresh
}
const onVisibilityChange = () => {
  if (document.visibilityState === 'hidden') void store.saveBookProgress(true)
  else void refreshProgress()
}
const onPageHide = () => { void store.saveBookProgress(true) }
let progressTimer: ReturnType<typeof setInterval> | undefined
watch(() => store.remoteProgressEpoch, () => {
  if (discoveryId || !translationViewAlive) return
  getContent(store.readingBook.chapterIndex, store.readingBook.chapterPos, false)
})
// 定时同步

// 章节切换
const toNextChapter = () => {
  if (!discoveryId) store.setContentLoading(true)
  const index = chapterIndex.value + 1
  if (typeof catalog.value[index] !== 'undefined') {
    ElMessage({
      message: t('Chương sau'),
      type: 'info',
    })
    getContent(index)
  } else {
    ElMessage({
      message: t('Đây là chương cuối'),
      type: 'error',
    })
  }
}
const toPreChapter = () => {
  if (!discoveryId) store.setContentLoading(true)
  const index = chapterIndex.value - 1
  if (typeof catalog.value[index] !== 'undefined') {
    ElMessage({
      message: t('Chương trước'),
      type: 'info',
    })
    getContent(index)
  } else {
    ElMessage({
      message: t('Đây là chương đầu'),
      type: 'error',
    })
  }
}

const isReadingControl = (event: KeyboardEvent) =>
  event.target instanceof Element && !!event.target.closest(
    'button, input, textarea, select, [contenteditable="true"], [role="dialog"], .el-popper, .reader-catalog-dock',
  )
let canJump = true
// 监听方向键
const handleKeyPress = (event: KeyboardEvent) => {
  if (!canJump || isReadingControl(event) || readSettingsVisible.value || mobileCatalogOpen.value) return
  switch (event.key) {
    case 'ArrowLeft':
      event.stopPropagation()
      event.preventDefault()
      toPreChapter()
      break
    case 'ArrowRight':
      event.stopPropagation()
      event.preventDefault()
      toNextChapter()
      break
    case 'ArrowUp':
      event.stopPropagation()
      event.preventDefault()
      if (document.documentElement.scrollTop === 0) {
        ElMessage.warning(t('Đã đến đầu trang'))
      } else {
        canJump = false
        jump(0 - document.documentElement.clientHeight + 100, {
          duration: resolvedTheme.value === 'eink' ? 0 : store.config.jumpDuration,
          callback: () => (canJump = true),
        })
      }
      break
    case 'ArrowDown':
      event.stopPropagation()
      event.preventDefault()
      if (
        document.documentElement.clientHeight +
          document.documentElement.scrollTop ===
        document.documentElement.scrollHeight
      ) {
        ElMessage.warning(t('Đã đến cuối trang'))
      } else {
        canJump = false
        jump(document.documentElement.clientHeight - 100, {
          duration: resolvedTheme.value === 'eink' ? 0 : store.config.jumpDuration,
          callback: () => (canJump = true),
        })
      }
      break
  }
}

// 阻止默认滚动事件
const ignoreKeyPress = (event: KeyboardEvent) => {
  if (isReadingControl(event) || readSettingsVisible.value || mobileCatalogOpen.value) return
  if (event.key === 'ArrowUp' || event.key === 'ArrowDown') {
    event.preventDefault()
    event.stopPropagation()
  }
}

function setupReaderControls(resize = true) {
  if (resize) {
    onResize()
    window.addEventListener('resize', onResize)
  }
  window.addEventListener('keyup', handleKeyPress)
  window.addEventListener('keydown', ignoreKeyPress)
  scrollObserver = new IntersectionObserver(entries => {
    for (const entry of entries) {
      if (entry.isIntersecting) void loadAdjacentChapter(entry.target === leadingEdge.value ? -1 : 1)
    }
  }, { rootMargin: '0px 0px 20% 0px' })
  observeChapterEdges()
}

onMounted(async () => {
  if (discoveryId && isRelay) { void router.replace('/'); return }
  try { await store.loadWebConfig() } catch (error) { if (!discoveryId) throw error }
  if (!translationViewAlive || translationViewEpoch !== translationEpoch.value) return
  if (discoveryId) {
    setupReaderControls()
    await loadPreviewCatalog(discoveryId)
    return
  }
  //获取书籍数据
  const bookUrl = sessionStorage.getItem('bookUrl')
  const name = sessionStorage.getItem('bookName')
  const author = sessionStorage.getItem('bookAuthor')
  const chapterIndex = Number(sessionStorage.getItem('chapterIndex') || 0)
  const chapterPos = Number(sessionStorage.getItem('chapterPos') || 0)
  const isSeachBook = sessionStorage.getItem('isSeachBook') === 'true'
  if (isNullOrBlank(bookUrl) || isNullOrBlank(name) || author === null) {
    ElMessage.warning(t('Không có thông tin sách, đang quay về tủ sách…'))
    return setTimeout(toShelf, 500)
  }
  const book: typeof store.readingBook = {
    // @ts-expect-error: bookUrl name author is NON_Blank string here
    bookUrl,
    // @ts-expect-error: bookUrl name author is NON_Blank string here
    name,
    author,
    chapterIndex,
    chapterPos,
    isSeachBook,
  }
  onResize()
  window.addEventListener('resize', onResize)
  loadingWrapper(
    store.loadWebCatalog(book).then(async chapters => {
      if (!translationViewAlive || translationViewEpoch !== translationEpoch.value) return
      store.setReadingBook(book)
      if (isRelay) getContent(chapterIndex, chapterPos, false)
      else {
        try { await store.startProgressSync() } catch { /* Retry through the status button. */ }
      }
      if (!translationViewAlive) return
      setupReaderControls(false)
      // 兼容Safari < 14
      document.addEventListener('visibilitychange', onVisibilityChange)
      window.addEventListener('pagehide', onPageHide)
      window.addEventListener('focus', refreshProgress)
      window.addEventListener('online', refreshProgress)
      if (!isRelay) progressTimer = setInterval(() => { void refreshProgress() }, 5000)
      //第二次点击同一本书 页面标题不会变化
      document.title = '...'
      document.title = (name as string) + ' | ' + (chapters[store.readingBook.chapterIndex]?.title || '')
    }),
  )
})

onUnmounted(() => {
  translationViewAlive = false
  cancelAdjacentRequests()
  clearInterval(progressTimer)
  clearTimeout(restoreTimer)
  window.removeEventListener('pagehide', onPageHide)
  window.removeEventListener('focus', refreshProgress)
  window.removeEventListener('online', refreshProgress)
  if (discoveryId) abortPreview()
  else store.stopProgressSync()
  window.removeEventListener('keyup', handleKeyPress)
  window.removeEventListener('keydown', ignoreKeyPress)
  window.removeEventListener('resize', onResize)
  // 兼容Safari < 14
  document.removeEventListener('visibilitychange', onVisibilityChange)
  readSettingsVisible.value = false
  scrollObserver?.disconnect()
  scrollObserver = undefined
})

const addToBookShelfConfirm = async () => {
  const book = store.readingBook
  // 阅读的是搜索的书籍 并未在书架
  if (book.isSeachBook === true) {
    await ElMessageBox.confirm(`${t('Thêm vào tủ sách')}: “${book.name}”?`, t('Thêm vào tủ sách'), {
      confirmButtonText: t('Xác nhận'),
      cancelButtonText: t('Không'),
      type: 'info',
      /*
        ElMessageBox.confirm默认在触发hashChange事件时自动关闭
        按下物理返回键时触发hashChange事件
        使用router.push("/")则不会触发hashChange事件
        */
      closeOnHashChange: false,
    })
      .then(() => {
        //选择是，无动作
        isSeachBook.value = false
      })
      .catch(async () => {
        //选择否，删除书籍
        await API.deleteBook(book)
      })
      .finally(() => sessionStorage.removeItem('isSeachBook'))
  }
}
onBeforeRouteLeave(async () => {
  if (discoveryId) return
  await store.saveBookProgress()
  if (!isRelay && store.hasPendingReadProgress()) {
    ElMessage.warning(t('Chưa lưu được tiến trình. Hãy kết nối lại rồi thử rời trang.'))
    return false
  }
  // 弹窗时停止响应按键翻页
  window.removeEventListener('keyup', handleKeyPress)
  await addToBookShelfConfirm()
})
</script>

<style scoped>
.progress-sync-status { position:fixed; top:76px; right:12px; z-index:102; border:var(--border-ui); border-radius:12px; background:var(--surface); color:var(--muted); font:12px/1.5 var(--font-ui); padding:5px 10px; cursor:pointer; }
.progress-sync-status[data-status="offline"] { color:var(--ink); }
@media(max-width:775px) { .progress-sync-status { top:auto; bottom:68px; right:12px; } }
.chapter-wrapper { min-height:100vh; color:var(--ink); }
.chapter-wrapper.with-catalog { padding-left:var(--catalog-space); }
.reader-catalog-dock { position:fixed; inset:72px auto 16px 12px; width:calc(var(--catalog-space) - 24px); z-index:99; border:var(--border-ui); border-radius:var(--radius-card); overflow:hidden; background:var(--surface); }
:global(.reader-catalog-sheet) { border-radius:var(--radius-card) var(--radius-card) 0 0; background:var(--surface); }
:global(.reader-catalog-sheet .el-drawer__body) { padding:0 0 env(safe-area-inset-bottom); overflow:hidden; display:flex; flex-direction:column; }
.chapter { padding:0 65px; margin:0 auto; min-height:100vh; border-inline:1px solid var(--line); }
.content { line-height:1.8; overflow-anchor:none; }
.chapter-edge { height:1px; }
.reader-tools-panel { position:sticky; top:58px; z-index:90; display:flex; flex-wrap:wrap; align-items:center; gap:6px; padding:8px; margin-bottom:20px; background:var(--surface); color:var(--ink); border:var(--border-ui); border-radius:var(--radius-control); }
.reader-tools-panel label { display:flex; flex-wrap:wrap; align-items:center; gap:6px; }
.reader-tools-panel input,.reader-tools-panel button { max-width:100%; padding:5px; font:inherit; color:var(--ink); background:var(--page); border:var(--border-ui); border-radius:var(--radius-control); }
:deep(.reader-hit-active) { outline:1px solid var(--accent); border-radius:4px; }
:global(::highlight(legado-reader-hit)) { background:#f0c75b; color:#19160c; }
.preview-error { overflow-wrap:anywhere; }
.preview-error button { width:auto; min-height:40px; padding:8px 14px; border:var(--border-ui); border-radius:var(--radius-control); }
.top-bar { height:56px; }
.bottom-bar { height:120px; }
.tool-bar,.read-bar { position:fixed; z-index:100; border:var(--border-ui); border-radius:var(--radius-card); box-shadow:var(--shadow-overlay); overflow:hidden; }
.tool-bar { top:80px; left:calc(50% + var(--catalog-space) / 2); }
.read-bar { bottom:24px; right:calc(50% - var(--catalog-space) / 2); }
.tools { display:flex; flex-direction:column; }
.tool-icon { border:0; background:transparent; color:var(--ink); font:inherit; cursor:pointer; width:58px; min-height:60px; padding:10px 2px; }
.tool-icon:hover { background:var(--hover); }
.tool-icon:disabled { opacity:.45; cursor:wait; }
.iconfont { font-family:iconfont; font-size:18px; }
.icon-text { font-size:11px; margin-top:6px; }
.read-bar .tool-icon { width:42px; min-height:48px; }
.visually-hidden { position:absolute; width:1px; height:1px; overflow:hidden; clip-path:inset(50%); white-space:nowrap; }
.toolbar-toggle { position:fixed; right:16px; bottom:calc(114px + env(safe-area-inset-bottom)); z-index:101; border:var(--border-ui); border-radius:24px; padding:12px 16px; color:var(--ink); font:inherit; box-shadow:var(--shadow-overlay); cursor:pointer; }
@media(max-width:775px) {
 .chapter { width:100% !important; padding:0 22px; box-sizing:border-box; border:0; }
 .top-bar { height:92px; }
 .reader-tools-panel { top:146px; }
 .tool-bar .tool-icon { display:flex; flex-direction:column; align-items:center; justify-content:center; gap:4px; min-height:68px; height:68px; padding:6px 2px; }
 .tool-bar .icon-text { font-size:10px; line-height:1.3; margin:0; }
 .tool-bar { top:72px; left:8px; width:calc(100% - 18px); }
 .tools { flex-direction:row; justify-content:space-around; }
 .read-bar { right:8px; bottom:calc(8px + env(safe-area-inset-bottom)); width:calc(100% - 16px); }
 .read-bar .tools { display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); }
 .read-bar .tool-icon { width:100%; padding:6px 2px; display:flex; align-items:center; justify-content:center; gap:4px; font-size:12px; }
 .read-bar .catalog-trigger { border-inline:1px solid var(--line); }
}
</style>
