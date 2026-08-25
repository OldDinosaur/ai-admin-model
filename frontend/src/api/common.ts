import { request } from '@/utils/request'

/** 统一上传返回结果 */
export interface UploadResult {
  fileName: string
  filePath: string
  fileSize: number
  mimeType: string
}

/**
 * 统一文件上传接口。所有业务模块复用此函数上传文件，
 * 拿到 filePath 后再各自保存业务附件记录。
 *
 * 注意：不要手动设置 Content-Type，axios 使用 FormData 时会自动设置 multipart/form-data + boundary
 */
export function uploadFile(file: File, dir = 'common') {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('dir', dir)
  return request<UploadResult>({
    url: '/common/upload',
    method: 'post',
    data: formData
    // 不设置 headers['Content-Type']，让 axios 自动添加 boundary
  })
}

/** 统一文件下载地址（拼接 URL，用 fetch + blob 下载） */
export function fileDownloadUrl(filePath: string) {
  return `/api/common/download?path=${encodeURIComponent(filePath)}`
}

/** 统一文件下载（返回 Blob） */
export function downloadFile(filePath: string) {
  return request<Blob>({
    url: '/common/download',
    method: 'get',
    params: { path: filePath },
    responseType: 'blob'
  })
}

/** 统一文件删除 */
export function deleteFile(filePath: string) {
  return request<void>({
    url: '/common/file',
    method: 'delete',
    params: { path: filePath }
  })
}
