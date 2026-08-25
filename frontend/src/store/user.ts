import { defineStore } from 'pinia'
import { getInfo, login as loginApi, logout as logoutApi, type LoginData } from '@/api/auth'
import { getToken, removeToken, setToken } from '@/utils/auth'
import type { SysUser } from '@/types/models'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: getToken(),
    user: {} as SysUser,
    roles: [] as string[],
    permissions: [] as string[]
  }),
  getters: {
    isAdmin: (state) => state.roles.includes('admin'),
    nickname: (state) => state.user?.nickname || state.user?.username || ''
  },
  actions: {
    async login(data: LoginData) {
      const res = await loginApi(data)
      this.token = res.token
      setToken(res.token)
      return res
    },
    async loadInfo() {
      const info = await getInfo()
      this.user = info.user || {}
      this.roles = info.roles || []
      this.permissions = info.permissions || []
      return info
    },
    /** 更新本地用户信息（头像/昵称等变更后同步） */
    updateUser(patch: Partial<SysUser>) {
      this.user = { ...this.user, ...patch }
    },
    /** 是否拥有权限（前端仅用于隐藏 UI，真正边界在后端）。 */
    hasPermission(perm: string): boolean {
      if (!perm) return true
      if (this.permissions.includes('*:*:*')) return true
      return this.permissions.includes(perm)
    },
    hasRole(role: string): boolean {
      return this.roles.includes('admin') || this.roles.includes(role)
    },
    resetState() {
      this.token = ''
      this.user = {}
      this.roles = []
      this.permissions = []
      removeToken()
    },
    async logout() {
      try {
        await logoutApi()
      } catch {
        /* 忽略后端登出异常，前端照常清理 */
      }
      this.resetState()
    }
  }
})
