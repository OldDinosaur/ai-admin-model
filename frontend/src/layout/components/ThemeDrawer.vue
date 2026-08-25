<template>
  <el-drawer v-model="visible" :title="t('theme.title')" size="300px" :append-to-body="true">
    <div class="theme-panel">
      <div class="theme-item">
        <span class="theme-item__label">{{ t('theme.primaryColor') }}</span>
        <el-color-picker
          :model-value="settings.primaryColor"
          :predefine="presetColors"
          @change="(v: any) => update({ primaryColor: v || '#7c5cfc' })"
        />
      </div>

      <div class="theme-item">
        <span class="theme-item__label">{{ t('theme.darkMode') }}</span>
        <el-switch
          :model-value="settings.dark"
          :active-action-icon="Moon"
          :inactive-action-icon="Sunny"
          @change="(v: any) => update({ dark: !!v })"
        />
      </div>

      <div class="theme-item column">
        <span class="theme-item__label">{{ t('theme.layout') }}</span>
        <el-radio-group
          :model-value="settings.layout"
          @change="(v: any) => update({ layout: v })"
        >
          <el-radio-button value="side">{{ t('theme.sideLayout') }}</el-radio-button>
          <el-radio-button value="top">{{ t('theme.topLayout') }}</el-radio-button>
        </el-radio-group>
      </div>

      <div class="theme-item column">
        <span class="theme-item__label">{{ t('theme.componentSize') }}</span>
        <el-radio-group
          :model-value="settings.size"
          @change="(v: any) => update({ size: v })"
        >
          <el-radio-button value="large">{{ t('theme.sizeLarge') }}</el-radio-button>
          <el-radio-button value="default">{{ t('theme.sizeDefault') }}</el-radio-button>
          <el-radio-button value="small">{{ t('theme.sizeSmall') }}</el-radio-button>
        </el-radio-group>
      </div>

      <div class="theme-item column">
        <span class="theme-item__label">{{ t('theme.language') }}</span>
        <el-radio-group
          :model-value="settings.language"
          @change="(v: any) => update({ language: v })"
        >
          <el-radio-button value="zh-CN">简体中文</el-radio-button>
          <el-radio-button value="en-US">English</el-radio-button>
        </el-radio-group>
      </div>

      <div class="theme-item">
        <span class="theme-item__label">{{ t('theme.showTags') }}</span>
        <el-switch
          :model-value="settings.showTags"
          @change="(v: any) => update({ showTags: !!v })"
        />
      </div>

      <el-divider />
      <el-alert :title="t('theme.tip')" type="info" :closable="false" show-icon />
      <el-button class="reset-btn" @click="appStore.resetSettings()">
        {{ t('theme.reset') }}
      </el-button>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { Moon, Sunny } from '@element-plus/icons-vue'
import { useI18n } from 'vue-i18n'
import { storeToRefs } from 'pinia'
import { useAppStore } from '@/store/app'
import type { AppSettings } from '@/store/app'

const props = defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{ (e: 'update:modelValue', v: boolean): void }>()

const { t } = useI18n()
const appStore = useAppStore()
const { settings } = storeToRefs(appStore)

const presetColors = [
  '#7c5cfc',
  '#409eff',
  '#67c23a',
  '#e6a23c',
  '#f56c6c',
  '#909399',
  '#722ed1',
  '#13c2c2',
  '#eb2f96'
]

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})

function update(patch: Partial<AppSettings>) {
  appStore.update(patch)
}
</script>

<style scoped>
.theme-panel {
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.theme-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.theme-item.column {
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
}
.theme-item__label {
  font-size: 14px;
  color: var(--el-text-color-regular);
}
.reset-btn {
  margin-top: 4px;
}
</style>
