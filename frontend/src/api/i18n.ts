import { request, type PageResult } from '@/utils/request'
import type { SysI18n } from '@/types/models'

/** 公开：加载某语言的全部文案（前端启动时调用） */
export function loadMessages(lang: string) {
  return request<Record<string, string>>({ url: '/i18n/messages', method: 'post', data: { lang } })
}

export function listI18n(params: { current?: number; size?: number; lang?: string; keyword?: string }) {
  return request<PageResult<SysI18n>>({ url: '/i18n/manage/page', method: 'post', data: params })
}

export function addI18n(data: SysI18n) {
  return request<void>({ url: '/i18n/manage', method: 'post', data })
}

export function updateI18n(data: SysI18n) {
  return request<void>({ url: '/i18n/manage', method: 'put', data })
}

export function deleteI18n(id: number) {
  return request<void>({ url: `/i18n/manage/${id}`, method: 'delete' })
}
