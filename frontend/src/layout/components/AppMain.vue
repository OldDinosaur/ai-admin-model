<template>
  <section class="app-main">
    <router-view v-slot="{ Component, route }">
      <transition name="fade-transform" mode="out-in">
        <component :is="Component" :key="route.path" />
      </transition>
    </router-view>
  </section>
</template>

<script setup lang="ts"></script>

<style scoped>
.app-main {
  flex: 1;
  overflow: auto;
  background: var(--el-bg-color-page);
}
</style>
