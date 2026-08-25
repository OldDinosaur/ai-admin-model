<template>
  <el-menu
    :default-active="activeMenu"
    mode="horizontal"
    :ellipsis="false"
    router
    class="top-menu"
  >
    <sidebar-item v-for="menu in menus" :key="menu.id" :item="menu" base-path="" />
  </el-menu>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import { usePermissionStore } from '@/store/permission'
import SidebarItem from './SidebarItem.vue'

const route = useRoute()
const permStore = usePermissionStore()
const { menus } = storeToRefs(permStore)

const activeMenu = computed(() => (route.meta?.activeMenu as string) || route.path)
</script>

<style scoped>
.top-menu {
  flex: 1;
  border-bottom: none !important;
}
</style>
