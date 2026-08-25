import axios, { type AxiosInstance, type AxiosRequestConfig, type InternalAxiosRequestConfig } from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getToken, removeToken } from './auth'

/** 后端统一响应体。 */
export interface ApiResult<T = any> {
  code: number
  msg: string
  data: T
}

/** 分页返回结构（PageResult）。 */
export interface PageResult<T = any> {
  records: T[]
  total: number
  current: number
  size: number
}

const SUCCESS_CODE = 200

// 是否已经弹出登录失效提示，避免并发请求重复弹窗
let logoutNotified = false

const service: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 30000
})

service.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {
    const token = getToken()
    if (token && config.headers) {
      config.headers['Authorization'] = 'Bearer ' + token
    }
    // 透传当前语言，便于后端返回对应语言的提示
    const lang = localStorage.getItem('sys_lang')
    if (lang && config.headers) {
      config.headers['Accept-Language'] = lang
    }
    return config
  },
  (error) => Promise.reject(error)
)

service.interceptors.response.use(
  (response) => {
    const res = response.data as ApiResult
    // 二进制流（如导出）直接放行
    if (response.request?.responseType === 'blob' || response.config.responseType === 'blob') {
      return response.data
    }
    if (res.code === SUCCESS_CODE) {
      return res.data
    }
    // 401 未登录 / 会话失效
    if (res.code === 401) {
      handleUnauthorized()
      return Promise.reject(new Error(res.msg || '登录状态已失效'))
    }
    ElMessage.error(res.msg || '请求失败')
    return Promise.reject(new Error(res.msg || '请求失败'))
  },
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      handleUnauthorized()
    } else {
      const msg = error.response?.data?.msg || error.message || '网络异常，请稍后重试'
      ElMessage.error(msg)
    }
    return Promise.reject(error)
  }
)

function handleUnauthorized() {
  if (logoutNotified) return
  logoutNotified = true
  ElMessageBox.confirm('登录状态已失效，请重新登录', '提示', {
    confirmButtonText: '重新登录',
    cancelButtonText: '取消',
    type: 'warning'
  })
    .then(() => {
      redirectToLogin()
    })
    .catch(() => {
      logoutNotified = false
    })
}

function redirectToLogin() {
  removeToken()
  logoutNotified = false
  const redirect = encodeURIComponent(location.hash.replace(/^#/, '') || '/')
  location.href = `${location.origin}${location.pathname}#/login?redirect=${redirect}`
  location.reload()
}

/** 泛型化封装，直接拿到 data。 */
export function request<T = any>(config: AxiosRequestConfig): Promise<T> {
  return service.request<any, T>(config)
}

export default service
