<template>
  <div class="logo" :class="{ 'is-collapsed': collapsed }">
    <div class="logo__mark">
      <svg viewBox="0 0 32 32" class="logo__svg" fill="none">
        <rect x="2" y="2" width="28" height="28" rx="7" :fill="collapsed ? 'var(--brand-primary)' : 'rgba(124,92,252,0.15)'" />
        <path d="M16 7L25 21H7L16 7Z" fill="var(--brand-primary)" />
        <circle cx="16" cy="17" r="2.5" fill="#fff" />
      </svg>
    </div>
    <transition name="logo-fade">
      <span v-show="!collapsed" class="logo__title">{{ title }}</span>
    </transition>
  </div>
</template>

<script setup lang="ts">
defineProps<{ collapsed?: boolean }>()
const title = import.meta.env.VITE_APP_TITLE || '后台管理系统'
</script>

<style scoped>
.logo {
  height: var(--app-header-height);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  overflow: hidden;
  white-space: nowrap;
  border-bottom: 1px solid var(--sidebar-divider);
  flex-shrink: 0;
}
.logo.is-collapsed {
  justify-content: center;
  padding: 0;
}
.logo__mark {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
}
.logo__svg {
  width: 26px;
  height: 26px;
}
.logo__title {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--sidebar-text-hover);
}
.logo-fade-enter-active,
.logo-fade-leave-active {
  transition: opacity 0.2s;
}
.logo-fade-enter-from,
.logo-fade-leave-to {
  opacity: 0;
}
</style>
