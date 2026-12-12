<template>
  <section class="cata-wrapper" :aria-label="t('Mục lục')">
    <header><div><small>{{ catalog.length }} {{ t("CHƯƠNG") }}</small><h2>{{ t("Mục lục") }}</h2></div><button type="button" :aria-label="t('Đóng mục lục')" @click="emit('close')">×</button></header>
    <input v-model="query" :aria-label="t('Tìm chương')" :placeholder="t('Tìm tên chương…')" />
    <p v-if="!virtualListdata.length" class="empty">{{ t("Không tìm thấy chương.") }}</p>
    <virtual-list v-else class="chapter-list" ref="virtualListRef" data-key="index" :data-sources="virtualListdata" :data-component="CatalogItem" :estimate-size="48" :extra-props="{ gotoChapter, currentChapterIndex }" />
  </section>
</template>
<script setup lang="ts">
import { t } from '@/config/uiLanguage'
import VirtualList from 'vue3-virtual-scroll-list'
import CatalogItem from './CatalogItem.vue'
import type { BookChapter } from '@/book'
const { catalog, visible, currentChapterIndex } = defineProps<{
  catalog: BookChapter[]
  visible: boolean
  currentChapterIndex: number
}>()
const emit = defineEmits<{ close: []; getContent: [index: number] }>()
const query = ref('')
const virtualListdata = computed(() => catalog.filter(c => c.title.toLocaleLowerCase('vi').includes(query.value.toLocaleLowerCase('vi'))))
const virtualListRef = ref()
watch([() => visible, query, () => currentChapterIndex, () => catalog], async () => {
  if (!visible) return
  await nextTick()
  const index = virtualListdata.value.findIndex(c => c.index === currentChapterIndex)
  virtualListRef.value?.scrollToIndex(Math.max(0, index))
}, { immediate: true })
const gotoChapter = (chapter: BookChapter) => {
  const index = catalog.indexOf(chapter)
  if (index >= 0) emit('getContent', index)
}
</script>
<style scoped>
.cata-wrapper { box-sizing:border-box; display:flex; flex-direction:column; height:100%; min-height:0; padding:16px; color:var(--ink); background:var(--surface); border-radius:var(--radius-card); }
header { display:flex; flex:none; align-items:center; justify-content:space-between; margin-bottom:14px; }
small { color:var(--muted); font-size:10px; letter-spacing:2px; }
h2 { margin:6px 0 0; font-size:22px; }
header button { border:0; background:var(--hover); color:var(--ink); border-radius:50%; width:36px; height:36px; font-size:24px; cursor:pointer; }
input { box-sizing:border-box; flex:none; width:100%; padding:10px; border:var(--border-ui); border-radius:var(--radius-control); background:var(--page); color:var(--ink); margin-bottom:12px; font:inherit; }
.chapter-list { flex:1; min-height:0; overflow:auto; overscroll-behavior:contain; }
.empty { color:var(--muted); }
</style>
