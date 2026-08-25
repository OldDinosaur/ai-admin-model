<template>
  <div class="app-wrapper" :class="{ 'is-top': isTop }">
    <!-- 侧边栏布局 -->
    <template v-if="!isTop">
      <div class="app-sidebar" :style="{ width: sidebarWidth }">
        <sidebar />
      </div>
      <div class="app-body">
        <div class="app-header">
          <navbar :show-hamburger="true" @open-theme="themeVisible = true" />
        </div>
        <tags-view v-if="showTags" />
        <app-main />
      </div>
    </template>

    <!-- 顶栏布局 -->
    <template v-else>
      <div class="app-topbar">
        <logo :collapsed="false" class="topbar-logo" />
        <top-menu class="topbar-menu" />
        <navbar :show-hamburger="false" :show-breadcrumb="false" @open-theme="themeVisible = true" />
      </div>
      <div class="ai-stripe" />
      <div class="app-body app-body--top">
        <tags-view v-if="showTags" />
        <app-main />
      </div>
    </template>

    <!-- 全局：主题抽屉 + AI 助手 + 悬浮按钮 -->
    <theme-drawer v-model="themeVisible" />
    <ai-assistant />
    <div class="ai-fab" @click="aiStore.open()">
      <svg class="ai-fab__icon" viewBox="0 0 24 24" fill="none">
        <path d="M12 2L13.5 8.5L20 10L13.5 11.5L12 18L10.5 11.5L4 10L10.5 8.5L12 2Z" fill="currentColor"/>
      </svg>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useAppStore } from '@/store/app'
import { useAiStore } from '@/store/ai'
import Sidebar from './components/Sidebar.vue'
import Navbar from './components/Navbar.vue'
import TagsView from './components/TagsView.vue'
import AppMain from './components/AppMain.vue'
import ThemeDrawer from './components/ThemeDrawer.vue'
import AiAssistant from './components/AiAssistant.vue'
import Logo from './components/Logo.vue'
import TopMenu from './components/TopMenu.vue'

const appStore = useAppStore()
const aiStore = useAiStore()
const themeVisible = ref(false)

const isTop = computed(() => appStore.layout === 'top')
const showTags = computed(() => appStore.showTags)
const sidebarWidth = computed(() =>
  appStore.sidebarCollapsed
    ? 'var(--app-sidebar-collapsed-width)'
    : 'var(--app-sidebar-width)'
)
</script>

<style scoped>
.app-wrapper {
  display: flex;
  height: 100%;
  width: 100%;
}
.app-wrapper.is-top {
  flex-direction: column;
}
.app-sidebar {
  height: 100%;
  transition: width 0.28s;
  flex-shrink: 0;
}
.app-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  height: 100%;
}
.app-header {
  height: var(--app-header-height);
  flex-shrink: 0;
  border-bottom: 1px solid var(--el-border-color-light);
  background: var(--el-bg-color);
}
.app-topbar {
  height: var(--app-header-height);
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 16px;
  padding-right: 8px;
  border-bottom: 1px solid var(--el-border-color-light);
  background: var(--el-bg-color);
}
.topbar-logo {
  border-bottom: none;
  width: var(--app-sidebar-width);
  flex-shrink: 0;
}
.topbar-menu {
  flex: 1;
  min-width: 0;
}
.app-body--top {
  height: 0;
}
.ai-fab {
  position: fixed;
  right: 24px;
  bottom: 40px;
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: var(--el-color-primary);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  box-shadow: 0 4px 20px var(--el-color-primary-light-5);
  z-index: 1000;
  transition: transform 0.2s, box-shadow 0.2s;
}
.ai-fab:hover {
  transform: scale(1.08);
  box-shadow: 0 6px 28px var(--el-color-primary-light-3);
}
.ai-fab__icon {
  width: 22px;
  height: 22px;
}
</style>
