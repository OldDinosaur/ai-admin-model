import { request, type PageResult } from '@/utils/request'
import type { DemoNotice, DemoCustomer, DemoCustomerAttachment } from '@/types/models'

/** 公告分页查询条件 */
export interface NoticeQuery {
  current?: number
  size?: number
  keyword?: string
  status?: number
  type?: number
}

export function listNotices(params: NoticeQuery) {
  return request<PageResult<DemoNotice>>({ url: '/demo/notices/page', method: 'post', data: params })
}

export function getNotice(id: number) {
  return request<DemoNotice>({ url: `/demo/notices/${id}`, method: 'post' })
}

export function addNotice(data: DemoNotice) {
  return request<void>({ url: '/demo/notices', method: 'post', data })
}

export function updateNotice(data: DemoNotice) {
  return request<void>({ url: '/demo/notices', method: 'put', data })
}

export function deleteNotice(id: number) {
  return request<void>({ url: `/demo/notices/${id}`, method: 'delete' })
}

/** 导出 CSV。后端写二进制流，request.ts 对 blob 直接放行，故此处拿到的是 Blob。 */
export function exportNotices(params: NoticeQuery) {
  return request<Blob>({ url: '/demo/notices/export', method: 'post', data: params, responseType: 'blob' })
}

// ============================================================
//  客户管理 API
// ============================================================

/** 客户分页查询条件 */
export interface CustomerQuery {
  current?: number
  size?: number
  keyword?: string
  status?: number
  level?: number
}

export function listCustomers(params: CustomerQuery) {
  return request<PageResult<DemoCustomer>>({ url: '/demo/customers/page', method: 'post', data: params })
}

export function getCustomer(id: number) {
  return request<DemoCustomer>({ url: `/demo/customers/${id}`, method: 'post' })
}

export function addCustomer(data: DemoCustomer) {
  return request<void>({ url: '/demo/customers', method: 'post', data })
}

export function updateCustomer(data: DemoCustomer) {
  return request<void>({ url: '/demo/customers', method: 'put', data })
}

export function deleteCustomer(id: number) {
  return request<void>({ url: `/demo/customers/${id}`, method: 'delete' })
}

/** 导出客户 CSV */
export function exportCustomers(params: CustomerQuery) {
  return request<Blob>({ url: '/demo/customers/export', method: 'post', data: params, responseType: 'blob' })
}

/** 导入客户 CSV（不要手动设置 Content-Type，axios 使用 FormData 时自动添加 boundary） */
export function importCustomers(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return request<{ total: number; success: number; skipped: number }>({
    url: '/demo/customers/import',
    method: 'post',
    data: formData
  })
}

// ============================================================
//  客户附件 API
// ============================================================

/** 查询客户附件列表 */
export function listAttachments(customerId: number) {
  return request<DemoCustomerAttachment[]>({ url: `/demo/customers/${customerId}/attachments`, method: 'get' })
}

/** 保存客户附件记录（文件已通过统一上传接口上传，此处只保存记录） */
export function saveAttachment(customerId: number, data: Partial<DemoCustomerAttachment>) {
  return request<DemoCustomerAttachment>({
    url: `/demo/customers/${customerId}/attachments`,
    method: 'post',
    data
  })
}

/** 删除客户附件 */
export function deleteAttachment(attId: number) {
  return request<void>({ url: `/demo/customers/attachments/${attId}`, method: 'delete' })
}

/** 附件下载地址（统一下载接口，用 fetch + blob 下载） */
export function attachmentDownloadUrl(filePath: string) {
  return `/api/common/download?path=${encodeURIComponent(filePath)}`
}
