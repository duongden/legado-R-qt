<template>
  <label>
    <input type="checkbox" v-model="translationEnabled" />
    <span>{{ t('Dịch Trung → Việt') }}</span>
  </label>
</template>

<script setup lang="ts">
import { translationEnabled } from '@/api/translation'
import { t } from '@/config/uiLanguage'
</script>
