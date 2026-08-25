import { request } from '@/utils/request'
import type { SysMenu } from '@/types/models'

/** 菜单树（含按钮） */
export function menuTree() {
  return request<SysMenu[]>({ url: '/system/menus/tree', method: 'post' })
}

/** 全部菜单（扁平，分配权限用） */
export function listMenus() {
  return request<SysMenu[]>({ url: '/system/menus/list', method: 'post' })
}

export function getMenu(id: number) {
  return request<SysMenu>({ url: `/system/menus/${id}`, method: 'post' })
}

export function addMenu(data: SysMenu) {
  return request<void>({ url: '/system/menus', method: 'post', data })
}

export function updateMenu(data: SysMenu) {
  return request<void>({ url: '/system/menus', method: 'put', data })
}

export function deleteMenu(id: number) {
  return request<void>({ url: `/system/menus/${id}`, method: 'delete' })
}
