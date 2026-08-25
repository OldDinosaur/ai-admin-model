<template>
  <el-config-provider :locale="elLocale" :size="componentSize">
    <router-view />
  </el-config-provider>
</template>

<script setup lang="ts">
import { computed, onMounted, watch } from 'vue'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import en from 'element-plus/es/locale/lang/en'
import { useAppStore } from '@/store/app'
import { loadRemoteMessages, setI18nLanguage } from '@/locales'

const appStore = useAppStore()

const elLocale = computed(() => (appStore.language === 'en-US' ? en : zhCn))
const componentSize = computed(() => appStore.size)

onMounted(() => {
  // 启动时合并后端可维护文案（公开接口，无需登录）
  loadRemoteMessages(appStore.language)
})

// 语言切换：同步 vue-i18n 与后端文案
watch(
  () => appStore.language,
  (lang) => {
    setI18nLanguage(lang)
    loadRemoteMessages(lang)
  }
)
</script>
