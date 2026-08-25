import { defineStore } from 'pinia'
import type { RouteRecordRaw } from 'vue-router'
import { getRouters } from '@/api/auth'
import type { SysMenu } from '@/types/models'

// 加载 views 下所有页面组件，按 component 字段动态匹配。
// 用相对当前文件的 glob（Vite 官方推荐）：绝对路径 '/src/views' 在 Windows 生产构建下
// 会被 rollup 误拼成非法物理路径导致 build 失败，相对路径 dev/build 均稳定。
const viewModules = import.meta.glob('../views/**/*.vue')

function resolveComponent(component?: string) {
  if (!component) return undefined
  const key = `../views/${component}.vue`
  return viewModules[key]
}

function joinPath(parent: string, child?: string): string {
  const c = child || ''
  if (c.startsWith('/')) return c
  if (!parent) return '/' + c
  return `${parent.replace(/\/$/, '')}/${c}`
}

function toRouteName(fullPath: string): string {
  const parts = fullPath.split('/').filter(Boolean)
  return parts
    .map((p) => p.charAt(0).toUpperCase() + p.slice(1))
    .join('') || 'Index'
}

function buildRoutes(menus: SysMenu[], parentPath = ''): RouteRecordRaw[] {
  const routes: RouteRecordRaw[] = []
  for (const m of menus) {
    if (m.type === 'F') continue
    const full = joinPath(parentPath, m.path)
    if (m.type === 'M') {
      if (m.children && m.children.length) {
        routes.push(...buildRoutes(m.children, full))
      }
      continue
    }
    // 类型 C：真实页面
    const component = resolveComponent(m.component)
    if (!component) {
      // 没有对应视图文件时跳过，避免路由加载失败（并给出提示）
      console.warn(`[permission] 未找到菜单对应的视图组件: ${m.component}`)
      continue
    }
    routes.push({
      path: full,
      name: toRouteName(full),
      component,
      meta: {
        title: m.name,
        icon: m.icon,
        i18nKey: m.i18nKey,
        keepAlive: m.keepAlive === 1,
        menuId: m.id,
        hidden: m.visible === 0
      }
    } as RouteRecordRaw)
  }
  return routes
}

export const usePermissionStore = defineStore('permission', {
  state: () => ({
    // 侧边栏渲染用的原始菜单树
    menus: [] as SysMenu[],
    routesLoaded: false
  }),
  actions: {
    async generateRoutes(): Promise<RouteRecordRaw[]> {
      const menus = await getRouters()
      // 仅保留可见的目录/菜单用于侧边栏
      this.menus = filterVisible(menus || [])
      const routes = buildRoutes(menus || [])
      this.routesLoaded = true
      return routes
    },
    reset() {
      this.menus = []
      this.routesLoaded = false
    }
  }
})

function filterVisible(menus: SysMenu[]): SysMenu[] {
  return menus
    .filter((m) => m.type !== 'F' && m.visible !== 0)
    .map((m) => ({
      ...m,
      children: m.children ? filterVisible(m.children) : []
    }))
}
