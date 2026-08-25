import type { App, Directive } from 'vue'
import { useUserStore } from '@/store/user'

/**
 * v-hasPermi="'system:user:add'" 或 v-hasPermi="['a','b']"
 * 无权限时移除元素。注意：仅用于隐藏 UI，真正的权限边界在后端。
 */
const hasPermi: Directive = {
  mounted(el: HTMLElement, binding) {
    const value = binding.value
    if (!value) return
    const userStore = useUserStore()
    const perms = Array.isArray(value) ? value : [value]
    const ok = perms.some((p: string) => userStore.hasPermission(p))
    if (!ok) {
      el.parentNode?.removeChild(el)
    }
  }
}

/** v-hasRole="'admin'" 或 v-hasRole="['admin','common']" */
const hasRole: Directive = {
  mounted(el: HTMLElement, binding) {
    const value = binding.value
    if (!value) return
    const userStore = useUserStore()
    const roles = Array.isArray(value) ? value : [value]
    const ok = roles.some((r: string) => userStore.hasRole(r))
    if (!ok) {
      el.parentNode?.removeChild(el)
    }
  }
}

export function setupDirectives(app: App) {
  app.directive('hasPermi', hasPermi)
  app.directive('hasRole', hasRole)
}
