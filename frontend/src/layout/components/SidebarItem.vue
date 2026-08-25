<template>
  <!-- 目录：有子菜单 -->
  <el-sub-menu v-if="isDir" :index="resolvePath">
    <template #title>
      <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
      <span>{{ title }}</span>
    </template>
    <sidebar-item
      v-for="child in visibleChildren"
      :key="child.id"
      :item="child"
      :base-path="resolvePath"
    />
  </el-sub-menu>

  <!-- 菜单项 -->
  <el-menu-item v-else :index="resolvePath">
    <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
    <template #title>{{ title }}</template>
  </el-menu-item>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { SysMenu } from '@/types/models'

const props = defineProps<{ item: SysMenu; basePath?: string }>()
const { t, te } = useI18n()

function joinPath(parent: string, child?: string): string {
  const c = child || ''
  if (c.startsWith('/')) return c
  if (!parent) return '/' + c
  return `${parent.replace(/\/$/, '')}/${c}`
}

const visibleChildren = computed(() =>
  (props.item.children || []).filter((c) => c.type !== 'F' && c.visible !== 0)
)

const isDir = computed(() => props.item.type === 'M' && visibleChildren.value.length > 0)

const resolvePath = computed(() => joinPath(props.basePath || '', props.item.path))

const title = computed(() => {
  const key = props.item.i18nKey
  if (key && te(key)) return t(key)
  return props.item.name || ''
})
</script>
