import { request, type PageResult } from '@/utils/request'
import type { OnlineUser, SysLoginLog, SysOperLog } from '@/types/models'

export function listOnline(keyword?: string) {
  return request<OnlineUser[]>({ url: '/monitor/online', method: 'post', data: { keyword } })
}

export function forceLogout(token: string) {
  return request<void>({ url: `/monitor/online/${token}`, method: 'delete' })
}

export function listLoginLogs(params: { current?: number; size?: number; username?: string; status?: number }) {
  return request<PageResult<SysLoginLog>>({ url: '/monitor/login-logs', method: 'post', data: params })
}

export function listOperLogs(params: { current?: number; size?: number; title?: string; status?: number }) {
  return request<PageResult<SysOperLog>>({ url: '/monitor/oper-logs', method: 'post', data: params })
}
