<template>
  <div class="navbar">
    <div class="navbar__left">
      <el-icon
        v-if="showHamburger"
        class="hamburger"
        :size="20"
        @click="appStore.toggleSidebar()"
      >
        <Fold v-if="!collapsed" />
        <Expand v-else />
      </el-icon>

      <el-breadcrumb v-if="showBreadcrumb" separator="/" class="breadcrumb">
        <el-breadcrumb-item :to="{ path: '/dashboard' }">{{ t('navbar.home') }}</el-breadcrumb-item>
        <el-breadcrumb-item v-for="(item, idx) in breadcrumbs" :key="idx">
          {{ item }}
        </el-breadcrumb-item>
      </el-breadcrumb>
    </div>

    <div class="navbar__right">
      <el-tooltip :content="t('ai.assistant')" placement="bottom">
        <el-button text class="tool-btn" @click="aiStore.toggle()">
          <el-icon :size="18"><MagicStick /></el-icon>
        </el-button>
      </el-tooltip>

      <el-tooltip :content="t('navbar.fullscreen')" placement="bottom">
        <el-button text class="tool-btn" @click="toggleFullscreen">
          <el-icon :size="18">
            <FullScreen v-if="!isFullscreen" />
            <Aim v-else />
          </el-icon>
        </el-button>
      </el-tooltip>

      <lang-select />

      <el-tooltip :content="t('navbar.theme')" placement="bottom">
        <el-button text class="tool-btn" @click="emit('open-theme')">
          <el-icon :size="18"><Brush /></el-icon>
        </el-button>
      </el-tooltip>

      <el-dropdown trigger="click" @command="handleCommand">
        <div class="avatar-box">
          <el-avatar :size="30" :src="user.avatar">
            {{ nickname.charAt(0).toUpperCase() }}
          </el-avatar>
          <span class="avatar-name">{{ nickname }}</span>
          <el-icon><CaretBottom /></el-icon>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="profile">
              <el-icon><User /></el-icon>{{ t('navbar.profile') }}
            </el-dropdown-item>
            <el-dropdown-item divided command="logout">
              <el-icon><SwitchButton /></el-icon>{{ t('navbar.logout') }}
            </el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessageBox } from 'element-plus'
import { storeToRefs } from 'pinia'
import { useAppStore } from '@/store/app'
import { useUserStore } from '@/store/user'
import { useAiStore } from '@/store/ai'
import { usePermissionStore } from '@/store/permission'
import { resetRouter } from '@/router'
import LangSelect from './LangSelect.vue'

withDefaults(defineProps<{ showHamburger?: boolean; showBreadcrumb?: boolean }>(), {
  showHamburger: true,
  showBreadcrumb: true
})
const emit = defineEmits<{ (e: 'open-theme'): void }>()

const { t, te } = useI18n()
const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const userStore = useUserStore()
const aiStore = useAiStore()
const permStore = usePermissionStore()
const { user } = storeToRefs(userStore)

const collapsed = computed(() => appStore.sidebarCollapsed)
const nickname = computed(() => userStore.nickname)

const breadcrumbs = computed(() => {
  return route.matched
    .filter((r) => r.meta?.title && r.name !== 'Layout')
    .map((r) => {
      const key = r.meta?.i18nKey as string | undefined
      return key && te(key) ? t(key) : (r.meta?.title as string)
    })
})

// 全屏
const isFullscreen = ref(false)
function toggleFullscreen() {
  if (!document.fullscreenElement) {
    document.documentElement.requestFullscreen?.()
  } else {
    document.exitFullscreen?.()
  }
}
function onFsChange() {
  isFullscreen.value = !!document.fullscreenElement
}
onMounted(() => document.addEventListener('fullscreenchange', onFsChange))
onUnmounted(() => document.removeEventListener('fullscreenchange', onFsChange))

async function handleCommand(cmd: string) {
  if (cmd === 'profile') {
    router.push('/profile')
  } else if (cmd === 'logout') {
    await ElMessageBox.confirm(t('navbar.logoutConfirm'), t('common.tip'), { type: 'warning' })
    await userStore.logout()
    permStore.reset()
    resetRouter()
    router.push('/login')
  }
}
</script>

<style scoped>
.navbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 100%;
  padding: 0 12px;
}
.navbar__left {
  display: flex;
  align-items: center;
  gap: 12px;
}
.hamburger {
  cursor: pointer;
  color: var(--el-text-color-regular);
}
.navbar__right {
  display: flex;
  align-items: center;
  gap: 4px;
}
.tool-btn {
  height: 40px;
  padding: 0 8px;
}
.avatar-box {
  display: flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
  padding: 0 8px;
  height: 40px;
}
.avatar-name {
  font-size: 14px;
  color: var(--el-text-color-regular);
}
.el-dropdown-menu .el-icon {
  margin-right: 6px;
}
</style>
