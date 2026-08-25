import { request } from '@/utils/request'

/** 获取当前用户个性化设置 */
export function getSetting() {
  return request<Record<string, any>>({ url: '/setting', method: 'post' })
}

/** 保存当前用户个性化设置 */
export function saveSetting(settings: Record<string, any>) {
  return request<void>({ url: '/setting', method: 'put', data: settings })
}
