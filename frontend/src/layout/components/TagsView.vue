<template>
  <div class="tags-view">
    <el-scrollbar class="tags-scroll">
      <div class="tags-list">
        <router-link
          v-for="tag in visited"
          :key="tag.path"
          :to="tag.fullPath"
          custom
          v-slot="{ navigate }"
        >
          <span
            class="tag-item"
            :class="{ active: isActive(tag) }"
            @click="navigate"
            @contextmenu.prevent="openMenu(tag, $event)"
          >
            <span class="tag-dot" v-if="isActive(tag)" />
            {{ tagTitle(tag) }}
            <el-icon
              v-if="!tag.affix"
              class="tag-close"
              @click.stop="closeTag(tag)"
            >
              <Close />
            </el-icon>
          </span>
        </router-link>
      </div>
    </el-scrollbar>

    <el-dropdown trigger="click" class="tags-actions" @command="handleCommand">
      <el-button text class="tool-btn">
        <el-icon><ArrowDown /></el-icon>
      </el-button>
      <template #dropdown>
        <el-dropdown-menu>
          <el-dropdown-item command="others">{{ t('common.close') }}</el-dropdown-item>
          <el-dropdown-item command="all">{{ t('common.closeAll') }}</el-dropdown-item>
        </el-dropdown-menu>
      </template>
    </el-dropdown>
  </div>
</template>

<script setup lang="ts">
import { watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { storeToRefs } from 'pinia'
import { useTagsStore, type TagView } from '@/store/tags'

const route = useRoute()
const router = useRouter()
const { t, te } = useI18n()
const tagsStore = useTagsStore()
const { visited } = storeToRefs(tagsStore)

function isActive(tag: TagView) {
  return tag.path === route.path
}

function tagTitle(tag: TagView) {
  return tag.i18nKey && te(tag.i18nKey) ? t(tag.i18nKey) : tag.title
}

function addCurrent() {
  if (route.name && route.name !== 'Layout') {
    tagsStore.addView(route)
  }
}

watch(() => route.path, addCurrent, { immediate: true })

function closeTag(tag: TagView) {
  const wasActive = isActive(tag)
  const remaining = tagsStore.removeView(tag.path)
  if (wasActive) {
    const last = remaining[remaining.length - 1]
    router.push(last ? last.fullPath : '/dashboard')
  }
}

function openMenu(tag: TagView, _e: MouseEvent) {
  // 右键快捷：跳转到该标签
  router.push(tag.fullPath)
}

function handleCommand(cmd: string) {
  if (cmd === 'others') {
    tagsStore.removeOthers(route.path)
  } else if (cmd === 'all') {
    tagsStore.removeAll()
    router.push('/dashboard')
  }
}
</script>

<style scoped>
.tags-view {
  display: flex;
  align-items: center;
  height: 40px;
  padding: 0 8px;
  background: var(--el-bg-color);
  border-bottom: 1px solid var(--el-border-color-light);
}
.tags-scroll {
  flex: 1;
  overflow: hidden;
  display: flex;
  align-items: center;
}
/* el-scrollbar 内部 wrap/view 默认 block，需穿透设为 flex 才能垂直居中 */
.tags-scroll :deep(.el-scrollbar__wrap) {
  display: flex;
  align-items: center;
}
.tags-scroll :deep(.el-scrollbar__view) {
  display: flex;
  align-items: center;
  height: 100%;
}
.tags-list {
  display: flex;
  align-items: center;
  gap: 6px;
  white-space: nowrap;
  height: 100%;
  padding: 0 4px;
}
.tag-item {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 28px;
  padding: 0 12px;
  font-size: 12px;
  cursor: pointer;
  border: 1px solid transparent;
  border-radius: 14px;
  color: var(--el-text-color-regular);
  background: transparent;
  transition: all 0.2s;
}
.tag-item:hover {
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
}
.tag-item.active {
  color: var(--el-color-primary);
  background: var(--el-color-primary-light-9);
  border-color: var(--el-color-primary-light-7);
  font-weight: 500;
}
.tag-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--el-color-primary);
}
.tag-close {
  border-radius: 50%;
  font-size: 12px;
  margin-left: 2px;
}
.tag-close:hover {
  background: var(--el-color-primary-light-8);
  color: var(--el-color-primary);
}
.tool-btn {
  height: 30px;
}
</style>
