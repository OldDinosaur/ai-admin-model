/**
 * 令牌本地存取。后端约定：请求头 Authorization: Bearer {token}
 */
const TOKEN_KEY = 'sys_token'

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token: string) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function removeToken() {
  localStorage.removeItem(TOKEN_KEY)
}
