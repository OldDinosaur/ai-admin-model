// 与后端实体对应的前端类型（宽松定义，字段多为可选，便于表单复用）

export interface SysUser {
  id?: number
  username?: string
  nickname?: string
  avatar?: string
  email?: string
  phone?: string
  gender?: number
  status?: number
  remark?: string
  tokenQuota?: number
  tokenUsed?: number
  roleIds?: number[]
  createTime?: string
  updateTime?: string
}

export interface SysRole {
  id?: number
  name?: string
  code?: string
  sort?: number
  status?: number
  dataScope?: number
  remark?: string
  menuIds?: number[]
  createTime?: string
}

export type MenuType = 'M' | 'C' | 'F'

export interface SysMenu {
  id?: number
  parentId?: number
  name?: string
  type?: MenuType
  path?: string
  component?: string
  perms?: string
  icon?: string
  sort?: number
  visible?: number
  keepAlive?: number
  i18nKey?: string
  children?: SysMenu[]
}

export interface SysI18n {
  id?: number
  lang?: string
  msgKey?: string
  msgValue?: string
  module?: string
  remark?: string
}

export interface SysAiModel {
  id?: number
  name?: string
  provider?: string
  baseUrl?: string
  apiKey?: string
  model?: string
  temperature?: number
  maxTokens?: number
  systemPrompt?: string
  enabled?: number
  isDefault?: number
  sort?: number
  createTime?: string
}

export interface SysAiTool {
  name?: string
  description?: string
  module?: string
  requiredPermission?: string
  write?: boolean
  enabled?: number
  sort?: number
  remark?: string
}

export interface SysAiAudit {
  id?: number
  userId?: number
  userName?: string
  conversationId?: number
  toolName?: string
  arguments?: string
  resultSummary?: string
  status?: number
  ip?: string
  isAiInitiated?: number
  model?: string
  createTime?: string
}

export interface SysAiConversation {
  id?: number
  userId?: number
  title?: string
  modelId?: number
  createTime?: string
}

export interface SysAiMessage {
  id?: number
  conversationId?: number
  role?: string
  content?: string
  tokens?: number
  createTime?: string
}

export interface DemoNotice {
  id?: number
  title?: string
  content?: string
  type?: number
  status?: number
  createTime?: string
  updateTime?: string
}

export interface DemoCustomer {
  id?: number
  name?: string
  contactPerson?: string
  phone?: string
  email?: string
  company?: string
  address?: string
  level?: number
  status?: number
  remark?: string
  createTime?: string
  updateTime?: string
}

export interface DemoCustomerAttachment {
  id?: number
  customerId?: number
  fileName?: string
  filePath?: string
  fileSize?: number
  mimeType?: string
  createTime?: string
  updateTime?: string
}

export interface OnlineUser {
  token?: string
  userId?: number
  username?: string
  nickname?: string
  ip?: string
  browser?: string
  os?: string
  loginTime?: number
}

export interface SysLoginLog {
  id?: number
  username?: string
  ip?: string
  location?: string
  browser?: string
  os?: string
  status?: number
  msg?: string
  loginTime?: string
}

export interface SysOperLog {
  id?: number
  title?: string
  method?: string
  requestMethod?: string
  operName?: string
  operUrl?: string
  operIp?: string
  operParam?: string
  jsonResult?: string
  status?: number
  errorMsg?: string
  operTime?: string
}

export interface UserInfo {
  user: SysUser
  roles: string[]
  permissions: string[]
}

export interface Captcha {
  key: string
  img: string
  enabled: boolean
}
