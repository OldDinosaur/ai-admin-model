import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import 'element-plus/theme-chalk/dark/css-vars.css'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import pinia from './store'
import { i18n } from './locales'
import { setupDirectives } from './directive/permission'
import { useAppStore } from './store/app'
import '@/styles/index.scss'

const app = createApp(App)

app.use(pinia)
app.use(router)
app.use(i18n)
app.use(ElementPlus)

// 全量注册 Element Plus 图标（菜单图标按名称使用）
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component as any)
}

setupDirectives(app)

// 挂载前应用已保存的主题（主色/暗黑），避免闪烁
useAppStore(pinia).applyTheme()

app.mount('#app')
