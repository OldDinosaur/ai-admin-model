import { request, type PageResult } from '@/utils/request'
import type { SysUser } from '@/types/models'

export interface UserQuery {
  current?: number
  size?: number
  keyword?: string
  status?: number
}

export function listUsers(params: UserQuery) {
  return request<PageResult<SysUser>>({ url: '/system/users/page', method: 'post', data: params })
}

export function getUser(id: number) {
  return request<SysUser>({ url: `/system/users/${id}`, method: 'post' })
}

export function addUser(data: SysUser & { password?: string }) {
  return request<void>({ url: '/system/users', method: 'post', data })
}

export function updateUser(data: SysUser) {
  return request<void>({ url: '/system/users', method: 'put', data })
}

export function deleteUser(id: number) {
  return request<void>({ url: `/system/users/${id}`, method: 'delete' })
}

export function resetUserPassword(id: number, password: string) {
  return request<void>({ url: `/system/users/${id}/password`, method: 'put', data: { password } })
}

export function changeUserStatus(id: number, status: number) {
  return request<void>({ url: `/system/users/${id}/status`, method: 'put', params: { status } })
}
