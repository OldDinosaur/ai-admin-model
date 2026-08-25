import { createRouter, createWebHashHistory, type RouteRecordRaw } from 'vue-router'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import Layout from '@/layout/index.vue'
import { getToken } from '@/utils/auth'
import { useUserStore } from '@/store/user'
import { usePermissionStore } from '@/store/permission'
import { useAppStore } from '@/store/app'

NProgress.configure({ showSpinner: false })

/** 静态路由：所有人可见/无需权限的路由。 */
export const constantRoutes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { hidden: true, title: '登录' }
  },
  {
    path: '/404',
    name: 'NotFound',
    component: () => import('@/views/error/404.vue'),
    meta: { hidden: true, title: '404' }
  },
  {
    path: '/',
    name: 'Layout',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '仪表盘', icon: 'HomeFilled', affix: true, i18nKey: 'menu.dashboard' }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/profile/index.vue'),
        meta: { title: '个人中心', hidden: true, i18nKey: 'menu.profile' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes: constantRoutes,
  scrollBehavior: () => ({ top: 0 })
})

const whiteList = ['/login', '/404']

// 记录动态添加的路由，便于登出时清理
let dynamicRemovers: Array<() => void> = []

export function resetRouter() {
  dynamicRemovers.forEach((remove) => remove())
  dynamicRemovers = []
}

router.beforeEach(async (to, _from, next) => {
  NProgress.start()
  const hasToken = getToken()

  if (!hasToken) {
    if (whiteList.includes(to.path)) {
      next()
    } else {
      next(`/login?redirect=${encodeURIComponent(to.fullPath)}`)
      NProgress.done()
    }
    return
  }

  // 已登录，访问登录页则跳首页
  if (to.path === '/login') {
    next({ path: '/' })
    NProgress.done()
    return
  }

  const permStore = usePermissionStore()
  if (permStore.routesLoaded) {
    next()
    return
  }

  // 首次进入：加载用户信息 + 动态路由 + 个性化设置
  try {
    const userStore = useUserStore()
    await userStore.loadInfo()
    // 后端个性化设置（主题/语言）异步加载，不阻塞路由
    useAppStore().loadFromServer()
    const routes = await permStore.generateRoutes()
    routes.forEach((route) => {
      dynamicRemovers.push(router.addRoute('Layout', route))
    })
    // 兜底 404（放在动态路由之后添加，避免过早匹配）
    dynamicRemovers.push(
      router.addRoute({ path: '/:pathMatch(.*)*', redirect: '/404', meta: { hidden: true } })
    )
    next({ ...to, replace: true })
  } catch (err) {
    console.error('[router] 初始化用户路由失败', err)
    useUserStore().resetState()
    permStore.reset()
    next(`/login?redirect=${encodeURIComponent(to.fullPath)}`)
    NProgress.done()
  }
})

router.afterEach(() => {
  NProgress.done()
})

export default router
