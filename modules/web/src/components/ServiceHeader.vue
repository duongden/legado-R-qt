<template>
  <header class="service-header">
    <router-link class="service-brand" to="/">Legado<span>Web</span></router-link>
    <nav :aria-label="t('Thư viện')">
      <router-link to="/" :class="{ active: route.name === 'shelf' }">{{ t('Tủ sách') }}</router-link>
      <router-link v-if="!isRelay" to="/discovery" :class="{ active: String(route.name).startsWith('discovery') }">{{ t('Khám phá') }}</router-link>
      <router-link v-if="!isRelay" to="/bookSource">{{ t('Nguồn sách') }}</router-link>
      <router-link v-if="!isRelay" to="/rssSource">RSS</router-link>
      <router-link v-if="!isRelay" to="/downloads">{{ t('Tải và xuất') }}</router-link>
      <a v-if="!isRelay" href="../uploadBook/index.html">{{ t('Gửi sách') }}</a>
      <a v-if="!isRelay" href="../help/index.html#appHelp">{{ t('Trợ giúp') }}</a>
    </nav>
    <el-popover v-model:visible="settingsVisible" placement="bottom-end" :width="356" trigger="click" popper-class="service-settings-popover">
      <template #reference><button type="button" class="service-settings-button" :aria-label="t('Cài đặt')">
        <svg viewBox="0 0 20 20" aria-hidden="true"><path d="M3 5h14M3 10h14M3 15h14M7 3v4m6 1v4m-6 1v4" /></svg><span>{{ t('Cài đặt') }}</span></button></template>
      <div class="service-settings">
        <h2>{{ t('Cài đặt') }}</h2>
        <section class="settings-group" aria-labelledby="service-settings-general">
          <h3 id="service-settings-general">{{ t('Chung') }}</h3>
          <label class="setting-inline">
            <span>{{ t('Ngôn ngữ') }}</span>
            <select :value="uiLanguage" @change="changeLanguage">
              <option value="vi">Tiếng Việt</option>
              <option value="zh">中文</option>
              <option value="en">English</option>
            </select>
          </label>
          <TranslationToggle class="setting-inline setting-toggle" />
        </section>
        <section class="settings-group" aria-labelledby="service-settings-appearance">
          <h3 id="service-settings-appearance">{{ t('Giao diện') }}</h3>
          <ThemePicker />
        </section>
        <details v-if="!isRelay" class="settings-group download-preferences">
          <summary>{{ t('Cài đặt tải') }}</summary>
          <DownloadSettings />
        </details>
      </div>
    </el-popover>
  </header>
</template>
<script setup lang="ts">
import { getRelayBootstrap } from '@/api/relay'
import { t, uiLanguage, setUiLanguage } from '@/config/uiLanguage'
import ThemePicker from './ThemePicker.vue'
import DownloadSettings from './DownloadSettings.vue'
import TranslationToggle from './TranslationToggle.vue'
const route = useRoute()
const isRelay = !!getRelayBootstrap()
const settingsVisible = ref(false)
function changeLanguage(event: Event) {
  setUiLanguage((event.target as HTMLSelectElement).value as 'vi' | 'zh' | 'en')
}
watch(() => route.fullPath, () => { settingsVisible.value = false })
</script>
