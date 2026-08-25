<template>
  <div class="err-wrap">
    <div class="err-code">404</div>
    <p class="err-desc">{{ t('error.notFound') }}</p>
    <el-button type="primary" @click="router.push('/')">{{ t('error.backHome') }}</el-button>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'

const router = useRouter()
const { t } = useI18n()
</script>

<style scoped>
.err-wrap {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
}
.err-code {
  font-size: 96px;
  font-weight: 800;
  color: var(--el-color-primary);
  line-height: 1;
}
.err-desc {
  font-size: 16px;
  color: var(--el-text-color-secondary);
  margin: 0 0 8px;
}
</style>
