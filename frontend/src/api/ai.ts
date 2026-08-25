import { request, type PageResult } from '@/utils/request'
import { getToken } from '@/utils/auth'
import type { SysAiAudit, SysAiConversation, SysAiMessage, SysAiModel, SysAiTool } from '@/types/models'

// ---------------- 模型配置 ----------------
export function listModels(params: { current?: number; size?: number; keyword?: string }) {
  return request<PageResult<SysAiModel>>({ url: '/ai/models/page', method: 'post', data: params })
}

/** 启用模型列表（供对话切换，仅需登录） */
export function listEnabledModels() {
  return request<SysAiModel[]>({ url: '/ai/models/enabled', method: 'post' })
}

export function getModel(id: number) {
  return request<SysAiModel>({ url: `/ai/models/${id}`, method: 'post' })
}

export function addModel(data: SysAiModel) {
  return request<void>({ url: '/ai/models', method: 'post', data })
}

export function updateModel(data: SysAiModel) {
  return request<void>({ url: '/ai/models', method: 'put', data })
}

export function setDefaultModel(id: number) {
  return request<void>({ url: `/ai/models/${id}/default`, method: 'put' })
}

export function changeModelEnabled(id: number, enabled: number) {
  return request<void>({ url: `/ai/models/${id}/enabled`, method: 'put', params: { enabled } })
}

export function deleteModel(id: number) {
  return request<void>({ url: `/ai/models/${id}`, method: 'delete' })
}

/** 测试模型连通性（返回真实 token 用量 + 模型上下文窗口） */
export function testModel(id: number) {
  return request<{ content: string; reasoning: string; promptTokens: number; completionTokens: number; totalTokens: number; contextWindow: number }>({ url: `/ai/models/${id}/test`, method: 'post' })
}

/** 测试未保存的模型配置（弹窗内直接测试） */
export function testDraftModel(data: { id?: number; provider?: string; baseUrl?: string; apiKey?: string; model?: string; temperature?: number }) {
  return request<{ content: string; reasoning: string; promptTokens: number; completionTokens: number; totalTokens: number; contextWindow: number }>({ url: '/ai/models/test', method: 'post', data })
}

/** 查询供应商可用模型列表（GET /v1/models） */
export function listRemoteModels(data: { baseUrl?: string; apiKey?: string }) {
  return request<string>({ url: '/ai/models/remote-models', method: 'post', data })
}

/** 查询供应商账户余额（Kimi/Moonshot） */
export function queryModelBalance(data: { baseUrl?: string; apiKey?: string }) {
  return request<string>({ url: '/ai/models/balance', method: 'post', data })
}

// ---------------- 工具管理 ----------------
/** 工具列表（合并代码定义与开关配置） */
export function listTools() {
  return request<SysAiTool[]>({ url: '/ai/tools', method: 'post' })
}

/** 启用/停用某个工具（禁用后 AI 立即不可调用） */
export function changeToolEnabled(name: string, enabled: number) {
  return request<void>({ url: `/ai/tools/${name}/enabled`, method: 'put', params: { enabled } })
}

/** 修改排序/备注（write 与所需权限由代码决定，不可改） */
export function updateTool(data: { toolName: string; sort?: number; remark?: string }) {
  return request<void>({ url: '/ai/tools', method: 'put', data })
}

// ---------------- 审计 ----------------
export function listAudit(params: { current?: number; size?: number; toolName?: string; status?: number; userName?: string; conversationId?: number; startTime?: string; endTime?: string }) {
  return request<PageResult<SysAiAudit>>({ url: '/ai/audit', method: 'post', data: params })
}

// ---------------- 会话管理 ----------------

/** 上传文件，后端解析后存入 Redis，返回 fileToken */
export function uploadFileApi(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return request<{ token: string; filename: string }>({
    url: '/ai/chat/upload',
    method: 'post',
    data: formData,
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/** 删除会话 */
export function deleteConversationApi(id: number) {
  return request<void>({ url: `/ai/chat/conversations/${id}`, method: 'delete' })
}

/** 重命名会话 */
export function renameConversationApi(id: number, title: string) {
  return request<void>({ url: `/ai/chat/conversations/${id}/title`, method: 'put', data: { title } })
}

// ---------------- 会话 ----------------

/** 获取当前用户 Token 用量（从数据库实时读取） */
export function getTokenUsage() {
  return request<{ quota: number; used: number }>({ url: '/ai/chat/token-usage', method: 'post' })
}

export function listConversations() {
  return request<SysAiConversation[]>({ url: '/ai/chat/conversations', method: 'post' })
}

export function listConversationMessages(id: number) {
  return request<SysAiMessage[]>({ url: `/ai/chat/conversations/${id}/messages`, method: 'post' })
}

/** 确认执行写操作（人在回路）。A4: 只发送 confirmToken，参数由服务端暂存取回 */
export function confirmWrite(data: { confirmToken: string }) {
  return request<any>({ url: '/ai/chat/confirm', method: 'post', data })
}

// ---------------- SSE 流式对话 ----------------
export interface ChatStreamReq {
  conversationId?: number
  modelId?: number
  message: string
  fileTokens?: string[]
}

export interface StreamHandlers {
  onEvent: (event: string, data: any) => void
  onError?: (err: any) => void
  onClose?: () => void
  signal?: AbortSignal
}

/**
 * 发起流式对话。后端为 POST + 需要 Authorization 头，故用 fetch + ReadableStream 消费 SSE，
 * 而非 EventSource（后者只支持 GET、不能带自定义头）。
 * 后端事件类型：conversation / message / tool / confirm / download / done / error。
 * C8: 对连接建立阶段的瞬时失败（网络抖动/502/503）自动重试，最多 2 次，指数退避。
 * 已开始流式传输后的中断不重试（避免重复消费）。
 */
export async function streamChat(req: ChatStreamReq, handlers: StreamHandlers): Promise<void> {
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  const maxRetries = 2
  let retryCount = 0

  // eslint-disable-next-line no-constant-condition
  while (true) {
    try {
      const resp = await fetch(`${base}/ai/chat/stream`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Accept: 'text/event-stream',
          Authorization: 'Bearer ' + getToken()
        },
        body: JSON.stringify(req),
        signal: handlers.signal
      })

      if (!resp.ok || !resp.body) {
        // 5xx 可重试，4xx 不可重试（通常是鉴权/参数问题）
        if (resp.status >= 500 && retryCount < maxRetries && !handlers.signal?.aborted) {
          await delay(500 * Math.pow(2, retryCount))
          retryCount++
          continue
        }
        const text = await resp.text().catch(() => '')
        handlers.onError?.(new Error(text || `请求失败(${resp.status})`))
        return
      }

      // 连接建立成功，开始消费流
      await consumeStream(resp.body, handlers)
      return
    } catch (err: any) {
      if (err?.name === 'AbortError') {
        handlers.onClose?.()
        return
      }
      // 网络层错误可重试
      if (retryCount < maxRetries && !handlers.signal?.aborted) {
        await delay(500 * Math.pow(2, retryCount))
        retryCount++
        continue
      }
      handlers.onError?.(err)
      return
    }
  }
}

function delay(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

async function consumeStream(body: ReadableStream<Uint8Array>, handlers: StreamHandlers): Promise<void> {
  const reader = body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  const dispatch = (block: string) => {
    const lines = block.split('\n')
    let event = 'message'
    const dataLines: string[] = []
    for (const line of lines) {
      if (line.startsWith('event:')) {
        event = line.slice(6).trim()
      } else if (line.startsWith('data:')) {
        dataLines.push(line.slice(5).replace(/^ /, ''))
      }
    }
    if (dataLines.length === 0) return
    const raw = dataLines.join('\n')
    let parsed: any = raw
    try {
      parsed = JSON.parse(raw)
    } catch {
      // 保底：非 JSON 数据按原文透传
    }
    handlers.onEvent(event, parsed)
  }

  // eslint-disable-next-line no-constant-condition
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let idx: number
    // SSE 事件以空行（\n\n）分隔
    while ((idx = buffer.indexOf('\n\n')) !== -1) {
      const block = buffer.slice(0, idx)
      buffer = buffer.slice(idx + 2)
      if (block.trim()) dispatch(block)
    }
  }
  if (buffer.trim()) dispatch(buffer)
  handlers.onClose?.()
}

// ---------------- 仪表盘统计 ----------------
export interface DashboardStats {
  totalConversations: number
  totalMessages: number
  totalAudits: number
  totalModels: number
  totalTokens: number
  trendDates: string[]
  trendConvs: number[]
  trendMsgs: number[]
  modelPie: { name: string; value: number }[]
  tokenTrend: number[]
  toolBar: { name: string; value: number }[]
}

export function getDashboardStats() {
  return request<DashboardStats>({ url: '/ai/dashboard/stats', method: 'post' })
}

