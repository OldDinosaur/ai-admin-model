import { request } from '@/utils/request'
import { getToken } from '@/utils/auth'
import type { SysUser } from '@/types/models'

/** 更新个人资料 */
export function updateProfile(data: {
  nickname?: string
  email?: string
  phone?: string
  gender?: number
}) {
  return request<SysUser>({ url: '/profile/info', method: 'put', data })
}

/** 上传头像 */
export function uploadAvatar(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return request<SysUser>({ url: '/profile/avatar', method: 'post', data: formData })
}

/** 修改密码 */
export function changePassword(data: { oldPassword: string; newPassword: string }) {
  return request<void>({ url: '/profile/password', method: 'put', data })
}
