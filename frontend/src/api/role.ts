import { request, type PageResult } from '@/utils/request'
import type { SysRole } from '@/types/models'

export function listRoles(params: { current?: number; size?: number; keyword?: string }) {
  return request<PageResult<SysRole>>({ url: '/system/roles/page', method: 'post', data: params })
}

/** 全部角色（下拉用） */
export function listAllRoles() {
  return request<SysRole[]>({ url: '/system/roles/all', method: 'post' })
}

export function getRole(id: number) {
  return request<SysRole>({ url: `/system/roles/${id}`, method: 'post' })
}

export function addRole(data: SysRole) {
  return request<void>({ url: '/system/roles', method: 'post', data })
}

export function updateRole(data: SysRole) {
  return request<void>({ url: '/system/roles', method: 'put', data })
}

export function deleteRole(id: number) {
  return request<void>({ url: `/system/roles/${id}`, method: 'delete' })
}
