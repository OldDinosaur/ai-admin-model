import { createI18n } from 'vue-i18n'
import zhCN from './zh-CN'
import enUS from './en-US'
import { loadMessages } from '@/api/i18n'

export type AppLocale = 'zh-CN' | 'en-US'

const savedLang = (localStorage.getItem('sys_lang') as AppLocale) || 'zh-CN'

export const i18n = createI18n({
  legacy: false,
  globalInjection: true,
  locale: savedLang,
  fallbackLocale: 'zh-CN',
  messages: {
    'zh-CN': zhCN,
    'en-US': enUS
  },
  // 后端返回的扁平 key 与本地嵌套 key 并存，缺失时回退不告警
  missingWarn: false,
  fallbackWarn: false
})

/** 把后端扁平 key（menu.user）转成嵌套结构，便于 $t('menu.user') 访问。 */
function unflatten(flat: Record<string, string>): Record<string, any> {
  const result: Record<string, any> = {}
  for (const key of Object.keys(flat)) {
    const parts = key.split('.')
    let node = result
    for (let i = 0; i < parts.length - 1; i++) {
      if (typeof node[parts[i]] !== 'object' || node[parts[i]] === null) {
        node[parts[i]] = {}
      }
      node = node[parts[i]]
    }
    node[parts[parts.length - 1]] = flat[key]
  }
  return result
}

/** 运行时合并后端可维护文案（后端优先，覆盖本地基座同名 key）。 */
export async function loadRemoteMessages(lang: AppLocale) {
  try {
    const remote = await loadMessages(lang)
    if (remote && Object.keys(remote).length > 0) {
      i18n.global.mergeLocaleMessage(lang, unflatten(remote))
    }
  } catch {
    /* 后端不可用时静默，使用本地基座文案 */
  }
}

export function setI18nLanguage(lang: AppLocale) {
  ;(i18n.global.locale as any).value = lang
  localStorage.setItem('sys_lang', lang)
  document.querySelector('html')?.setAttribute('lang', lang)
}
