import { defineStore } from 'pinia'
import { getSetting, saveSetting } from '@/api/setting'
import { applyDark, applyPrimaryColor } from '@/utils/theme'

export type LayoutMode = 'side' | 'top'
export type SizeMode = 'default' | 'large' | 'small'
export type Language = 'zh-CN' | 'en-US'

export interface AppSettings {
  primaryColor: string
  dark: boolean
  layout: LayoutMode
  size: SizeMode
  showTags: boolean
  language: Language
}

const DEFAULT_SETTINGS: AppSettings = {
  primaryColor: '#7c5cfc',
  dark: false,
  layout: 'side',
  size: 'default',
  showTags: true,
  language: 'zh-CN'
}

const LS_KEY = 'sys_app_settings'
const LANG_KEY = 'sys_lang'

function readLocal(): AppSettings {
  try {
    const raw = localStorage.getItem(LS_KEY)
    if (raw) {
      return { ...DEFAULT_SETTINGS, ...JSON.parse(raw) }
    }
  } catch {
    /* ignore */
  }
  return { ...DEFAULT_SETTINGS }
}

export const useAppStore = defineStore('app', {
  state: () => ({
    settings: readLocal(),
    sidebarCollapsed: false,
    // 是否已从后端加载过设置，避免登录后重复覆盖
    serverLoaded: false
  }),
  getters: {
    language: (state) => state.settings.language,
    primaryColor: (state) => state.settings.primaryColor,
    isDark: (state) => state.settings.dark,
    layout: (state) => state.settings.layout,
    size: (state) => state.settings.size,
    showTags: (state) => state.settings.showTags
  },
  actions: {
    /** 应用当前设置到 DOM（主色 + 暗黑）。 */
    applyTheme() {
      applyPrimaryColor(this.settings.primaryColor, this.settings.dark)
      applyDark(this.settings.dark)
      localStorage.setItem(LANG_KEY, this.settings.language)
    },
    persistLocal() {
      localStorage.setItem(LS_KEY, JSON.stringify(this.settings))
      localStorage.setItem(LANG_KEY, this.settings.language)
    },
    /** 更新部分设置并即时生效；persistServer=true 时同步到后端。 */
    async update(patch: Partial<AppSettings>, persistServer = true) {
      this.settings = { ...this.settings, ...patch }
      this.applyTheme()
      this.persistLocal()
      if (persistServer) {
        // 后端保存失败不影响本地体验
        saveSetting({ ...this.settings }).catch(() => {})
      }
    },
    toggleSidebar() {
      this.sidebarCollapsed = !this.sidebarCollapsed
    },
    resetSettings() {
      this.update({ ...DEFAULT_SETTINGS })
    },
    /** 登录后从后端加载用户设置并合并。 */
    async loadFromServer() {
      try {
        const remote = await getSetting()
        if (remote && Object.keys(remote).length > 0) {
          this.settings = { ...this.settings, ...(remote as Partial<AppSettings>) }
          this.applyTheme()
          this.persistLocal()
        }
      } catch {
        /* 未登录或无设置时忽略 */
      } finally {
        this.serverLoaded = true
      }
    }
  }
})
