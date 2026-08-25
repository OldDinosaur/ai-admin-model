<template>
  <el-dropdown trigger="click" @command="handleCommand">
    <el-button text class="tool-btn">
      <el-icon :size="18"><Position /></el-icon>
    </el-button>
    <template #dropdown>
      <el-dropdown-menu>
        <el-dropdown-item :disabled="lang === 'zh-CN'" command="zh-CN">简体中文</el-dropdown-item>
        <el-dropdown-item :disabled="lang === 'en-US'" command="en-US">English</el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useAppStore } from '@/store/app'
import type { Language } from '@/store/app'

const appStore = useAppStore()
const lang = computed(() => appStore.language)

function handleCommand(cmd: Language) {
  appStore.update({ language: cmd })
}
</script>

<style scoped>
.tool-btn {
  height: 40px;
  padding: 0 8px;
}
</style>
