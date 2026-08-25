<template>
  <el-drawer
    v-model="visible"
    :with-header="false"
    :size="drawerWidth"
    :append-to-body="true"
    class="ai-drawer"
    @open="onOpen"
    @keydown="onKeyDown"
  >
    <div class="ai-panel">
      <!-- 头部 -->
      <div class="ai-header">
        <div class="ai-header__top">
          <div class="ai-header__left">
            <el-icon :size="20" color="var(--el-color-primary)"><MagicStick /></el-icon>
            <span class="ai-header__title">{{ t('ai.assistant') }}</span>
            <el-popover v-if="tokenUsed > 0 || tokenQuota > 0" :width="240" placement="bottom" trigger="click">
              <template #reference>
                <div class="token-badge" :class="tokenQuota > 0 && tokenUsed >= tokenQuota ? 'danger' : tokenQuota > 0 && tokenUsed > tokenQuota * 0.8 ? 'warning' : 'normal'">
                  <el-icon :size="12"><Coin /></el-icon>
                  <span v-if="tokenQuota > 0">{{ formatTokenNum(tokenUsed) }} / {{ formatTokenNum(tokenQuota) }}</span>
                  <span v-else>{{ formatTokenNum(tokenUsed) }}</span>
                </div>
              </template>
              <div class="token-popover">
                <div class="token-popover__title">{{ t('ai.tokenUsage') }}</div>
                <div class="token-popover__row">
                  <span>{{ t('ai.tokenUsed') }}</span>
                  <span class="token-popover__value">{{ formatTokenNum(tokenUsed) }}</span>
                </div>
                <div class="token-popover__row" v-if="tokenQuota > 0">
                  <span>{{ t('ai.tokenQuota') }}</span>
                  <span class="token-popover__value">{{ formatTokenNum(tokenQuota) }}</span>
                </div>
                <el-progress
                  v-if="tokenQuota > 0"
                  :percentage="Math.min(100, Math.round((tokenUsed / tokenQuota) * 100))"
                  :stroke-width="8"
                  :status="tokenUsed >= tokenQuota ? 'exception' : tokenUsed > tokenQuota * 0.8 ? 'warning' : 'success'"
                  style="margin-top: 8px"
                />
              </div>
            </el-popover>
          </div>
          <div class="ai-header__tools">
            <el-tooltip :content="isWide ? t('ai.narrowMode') : t('ai.wideMode')" placement="bottom">
              <el-button size="small" text @click="toggleWidth">
                <el-icon><Fold v-if="isWide" /><Expand v-else /></el-icon>
              </el-button>
            </el-tooltip>
            <el-tooltip :content="t('ai.exportChat')" placement="bottom">
              <el-button size="small" text @click="exportChat" :disabled="messages.length === 0"><el-icon><Download /></el-icon></el-button>
            </el-tooltip>
            <el-tooltip :content="t('ai.newChat')" placement="bottom">
              <el-button size="small" text @click="newChat"><el-icon><Plus /></el-icon></el-button>
            </el-tooltip>
            <el-tooltip :content="t('ai.history')" placement="bottom">
              <el-button size="small" text @click="showHistory = !showHistory"><el-icon><Clock /></el-icon></el-button>
            </el-tooltip>
            <el-button size="small" text @click="visible = false"><el-icon><Close /></el-icon></el-button>
          </div>
        </div>
        <!-- 第二行：模型选择 + 上下文窗口 -->
        <div class="ai-header__bottom">
          <el-select
            :model-value="modelId"
            :placeholder="t('ai.model')"
            size="small"
            style="flex: 1"
            clearable
            :loading="modelSwitching"
            @change="onModelChange"
          >
            <el-option
              v-for="m in models"
              :key="m.id"
              :label="m.name"
              :value="m.id!"
            />
          </el-select>
          <el-tooltip v-if="currentMaxTokens > 0 && messages.length > 0" :content="t('ai.contextWindow')" placement="bottom">
            <div class="context-indicator">
              <el-progress
                :percentage="contextPercentage"
                :stroke-width="4"
                :show-text="false"
                :status="contextPercentage > 90 ? 'exception' : contextPercentage > 70 ? 'warning' : 'success'"
                style="width: 60px"
              />
              <span class="context-indicator__text">{{ contextUsed }} / {{ currentMaxTokens }}</span>
            </div>
          </el-tooltip>
        </div>
      </div>

      <!-- Token 耗尽提示 -->
      <div v-if="tokenQuota > 0 && tokenUsed >= tokenQuota" class="token-exhausted-banner">
        <el-icon><WarningFilled /></el-icon>
        <span>{{ t('ai.tokenExhausted') }}</span>
      </div>

      <!-- 主体：历史会话侧栏 + 消息区 -->
      <div class="ai-main">
        <!-- 历史会话侧栏 -->
        <transition name="ai-slide">
          <div v-if="showHistory" class="ai-sidebar">
            <div class="ai-sidebar__header">
              <span>{{ t('ai.history') }}</span>
              <el-button size="small" text @click="showHistory = false"><el-icon><Close /></el-icon></el-button>
            </div>
            <div class="ai-sidebar__list">
              <div
                v-for="conv in conversations"
                :key="conv.id"
                class="ai-sidebar__item"
                :class="{ active: conv.id === conversationId }"
                @click="loadConversation(conv.id!)"
              >
                <el-icon :size="14" class="ai-sidebar__icon"><ChatDotRound /></el-icon>
                <span v-if="editingId !== conv.id" class="ai-sidebar__title" @dblclick.stop="startEdit(conv)">{{ conv.title }}</span>
                <input
                  v-else
                  v-model="editingTitle"
                  class="ai-sidebar__edit-input"
                  @click.stop
                  @keyup.enter="saveTitle(conv)"
                  @blur="saveTitle(conv)"
                />
                <el-icon
                  v-if="editingId !== conv.id"
                  class="ai-sidebar__delete"
                  :size="12"
                  @click.stop="deleteConversation(conv)"
                ><Delete /></el-icon>
              </div>
              <div v-if="conversations.length === 0" class="ai-sidebar__empty">{{ t('ai.noHistory') }}</div>
            </div>
          </div>
        </transition>

        <!-- 消息区 -->
        <div ref="scrollEl" class="ai-body" @click="handleBodyClick">
          <div v-if="messages.length === 0" class="ai-empty">
            <div class="ai-empty__icon"><el-icon :size="40" color="var(--el-color-primary)"><MagicStick /></el-icon></div>
            <p class="ai-empty__text">{{ t('ai.empty') }}</p>
            <div class="ai-suggestions">
              <div
                v-for="s in suggestions"
                :key="s"
                class="suggestion"
                @click="quickAsk(s)"
              >{{ s }}</div>
            </div>
          </div>

          <div
            v-for="(msg, idx) in messages"
            :key="msg.id"
            class="msg-row"
            :class="msg.role"
          >
            <div class="msg-avatar" :class="msg.role">
              <el-icon v-if="msg.role === 'user'" :size="16"><User /></el-icon>
              <el-icon v-else :size="16" color="var(--el-color-primary)"><MagicStick /></el-icon>
            </div>
            <div class="msg-bubble">
              <!-- 消息元信息：模型名 + 时间 -->
              <div v-if="msg.role === 'assistant' && (msg.modelName || msg.createTime)" class="msg-meta">
                <span v-if="msg.modelName" class="msg-model">{{ msg.modelName }}</span>
                <span v-if="msg.createTime" class="msg-time">{{ msg.createTime }}</span>
              </div>

              <!-- 思考过程（reasoning）：可折叠面板，流式输出时自动展开 -->
              <div v-if="msg.role === 'assistant' && msg.reasoning" class="reasoning-panel">
                <div class="reasoning-header" @click="toggleReasoning(msg)">
                  <el-icon class="reasoning-arrow" :class="{ expanded: msg._reasoningExpanded }"><ArrowRight /></el-icon>
                  <span class="reasoning-label">{{ t('ai.reasoning') }}</span>
                  <span v-if="sending && idx === messages.length - 1 && !msg.content" class="reasoning-streaming">{{ t('ai.thinking') }}</span>
                </div>
                <div v-show="msg._reasoningExpanded || (sending && idx === messages.length - 1 && !msg.content)" class="reasoning-body">
                  {{ msg.reasoning }}
                </div>
              </div>

              <!-- 流式输出中用纯文本渲染，避免每 chunk 全量 markdown 重解析闪烁；结束后切 v-html markdown -->
              <div v-if="msg.content" class="msg-content markdown-body">
                <template v-if="msg.role === 'assistant' && sending && idx === messages.length - 1">
                  <span class="streaming-text">{{ msg.content }}</span><span class="cursor-blink">▍</span>
                </template>
                <template v-else>
                  <div v-html="renderMarkdown(msg.content)"></div>
                </template>
              </div>
              <!-- 思考中动画：与 content 同层共存，用 v-show 控制避免 DOM 销毁重建闪烁 -->
              <div v-show="!msg.content && msg.role === 'assistant' && !msg.tools.length && !msg.confirm && sending && idx === messages.length - 1" class="msg-content typing">
                <span class="typing-dots"><i></i><i></i><i></i></span>
                {{ t('ai.thinking') }}
              </div>

              <!-- 消息操作栏（悬浮显示） -->
              <div v-if="msg.content && !msg.error" class="msg-actions">
                <el-tooltip :content="t('ai.copy')" placement="top">
                  <el-button size="small" text @click="copyMessage(msg)"><el-icon :size="14"><CopyDocument /></el-icon></el-button>
                </el-tooltip>
                <el-tooltip v-if="msg.role === 'assistant' && idx === messages.length - 1 && !sending" :content="t('ai.regenerate')" placement="top">
                  <el-button size="small" text @click="regenerate"><el-icon :size="14"><RefreshRight /></el-icon></el-button>
                </el-tooltip>
              </div>

              <!-- 工具调用状态 -->
              <div v-if="msg.tools.length" class="tool-list">
                <div v-for="(tool, ti) in msg.tools" :key="ti" class="tool-item" :class="tool.status">
                  <el-icon v-if="tool.status === 'running'" class="is-loading"><Loading /></el-icon>
                  <el-icon v-else-if="tool.status === 'done'"><CircleCheck /></el-icon>
                  <el-icon v-else><CircleClose /></el-icon>
                  <span class="tool-name">{{ tool.name }}</span>
                  <span v-if="tool.summary" class="tool-summary">— {{ tool.summary }}</span>
                </div>
              </div>

              <!-- 可下载附件 -->
              <div v-if="msg.downloads.length" class="download-list">
                <el-button
                  v-for="(d, di) in msg.downloads"
                  :key="di"
                  size="small"
                  type="success"
                  plain
                  :icon="Download"
                  @click="saveFile(d)"
                >{{ t('ai.download') }} {{ d.filename }}</el-button>
              </div>

              <!-- 写操作确认卡片 -->
              <div v-if="msg.confirm" class="confirm-card">
                <div class="confirm-card__preview">{{ msg.confirm.preview }}</div>
                <div class="confirm-card__timer" v-if="msg.confirmCountdown > 0">
                  <el-progress :percentage="msg.confirmCountdown" :stroke-width="3" :show-text="false" status="warning" />
                  <span class="confirm-card__timer-text">{{ Math.ceil(msg.confirmCountdown / 60 * 300) }}s</span>
                </div>
                <div class="confirm-card__actions">
                  <el-button size="small" @click="rejectWrite(msg)">{{ t('ai.reject') }}</el-button>
                  <el-button
                    size="small"
                    type="primary"
                    :loading="msg.confirmLoading"
                    @click="doConfirm(msg)"
                  >{{ t('ai.confirmExec') }}</el-button>
                </div>
              </div>

              <el-alert
                v-if="msg.error"
                :title="msg.error"
                type="error"
                :closable="false"
                show-icon
                class="msg-error"
              />
            </div>
          </div>
        </div>
      </div>

      <!-- 输入区 -->
      <div class="ai-footer">
        <!-- 已上传文件预览区 -->
        <div v-if="uploadedFiles.length > 0" class="file-preview-list">
          <div v-for="(f, fi) in uploadedFiles" :key="fi" class="file-chip">
            <el-icon v-if="f.uploading" class="is-loading" :size="14"><Loading /></el-icon>
            <el-icon v-else-if="f.error" :size="14" color="var(--el-color-danger)"><CircleClose /></el-icon>
            <el-icon v-else :size="14"><Paperclip /></el-icon>
            <span class="file-chip__name">{{ f.name }}</span>
            <span class="file-chip__size">{{ formatFileSize(f.size) }}</span>
            <el-icon class="file-chip__remove" :size="12" @click="removeFile(fi)"><Close /></el-icon>
          </div>
        </div>

        <div class="ai-input">
          <el-input
            v-model="input"
            type="textarea"
            :rows="2"
            :autosize="{ minRows: 2, maxRows: 6 }"
            resize="none"
            :placeholder="t('ai.placeholder')"
            @keydown.enter.exact.prevent="send"
          />
          <div class="ai-input__actions">
            <el-tooltip :content="t('ai.uploadFile')" placement="top">
              <el-button class="upload-btn" @click="triggerUpload" :disabled="sending">
                <el-icon><Paperclip /></el-icon>
              </el-button>
            </el-tooltip>
            <el-button
              v-if="!sending"
              type="primary"
              :icon="Promotion"
              class="send-btn"
              @click="send"
            >{{ t('ai.send') }}</el-button>
            <el-button
              v-else
              type="danger"
              :icon="VideoPause"
              class="send-btn"
              @click="stop"
            >{{ t('ai.stop') }}</el-button>
          </div>
        </div>
        <!-- 拖拽上传区（隐藏，仅响应拖拽） -->
        <div
          class="drop-zone"
          :class="{ active: isDragging }"
          @dragover.prevent="isDragging = true"
          @dragleave.prevent="isDragging = false"
          @drop.prevent="handleDrop"
        >
          <div class="drop-zone__hint">
            <el-icon :size="24"><Document /></el-icon>
            <span>{{ t('ai.dropFiles') }}</span>
          </div>
        </div>
        <input ref="fileInputEl" type="file" multiple accept=".txt,.pdf,.xlsx,.xls,.csv,.md,.json" style="display:none" @change="handleFileSelect" />
        <div class="ai-footer__meta">
          <span class="ai-security">
            <el-icon :size="12"><Lock /></el-icon>{{ t('ai.security') }}
          </span>
          <span v-if="input.length > 0" class="char-count">{{ input.length }}</span>
        </div>
      </div>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch, reactive } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Promotion,
  VideoPause,
  Download,
  Clock,
  Coin,
  User,
  WarningFilled,
  MagicStick,
  Plus,
  Close,
  Loading,
  CircleCheck,
  CircleClose,
  Lock,
  Expand,
  Fold,
  ChatDotRound,
  CopyDocument,
  RefreshRight,
  Delete,
  Paperclip,
  ArrowRight,
  Document
} from '@element-plus/icons-vue'
import { storeToRefs } from 'pinia'
import { useAiStore } from '@/store/ai'
import { confirmWrite, getTokenUsage, listConversations, listConversationMessages, listEnabledModels, streamChat, deleteConversationApi, renameConversationApi, uploadFileApi } from '@/api/ai'
import { renderMarkdown } from '@/utils/markdown'
import { renderMermaidBlocks } from '@/utils/mermaid'
import type { SysAiModel, SysAiConversation } from '@/types/models'

interface ToolEvent {
  name: string
  callId: string
  status: 'running' | 'done' | 'error'
  summary?: string
}
interface ConfirmData {
  name: string
  confirmToken: string
  preview: string
}
interface DownloadItem {
  filename: string
  mimeType: string
  content: string
}
interface ChatMsg {
  id: string
  role: 'user' | 'assistant'
  content: string
  reasoning?: string
  _reasoningExpanded?: boolean
  tools: ToolEvent[]
  downloads: DownloadItem[]
  confirm?: ConfirmData | null
  confirmLoading?: boolean
  error?: string
  modelName?: string
  createTime?: string
  interrupted?: boolean
  files?: UploadedFile[]
  confirmCountdown?: number
  confirmTimer?: ReturnType<typeof setInterval>
}

let msgSeq = 0
function genMsgId(): string {
  return `msg-${Date.now()}-${++msgSeq}`
}

interface UploadedFile {
  name: string
  size: number
  type: string  // MIME type
  token?: string  // 后端返回的文件 token
  uploading?: boolean
  error?: string
}

const { t } = useI18n()
const aiStore = useAiStore()
const { modelId } = storeToRefs(aiStore)

const visible = computed({
  get: () => aiStore.panelVisible,
  set: (v) => (aiStore.panelVisible = v)
})

// ── 宽度控制 ──
const NARROW = 520
const WIDE = 760
const isWide = ref(false)
const drawerWidth = computed(() => isWide.value ? `${WIDE}px` : `${NARROW}px`)
function toggleWidth() {
  isWide.value = !isWide.value
}

const models = ref<SysAiModel[]>([])
const messages = ref<ChatMsg[]>([])
const input = ref('')
const sending = ref(false)
const conversationId = ref<number | undefined>(undefined)
const scrollEl = ref<HTMLElement>()
const showHistory = ref(false)
const conversations = ref<SysAiConversation[]>([])
const tokenQuota = ref(0)
const tokenUsed = ref(0)
let abort: AbortController | null = null
let modelChangeTimer: ReturnType<typeof setTimeout> | null = null
const modelSwitching = ref(false)

// ── 滚动节流（rAF，避免高频 scrollToBottom 抖动）──
let scrollRaf = 0
function scrollToBottom(force = false) {
  if (scrollRaf) return // 已有一个排队的，跳过
  scrollRaf = requestAnimationFrame(() => {
    scrollRaf = 0
    if (scrollEl.value) {
      const el = scrollEl.value
      if (force) {
        el.scrollTop = el.scrollHeight
      } else {
        // 仅当用户已在底部附近时才自动滚动，不打断用户阅读历史
        const nearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 120
        if (nearBottom) el.scrollTop = el.scrollHeight
      }
    }
  })
}

// ── Mermaid 渲染（debounce 500ms，流式期间不重复渲染）──
let mermaidTimer: ReturnType<typeof setTimeout> | null = null
watch(messages, () => {
  if (mermaidTimer) clearTimeout(mermaidTimer)
  mermaidTimer = setTimeout(() => {
    mermaidTimer = null
    const body = scrollEl.value
    if (body) renderMermaidBlocks(body)
  }, 500)
}, { deep: true })

// ── 文件上传 ──
const uploadedFiles = ref<UploadedFile[]>([])
const fileInputEl = ref<HTMLInputElement>()
const isDragging = ref(false)
const MAX_FILE_SIZE = 10 * 1024 * 1024 // 10MB
const ACCEPTED_TYPES = ['text/plain', 'application/pdf', 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet', 'application/vnd.ms-excel', 'text/csv', 'text/markdown', 'application/json']

// ── 会话编辑/删除 ──
const editingId = ref<number | null>(null)
const editingTitle = ref('')

function onModelChange(val: number | undefined) {
  modelId.value = val
}

const suggestions = computed(() => [t('ai.suggestion1'), t('ai.suggestion2'), t('ai.suggestion3')])

async function refreshTokenUsage() {
  try {
    const usage = await getTokenUsage()
    tokenQuota.value = usage.quota || 0
    tokenUsed.value = usage.used || 0
  } catch {
    /* 忽略 */
  }
}

async function onOpen() {
  if (models.value.length === 0) {
    try {
      models.value = await listEnabledModels()
      if (!modelId.value) {
        const def = models.value.find((m) => m.isDefault === 1) || models.value[0]
        modelId.value = def?.id
      }
    } catch {
      /* 忽略 */
    }
  }
  refreshTokenUsage()
  await loadConversations()
}

async function loadConversations() {
  try {
    conversations.value = await listConversations()
  } catch {
    /* 忽略 */
  }
}

async function loadConversation(id: number) {
  if (sending.value) stop()
  showHistory.value = false
  try {
    const msgs = await listConversationMessages(id)
    conversationId.value = id
    messages.value = msgs.map((m: any) => {
      let content = m.content || ''
      let files: UploadedFile[] | undefined

      // 解析用户消息中嵌入的文件内容块，还原为干净的显示
      if (m.role === 'user') {
        const fileBlockRe = /📎 \[文件: (.+?)\]\n```\n[\s\S]*?\n```\n?/g
        const fileNames: string[] = []
        let match
        while ((match = fileBlockRe.exec(content)) !== null) {
          fileNames.push(match[1])
        }
        if (fileNames.length > 0) {
          // 移除文件内容代码块，只保留正文
          content = content.replace(fileBlockRe, '').trim()
          // 在末尾追加文件标识
          if (!content.includes('📎')) {
            content += (content ? '\n\n' : '') + '📎 ' + fileNames.join(', ')
          }
          files = fileNames.map(name => ({ name, size: 0, type: '' }))
        }
      }

      return {
        id: genMsgId(),
        role: m.role,
        content,
        tools: [],
        downloads: [],
        createTime: m.createTime || '',
        modelName: m.role === 'assistant' ? getModelName(m) : undefined,
        files
      }
    })
    scrollToBottom(true)
    // 切换对话时刷新 token 用量
    refreshTokenUsage()
  } catch {
    ElMessage.error(t('ai.loadFailed'))
  }
}

function getModelName(_m: any): string {
  // 从会话中获取模型名称 — 目前后端返回消息不含 modelName，暂从会话 modelId 反查
  const conv = conversations.value.find((c) => c.id === conversationId.value)
  if (conv?.modelId) {
    const model = models.value.find((m) => m.id === conv.modelId)
    if (model) return model.name
  }
  return ''
}

function quickAsk(text: string) {
  input.value = text
  send()
}

function currentTimeStr(): string {
  const d = new Date()
  return `${d.getHours().toString().padStart(2, '0')}:${d.getMinutes().toString().padStart(2, '0')}`
}

async function send() {
  const text = input.value.trim()
  // 检查是否有文件正在上传
  const stillUploading = uploadedFiles.value.some(f => f.uploading)
  if (stillUploading) {
    ElMessage.warning(t('ai.fileUploading'))
    return
  }
  if (!text && uploadedFiles.value.length === 0) {
    ElMessage.warning(t('ai.emptyMsg'))
    return
  }
  if (sending.value) return
  const pendingConfirm = messages.value.some(m => m.confirm)
  if (pendingConfirm) {
    ElMessage.warning(t('ai.confirmPending'))
    return
  }

  // 收集文件 token
  const fileTokens = uploadedFiles.value
    .filter(f => f.token && !f.error)
    .map(f => f.token!)

  const currentModel = models.value.find(m => m.id === modelId.value)
  const userFiles = uploadedFiles.value.map(f => ({ name: f.name, size: f.size, type: f.type }))
  const fileNames = uploadedFiles.value.filter(f => !f.error).map(f => f.name)
  messages.value.push({
    id: genMsgId(),
    role: 'user',
    content: text + (fileNames.length > 0 ? `\n\n📎 ${fileNames.join(', ')}` : ''),
    tools: [],
    downloads: [],
    createTime: currentTimeStr(),
    files: userFiles
  })
  input.value = ''
  // 清理上传的文件
  uploadedFiles.value = []
  messages.value.push({
    id: genMsgId(),
    role: 'assistant', content: '', reasoning: '', tools: [], downloads: [], confirm: null, error: '',
    modelName: currentModel?.name || '',
    createTime: currentTimeStr()
  })
  const assistant = messages.value[messages.value.length - 1]
  await doStream(text, assistant, fileTokens.length > 0 ? fileTokens : undefined)
}

async function doStream(text: string, assistant: ChatMsg, fileTokens?: string[]) {
  sending.value = true
  abort = new AbortController()
  scrollToBottom(true)

  try {
    await streamChat(
      { conversationId: conversationId.value, modelId: modelId.value, message: text, fileTokens },
      {
        signal: abort.signal,
        onEvent: (event, data) => {
          if (event === 'conversation') {
            if (data?.conversationId) conversationId.value = data.conversationId
          } else if (event === 'usage') {
            if (data?.quota != null) tokenQuota.value = data.quota
            if (data?.used != null) tokenUsed.value = data.used
          } else if (event === 'reasoning') {
            assistant.reasoning = (assistant.reasoning || '') + (data?.delta ?? '')
          } else if (event === 'message') {
            assistant.content += data?.delta ?? ''
          } else if (event === 'tool') {
            handleToolEvent(assistant, data)
          } else if (event === 'download') {
            if (data?.filename && typeof data.content === 'string') {
              assistant.downloads.push({
                filename: data.filename,
                mimeType: data.mimeType || 'application/octet-stream',
                content: data.content
              })
            }
          } else if (event === 'confirm') {
            assistant.confirm = {
              name: data.name,
              confirmToken: data.confirmToken || '',
              preview: data.preview || ''
            }
            if (data.conversationId) conversationId.value = data.conversationId
            // 启动 5 分钟倒计时
            startConfirmCountdown(assistant)
          } else if (event === 'done') {
            if (data?.conversationId) conversationId.value = data.conversationId
            if (data?.tokenQuota != null) tokenQuota.value = data.tokenQuota
            if (data?.tokenUsed != null) tokenUsed.value = data.tokenUsed
          } else if (event === 'notice') {
            // 系统通知：模型限流、配置异常等，仅展示提示，不再自动切换模型
            if (data?.message) {
              ElMessage.warning(data.message)
            }
          } else if (event === 'error') {
            assistant.error = data?.message || t('ai.chatError')
          }
          scrollToBottom()
        },
        onError: (err: any) => {
          assistant.error = err?.message || t('ai.connectFailed')
        },
        onClose: () => {
          sending.value = false
          scrollToBottom()
          // 对话结束后从数据库刷新最新用量
          refreshTokenUsage()
        }
      }
    )
  } catch (err: any) {
    assistant.error = err?.message || t('ai.connectFailed')
  } finally {
    sending.value = false
  }
}

function handleToolEvent(assistant: ChatMsg, data: any) {
  const callId = data?.callId
  if (data.status === 'running') {
    assistant.tools.push({ name: data.name, callId: callId || data.name, status: 'running' })
  } else {
    // 工具完成/出错后从列表移除，不在聊天中留下状态痕迹
    const existing = callId
      ? assistant.tools.find((x) => x.callId === callId && x.status === 'running')
      : [...assistant.tools].reverse().find((x) => x.name === data.name && x.status === 'running')
    if (existing) {
      const i = assistant.tools.indexOf(existing)
      assistant.tools.splice(i, 1)
    }
  }
}

function saveFile(d: DownloadItem) {
  let blob: Blob
  if (d.content && d.content.startsWith('base64:')) {
    // 后端 Base64 编码的二进制文件（如 Excel、PDF、图片等），解码为二进制
    const raw = d.content.slice(7)
    const bytes = atob(raw)
    const arr = new Uint8Array(bytes.length)
    for (let i = 0; i < bytes.length; i++) {
      arr[i] = bytes.charCodeAt(i)
    }
    blob = new Blob([arr], { type: d.mimeType })
  } else {
    // 纯文本附件（如 CSV），直接构造
    blob = new Blob([d.content], { type: d.mimeType })
  }
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = d.filename
  link.click()
  window.URL.revokeObjectURL(url)
}

function stop() {
  abort?.abort()
  sending.value = false
  // 标记最后一条 assistant 消息为已中断
  const last = messages.value[messages.value.length - 1]
  if (last && last.role === 'assistant' && !last.content) {
    last.content = t('ai.interrupted')
    last.interrupted = true
  }
}

// ── 复制消息 ──
function copyMessage(msg: ChatMsg) {
  navigator.clipboard.writeText(msg.content).then(() => {
    ElMessage.success(t('ai.copied'))
  })
}

// ── 折叠/展开思考过程 ──
function toggleReasoning(msg: ChatMsg) {
  msg._reasoningExpanded = !msg._reasoningExpanded
}

// ── 重新生成 ──
async function regenerate() {
  if (sending.value) return
  // 找到最后一条 user 消息
  let lastUserText = ''
  for (let i = messages.value.length - 1; i >= 0; i--) {
    if (messages.value[i].role === 'user') {
      lastUserText = messages.value[i].content
      break
    }
  }
  if (!lastUserText) return

  // 移除最后一条 assistant 消息
  if (messages.value.length > 0 && messages.value[messages.value.length - 1].role === 'assistant') {
    messages.value.pop()
  }

  // 推入新的空 assistant 消息
  const currentModel = models.value.find((m) => m.id === modelId.value)
  messages.value.push({
    id: genMsgId(),
    role: 'assistant', content: '', reasoning: '', tools: [], downloads: [], confirm: null, error: '',
    modelName: currentModel?.name || '',
    createTime: currentTimeStr()
  })
  const assistant = messages.value[messages.value.length - 1]
  await doStream(lastUserText, assistant)
}

// ── 会话删除 ──
async function deleteConversation(conv: SysAiConversation) {
  try {
    await ElMessageBox.confirm(t('ai.deleteConvConfirm'), t('common.tip'), { type: 'warning' })
    await deleteConversationApi(conv.id!)
    if (conv.id === conversationId.value) {
      conversationId.value = undefined
      messages.value = []
    }
    await loadConversations()
    ElMessage.success(t('common.success'))
  } catch {
    /* 用户取消 */
  }
}

// ── 会话标题编辑 ──
function startEdit(conv: SysAiConversation) {
  editingId.value = conv.id!
  editingTitle.value = conv.title || ''
}

function saveTitle(conv: SysAiConversation) {
  if (editingId.value === null) return
  const newTitle = editingTitle.value.trim()
  if (newTitle && newTitle !== conv.title) {
    renameConversationApi(conv.id!, newTitle).then(() => {
      conv.title = newTitle
    }).catch(() => {})
  }
  editingId.value = null
}

// ── 导出对话 ──
function exportChat() {
  if (messages.value.length === 0) return
  let md = `# ${t('ai.assistant')}\n\n`
  for (const msg of messages.value) {
    const role = msg.role === 'user' ? '🧑' : '🤖'
    md += `### ${role} ${msg.role}\n\n`
    md += `${msg.content || ''}\n\n`
    if (msg.tools.length) {
      md += `**工具调用:**\n`
      for (const tool of msg.tools) {
        md += `- \`${tool.name}\` — ${tool.status}${tool.summary ? ': ' + tool.summary : ''}\n`
      }
      md += '\n'
    }
  }
  const blob = new Blob([md], { type: 'text/markdown;charset=utf-8' })
  const url = window.URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `chat-${Date.now()}.md`
  link.click()
  window.URL.revokeObjectURL(url)
}

// ── 代码块复制（事件委托） ──
function handleBodyClick(e: MouseEvent) {
  const target = e.target as HTMLElement
  if (target.classList.contains('code-block__copy')) {
    const code = decodeURIComponent(target.getAttribute('data-code') || '')
    navigator.clipboard.writeText(code).then(() => {
      const orig = target.textContent
      target.textContent = t('ai.copied')
      setTimeout(() => { target.textContent = orig }, 1500)
    })
  }
}

// ── 快捷键 ──
function onKeyDown(e: KeyboardEvent) {
  // Ctrl+K: 新建对话
  if (e.ctrlKey && e.key === 'k') {
    e.preventDefault()
    newChat()
  }
  // Esc: 关闭面板
  if (e.key === 'Escape' && !e.ctrlKey && !e.shiftKey && !e.altKey) {
    // 仅在没有弹窗/输入聚焦时关闭
    const activeEl = document.activeElement
    if (activeEl && (activeEl.tagName === 'INPUT' || activeEl.tagName === 'TEXTAREA')) return
    visible.value = false
  }
}

// ── 写操作确认超时（5 分钟自动拒绝） ──
const CONFIRM_TIMEOUT = 300 // 5 分钟 = 300 秒
function startConfirmCountdown(msg: ChatMsg) {
  msg.confirmCountdown = 100
  const startTime = Date.now()
  msg.confirmTimer = setInterval(() => {
    const elapsed = (Date.now() - startTime) / 1000
    const remaining = CONFIRM_TIMEOUT - elapsed
    msg.confirmCountdown = Math.max(0, (remaining / CONFIRM_TIMEOUT) * 100)
    if (remaining <= 0) {
      clearConfirmTimer(msg)
      if (msg.confirm) {
        msg.confirm = null
        msg.content += (msg.content ? '\n\n' : '') + t('ai.confirmTimeout')
      }
    }
  }, 1000)
}

function clearConfirmTimer(msg: ChatMsg) {
  if (msg.confirmTimer) {
    clearInterval(msg.confirmTimer)
    msg.confirmTimer = undefined
  }
}

async function doConfirm(msg: ChatMsg) {
  if (!msg.confirm) return
  clearConfirmTimer(msg)
  msg.confirmLoading = true
  try {
    const data = await confirmWrite({
      confirmToken: msg.confirm.confirmToken
    })
    msg.confirm = null
    ElMessage.success(t('common.success'))
  } catch (err: any) {
    msg.error = err?.message || t('ai.execFailed')
  } finally {
    msg.confirmLoading = false
    scrollToBottom()
  }
}

function rejectWrite(msg: ChatMsg) {
  clearConfirmTimer(msg)
  msg.confirm = null
}

function newChat() {
  if (sending.value) stop()
  conversationId.value = undefined
  messages.value = []
  loadConversations()
}

function formatTokenNum(n: number): string {
  if (n >= 1_000_000) return (n / 1_000_000).toFixed(1) + 'M'
  if (n >= 1_000) return (n / 1_000).toFixed(1) + 'K'
  return String(n)
}

function formatFileSize(bytes: number): string {
  if (bytes >= 1024 * 1024) return (bytes / 1024 / 1024).toFixed(1) + 'MB'
  if (bytes >= 1024) return (bytes / 1024).toFixed(0) + 'KB'
  return bytes + 'B'
}

// ── 文件上传 ──
function triggerUpload() {
  fileInputEl.value?.click()
}

function handleFileSelect(e: Event) {
  const target = e.target as HTMLInputElement
  if (target.files) handleFiles(Array.from(target.files))
  target.value = '' // 重置以便重复选同一文件
}

function handleDrop(e: DragEvent) {
  isDragging.value = false
  if (e.dataTransfer?.files) handleFiles(Array.from(e.dataTransfer.files))
}

async function handleFiles(files: File[]) {
  for (const file of files) {
    if (file.size > MAX_FILE_SIZE) {
      ElMessage.warning(`${file.name} 超过 10MB 限制`)
      continue
    }

    const uf = reactive<UploadedFile>({
      name: file.name,
      size: file.size,
      type: file.type || 'application/octet-stream',
      uploading: true
    })
    uploadedFiles.value.push(uf)

    try {
      const res = await uploadFileApi(file)
      uf.token = res.token
      uf.uploading = false
    } catch (err: any) {
      uf.uploading = false
      uf.error = err?.message || '上传失败'
    }
  }
}

function removeFile(idx: number) {
  uploadedFiles.value.splice(idx, 1)
}

// ── 上下文窗口可视化 ──
const currentMaxTokens = computed(() => {
  const model = models.value.find((m) => m.id === modelId.value)
  return model?.maxTokens || 0
})
const contextUsed = computed(() => {
  // 粗略估算：字符数 / 1.5 ≈ tokens
  let total = 0
  for (const msg of messages.value) {
    if (msg.content) total += Math.ceil(msg.content.length / 1.5)
  }
  return total
})
const contextPercentage = computed(() => {
  if (currentMaxTokens.value <= 0) return 0
  return Math.min(100, Math.round((contextUsed.value / currentMaxTokens.value) * 100))
})
</script>

<style scoped>
.ai-panel {
  display: flex;
  flex-direction: column;
  height: 100%;
  overflow: hidden;
}

/* ── 头部 ── */
.ai-header {
  border-bottom: 1px solid var(--el-border-color-light);
  flex-shrink: 0;
}
.ai-header__top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px 4px;
}
.ai-header__bottom {
  padding: 0 14px 10px;
  display: flex;
  align-items: center;
  gap: 8px;
}
.context-indicator {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
  flex-shrink: 0;
}
.context-indicator__text {
  font-size: 10px;
  font-family: monospace;
  color: var(--el-text-color-placeholder);
  white-space: nowrap;
}
.ai-header__left {
  display: flex;
  align-items: center;
  gap: 6px;
}
.ai-header__title {
  font-weight: 600;
  font-size: 15px;
  color: var(--el-color-primary);
}
.ai-header__tools {
  display: flex;
  align-items: center;
  gap: 2px;
}
.token-badge {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 2px 8px;
  border-radius: 10px;
  font-size: 12px;
  font-family: monospace;
  margin-left: 4px;
}
.token-badge.normal { background: var(--el-color-info-light-9); color: var(--el-color-info); }
.token-badge.warning { background: var(--el-color-warning-light-9); color: var(--el-color-warning); }
.token-badge.danger { background: var(--el-color-danger-light-9); color: var(--el-color-danger); }
.token-badge { cursor: pointer; transition: filter 0.2s; }
.token-badge:hover { filter: brightness(0.92); }

/* ── Token 用量弹窗 ── */
.token-popover__title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--el-text-color-primary);
}
.token-popover__row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 13px;
  color: var(--el-text-color-secondary);
  margin-bottom: 4px;
}
.token-popover__value {
  font-family: monospace;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

/* ── Token 耗尽横幅 ── */
.token-exhausted-banner {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 14px;
  background: var(--el-color-danger-light-9);
  color: var(--el-color-danger);
  font-size: 13px;
  border-bottom: 1px solid var(--el-color-danger-light-7);
  flex-shrink: 0;
}

/* ── 主体：侧栏 + 消息区 ── */
.ai-main {
  flex: 1;
  display: flex;
  overflow: hidden;
  min-height: 0;
}

/* ── 历史会话侧栏 ── */
.ai-sidebar {
  width: 200px;
  flex-shrink: 0;
  border-right: 1px solid var(--el-border-color-light);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.ai-sidebar__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-secondary);
  flex-shrink: 0;
}
.ai-sidebar__list {
  flex: 1;
  overflow-y: auto;
  padding: 0 6px 6px;
}
.ai-sidebar__item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 7px 10px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 13px;
  color: var(--el-text-color-primary);
  transition: background 0.2s;
  position: relative;
}
.ai-sidebar__item:hover {
  background: var(--el-fill-color-light);
}
.ai-sidebar__item.active {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
}
.ai-sidebar__icon {
  flex-shrink: 0;
  opacity: 0.5;
}
.ai-sidebar__item.active .ai-sidebar__icon {
  opacity: 1;
}
.ai-sidebar__title {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  flex: 1;
}
.ai-sidebar__edit-input {
  flex: 1;
  min-width: 0;
  border: 1px solid var(--el-color-primary);
  border-radius: 4px;
  padding: 2px 6px;
  font-size: 13px;
  background: var(--el-bg-color);
  color: var(--el-text-color-primary);
  outline: none;
}
.ai-sidebar__delete {
  opacity: 0;
  flex-shrink: 0;
  color: var(--el-color-danger);
  transition: opacity 0.2s;
}
.ai-sidebar__item:hover .ai-sidebar__delete {
  opacity: 0.6;
}
.ai-sidebar__delete:hover {
  opacity: 1 !important;
}
.ai-sidebar__empty {
  text-align: center;
  color: var(--el-text-color-secondary);
  font-size: 13px;
  padding: 20px;
}

/* ── 消息区 ── */
.ai-body {
  flex: 1;
  overflow-y: auto;
  padding: 16px 16px;
  scroll-behavior: smooth;
}

/* ── 空状态 ── */
.ai-empty {
  text-align: center;
  color: var(--el-text-color-secondary);
  margin-top: 60px;
}
.ai-empty__icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 72px;
  height: 72px;
  border-radius: 50%;
  background: var(--el-color-primary-light-9);
  margin-bottom: 16px;
}
.ai-empty__text {
  font-size: 14px;
  margin-bottom: 4px;
}
.ai-suggestions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  justify-content: center;
  margin-top: 20px;
}
.suggestion {
  cursor: pointer;
  padding: 8px 16px;
  border-radius: 18px;
  font-size: 13px;
  background: var(--el-fill-color-light);
  color: var(--el-text-color-primary);
  border: 1px solid var(--el-border-color-lighter);
  transition: all 0.2s;
}
.suggestion:hover {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
  border-color: var(--el-color-primary-light-5);
}

/* ── 消息气泡 ── */
.msg-row {
  display: flex;
  margin-bottom: 16px;
  gap: 10px;
  position: relative;
}
.msg-row.user {
  flex-direction: row-reverse;
}
.msg-avatar {
  flex-shrink: 0;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
}
.msg-avatar.user {
  background: var(--el-color-primary);
  color: #fff;
}
.msg-avatar.assistant {
  background: var(--el-color-primary-light-9);
  color: var(--el-color-primary);
}
.msg-bubble {
  max-width: calc(100% - 44px);
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  position: relative;
}
.msg-row.user .msg-bubble {
  background: var(--el-color-primary);
  color: #fff;
  border-bottom-right-radius: 4px;
}
.msg-row.assistant .msg-bubble {
  background: var(--el-fill-color-light);
  color: var(--el-text-color-primary);
  border-bottom-left-radius: 4px;
}

/* ── 消息元信息 ── */
.msg-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 4px;
  font-size: 11px;
  color: var(--el-text-color-placeholder);
}
.msg-model {
  display: inline-block;
  padding: 1px 6px;
  border-radius: 3px;
  background: var(--el-fill-color);
  font-size: 10px;
  font-family: monospace;
}

/* ── 思考过程面板 ── */
.reasoning-panel {
  margin-bottom: 8px;
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 6px;
  overflow: hidden;
  background: var(--el-fill-color-light);
}
.reasoning-header {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  cursor: pointer;
  user-select: none;
  font-size: 12px;
  color: var(--el-text-color-secondary);
  transition: background 0.15s;
}
.reasoning-header:hover {
  background: var(--el-fill-color);
}
.reasoning-arrow {
  transition: transform 0.2s;
  font-size: 12px;
}
.reasoning-arrow.expanded {
  transform: rotate(90deg);
}
.reasoning-label {
  font-weight: 500;
}
.reasoning-streaming {
  color: var(--el-color-primary);
  font-size: 11px;
}
.reasoning-body {
  padding: 8px 12px;
  font-size: 13px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
  white-space: pre-wrap;
  word-break: break-word;
  border-top: 1px solid var(--el-border-color-lighter);
  max-height: 300px;
  overflow-y: auto;
}

/* ── 消息操作栏（hover 显示） ── */
.msg-actions {
  position: absolute;
  top: 4px;
  right: 4px;
  display: flex;
  gap: 0;
  opacity: 0;
  transition: opacity 0.2s;
}
.msg-row.assistant .msg-bubble:hover .msg-actions {
  opacity: 1;
}

.msg-content {
  word-break: break-word;
}
.msg-content :deep(p) { margin: 0 0 8px; }
.msg-content :deep(p:last-child) { margin-bottom: 0; }
.msg-content :deep(ul), .msg-content :deep(ol) { padding-left: 20px; margin: 4px 0; }

/* ── 代码块：暗黑模式适配 + 语言标签 + 复制按钮 ── */
.msg-content :deep(code) {
  background: var(--el-fill-color-dark);
  padding: 2px 5px;
  border-radius: 3px;
  font-size: 13px;
}
.msg-content :deep(pre) {
  background: var(--el-fill-color-dark);
  padding: 10px;
  border-radius: 6px;
  overflow-x: auto;
  margin: 0;
}
.msg-content :deep(pre code) {
  background: none;
  padding: 0;
}
.msg-content :deep(.code-block) {
  margin: 8px 0;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid var(--el-border-color-light);
}
.msg-content :deep(.code-block__header) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 12px;
  background: var(--el-fill-color-darker);
  font-size: 12px;
}
.msg-content :deep(.code-block__lang) {
  color: var(--el-text-color-secondary);
  font-family: monospace;
  text-transform: uppercase;
  font-size: 11px;
  letter-spacing: 0.5px;
}
.msg-content :deep(.code-block__copy) {
  cursor: pointer;
  color: var(--el-text-color-secondary);
  font-size: 12px;
  user-select: none;
  transition: color 0.2s;
}
.msg-content :deep(.code-block__copy:hover) {
  color: var(--el-color-primary);
}
.msg-content :deep(table) {
  border-collapse: collapse;
  margin: 8px 0;
}
.msg-content :deep(th), .msg-content :deep(td) {
  border: 1px solid var(--el-border-color);
  padding: 4px 8px;
}

/* ── Typing 动画 ── */
.typing {
  color: var(--el-text-color-secondary);
  font-style: italic;
  display: flex;
  align-items: center;
  gap: 6px;
}
.typing-dots {
  display: inline-flex;
  gap: 3px;
}
.typing-dots i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--el-color-primary);
  opacity: 0.4;
  animation: typing-bounce 1.2s infinite;
}
.typing-dots i:nth-child(2) { animation-delay: 0.2s; }
.typing-dots i:nth-child(3) { animation-delay: 0.4s; }
@keyframes typing-bounce {
  0%, 60%, 100% { opacity: 0.4; transform: translateY(0); }
  30% { opacity: 1; transform: translateY(-3px); }
}

/* ── 流式输出纯文本渲染（避免每 chunk 全量 markdown 重解析闪烁）── */
.streaming-text {
  white-space: pre-wrap;
  word-break: break-word;
}
.cursor-blink {
  display: inline-block;
  color: var(--el-color-primary);
  animation: cursor-blink 1s steps(2) infinite;
  margin-left: 1px;
  font-weight: 100;
}
@keyframes cursor-blink {
  0%, 50% { opacity: 1; }
  50.1%, 100% { opacity: 0; }
}

/* ── 工具调用 ── */
.tool-list {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.tool-item {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  padding: 6px 10px;
  border-radius: 6px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  transition: all 0.2s;
}
.tool-item.done { color: var(--el-color-success); border-color: var(--el-color-success-light-7); }
.tool-item.error { color: var(--el-color-danger); }
.tool-name { font-family: monospace; }
.tool-summary { color: var(--el-text-color-secondary); }

/* ── 下载列表 ── */
.download-list {
  margin-top: 8px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.download-list .el-button + .el-button { margin-left: 0; }

/* ── 确认卡片 ── */
.confirm-card {
  margin-top: 10px;
  padding: 12px 14px;
  border: 1px solid var(--el-color-warning-light-5);
  background: var(--el-color-warning-light-9);
  border-radius: 10px;
}
.confirm-card__preview {
  font-size: 13px;
  line-height: 1.6;
  padding: 0 2px 10px;
  color: var(--el-text-color-primary);
}
.confirm-card__actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
.msg-error { margin-top: 8px; }

/* ── 输入区 ── */
.ai-footer {
  border-top: 1px solid var(--el-border-color-light);
  padding: 10px 14px 10px;
  flex-shrink: 0;
}
.ai-input {
  display: flex;
  gap: 8px;
  align-items: flex-end;
}
.ai-input__actions {
  flex-shrink: 0;
}
.send-btn {
  height: auto;
  align-self: stretch;
}
.ai-footer__meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 6px;
  padding: 0 2px;
}
.ai-security {
  display: flex;
  align-items: center;
  gap: 3px;
  font-size: 11px;
  color: var(--el-text-color-secondary);
}
.char-count {
  font-size: 11px;
  color: var(--el-text-color-placeholder);
  font-family: monospace;
}

/* ── 侧栏滑入动画 ── */
.ai-slide-enter-active, .ai-slide-leave-active {
  transition: all 0.25s ease;
  overflow: hidden;
}
.ai-slide-enter-from, .ai-slide-leave-to {
  width: 0;
  opacity: 0;
}

/* ── 文件预览区 ── */
.file-preview-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}
.file-chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 8px;
  border-radius: 6px;
  background: var(--el-fill-color-light);
  border: 1px solid var(--el-border-color-lighter);
  font-size: 12px;
  max-width: 200px;
}
.file-chip__thumb {
  width: 24px;
  height: 24px;
  object-fit: cover;
  border-radius: 3px;
  flex-shrink: 0;
}
.file-chip__name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex: 1;
}
.file-chip__size {
  color: var(--el-text-color-placeholder);
  font-size: 10px;
  flex-shrink: 0;
}
.file-chip__remove {
  cursor: pointer;
  color: var(--el-text-color-placeholder);
  flex-shrink: 0;
  transition: color 0.2s;
}
.file-chip__remove:hover {
  color: var(--el-color-danger);
}
.upload-btn {
  align-self: stretch;
}

/* ── 拖拽上传区 ── */
.drop-zone {
  position: relative;
  min-height: 0;
  transition: all 0.2s;
  border-radius: 6px;
}
.drop-zone.active {
  min-height: 60px;
  border: 2px dashed var(--el-color-primary);
  background: var(--el-color-primary-light-9);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 6px;
}
.drop-zone__hint {
  display: none;
  align-items: center;
  gap: 8px;
  color: var(--el-color-primary);
  font-size: 13px;
}
.drop-zone.active .drop-zone__hint {
  display: flex;
}

/* ── 确认卡片倒计时 ── */
.confirm-card__timer {
  margin-bottom: 8px;
}
.confirm-card__timer-text {
  font-size: 11px;
  color: var(--el-color-warning);
  font-family: monospace;
}

/* ── Mermaid 图表 ── */
.msg-content :deep(.mermaid) {
  display: flex;
  justify-content: center;
  margin: 12px 0;
  padding: 12px;
  background: var(--el-fill-color-light);
  border-radius: 8px;
  overflow-x: auto;
}
.msg-content :deep(.mermaid svg) {
  max-width: 100%;
  height: auto;
}

/* ── 用户消息中的文件附件 ── */
.msg-content :deep(.file-attachment) {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border-radius: 4px;
  background: rgba(255,255,255,0.2);
  font-size: 12px;
  margin: 2px 0;
}
</style>
