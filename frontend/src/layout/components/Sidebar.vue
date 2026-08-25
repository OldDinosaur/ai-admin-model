<template>
  <div class="sidebar" :class="{ 'is-collapsed': collapsed }">
    <logo :collapsed="collapsed" />
    <div class="ai-stripe" />
    <el-scrollbar class="sidebar__scroll">
      <el-menu
        :default-active="activeMenu"
        :collapse="collapsed"
        :unique-opened="true"
        :collapse-transition="false"
        router
      >
        <sidebar-item
          v-for="menu in menus"
          :key="menu.id"
          :item="menu"
          base-path=""
        />
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import { usePermissionStore } from '@/store/permission'
import { useAppStore } from '@/store/app'
import SidebarItem from './SidebarItem.vue'
import Logo from './Logo.vue'

const route = useRoute()
const permStore = usePermissionStore()
const appStore = useAppStore()
const { menus } = storeToRefs(permStore)

const collapsed = computed(() => appStore.sidebarCollapsed)
const activeMenu = computed(() => (route.meta?.activeMenu as string) || route.path)
</script>

<style scoped>
.sidebar {
  height: 100%;
  display: flex;
  flex-direction: column;
  background-color: var(--sidebar-bg);
  border-right: 1px solid var(--sidebar-border);
  transition: width 0.28s;
}
.sidebar__scroll {
  flex: 1;
  overflow-x: hidden;
}

/* ── 深色侧边栏菜单覆盖 ── */
.sidebar :deep(.el-menu) {
  border-right: none;
  background-color: transparent;
  --el-menu-bg-color: transparent;
  --el-menu-hover-bg-color: var(--sidebar-bg-hover);
  --el-menu-text-color: var(--sidebar-text);
  --el-menu-active-color: var(--sidebar-text-active);
  --el-menu-border-color: var(--sidebar-divider);
}
.sidebar :deep(.el-menu-item) {
  color: var(--sidebar-text);
  margin: 2px 8px;
  border-radius: 6px;
}
.sidebar :deep(.el-menu-item:hover) {
  background-color: var(--sidebar-bg-hover) !important;
  color: var(--sidebar-text-hover);
}
.sidebar :deep(.el-menu-item.is-active) {
  background-color: var(--sidebar-bg-active) !important;
  color: var(--sidebar-text-active);
}
.sidebar :deep(.el-menu-item.is-active::before) {
  content: '';
  position: absolute;
  left: 0;
  top: 50%;
  transform: translateY(-50%);
  width: 3px;
  height: 60%;
  border-radius: 0 3px 3px 0;
  background: var(--el-color-primary);
}
.sidebar :deep(.el-sub-menu__title) {
  color: var(--sidebar-text);
  margin: 2px 8px;
  border-radius: 6px;
}
.sidebar :deep(.el-sub-menu__title:hover) {
  background-color: var(--sidebar-bg-hover) !important;
  color: var(--sidebar-text-hover);
}
.sidebar :deep(.el-sub-menu .el-menu) {
  background-color: var(--sidebar-submenu-bg) !important;
}
.sidebar :deep(.el-sub-menu__title) {
  transition: background-color 0.2s, color 0.2s;
}
/* 展开子菜单：高度过渡替代缩放动画，消除抖动同时保持流畅 */
.sidebar :deep(.el-menu--inline) {
  border-left: none;
  background-color: transparent;
  overflow: hidden;
}
.sidebar :deep(.el-zoom-in-left-enter-active),
.sidebar :deep(.el-zoom-in-left-leave-active) {
  animation: none !important;
  transition: opacity 0.25s ease !important;
}
.sidebar :deep(.el-zoom-in-left-enter-from),
.sidebar :deep(.el-zoom-in-left-leave-to) {
  opacity: 0;
}
.sidebar :deep(.el-sub-menu .el-menu-item) {
  padding-left: 50px !important;
}
.sidebar:not(.is-collapsed) :deep(.el-menu) {
  width: var(--app-sidebar-width);
}
</style>
