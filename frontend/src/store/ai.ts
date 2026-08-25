import { defineStore } from 'pinia'

export const useAiStore = defineStore('ai', {
  state: () => ({
    // AI 助手面板是否展开
    panelVisible: false,
    // 当前选择的模型（不选则由后端用默认模型）
    modelId: undefined as number | undefined
  }),
  actions: {
    toggle() {
      this.panelVisible = !this.panelVisible
    },
    open() {
      this.panelVisible = true
    },
    close() {
      this.panelVisible = false
    }
  }
})
