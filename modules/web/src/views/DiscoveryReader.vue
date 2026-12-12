<template>
  <BookChapter :key="id" :discovery-id="id" />
</template>

<script setup lang="ts">
import BookChapter from './BookChapter.vue'

defineProps<{ id: string }>()
</script>
