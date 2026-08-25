import { request } from '@/utils/request'
import type { Captcha, SysMenu, UserInfo } from '@/types/models'

export interface LoginData {
  username: string
  password: string
  captchaKey?: string
  captchaCode?: string
}

/** 获取图形验证码（保持 GET：浏览器可直接缓存/展示，无查询条件泄露风险） */
export function getCaptcha() {
  return request<Captcha>({ url: '/auth/captcha', method: 'get' })
}

/** 登录，返回 token */
export function login(data: LoginData) {
  return request<{ token: string }>({ url: '/auth/login', method: 'post', data })
}

/** 当前用户信息（含角色/权限） */
export function getInfo() {
  return request<UserInfo>({ url: '/auth/getInfo', method: 'post' })
}

/** 当前用户可访问的动态路由（菜单树） */
export function getRouters() {
  return request<SysMenu[]>({ url: '/auth/getRouters', method: 'post' })
}

/** 登出 */
export function logout() {
  return request<void>({ url: '/auth/logout', method: 'post' })
}
