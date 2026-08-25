<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('common.keyword')">
          <el-input
            v-model="query.keyword"
            :placeholder="t('model.name') + ' / ' + t('model.model')"
            clearable
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="resetQuery">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="table-toolbar">
      <el-button v-hasPermi="'ai:model:add'" type="primary" :icon="Plus" @click="openAdd">
        {{ t('common.add') }}
      </el-button>
      <el-alert class="toolbar-tip" type="warning" :closable="false" show-icon :title="t('model.securityTip')" />
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="index" :label="t('common.index')" width="55" align="center" />
      <el-table-column :label="t('model.name')" min-width="150">
        <template #default="{ row }">
          <span>{{ row.name }}</span>
          <el-tag v-if="row.isDefault === 1" type="success" size="small" class="ml6">{{ t('model.isDefault') }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('model.provider')" min-width="140">
        <template #default="{ row }">
          <el-tag size="small" :type="providerTagType(row.provider)">{{ providerLabel(row.provider) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="model" :label="t('model.model')" min-width="130" show-overflow-tooltip />
      <el-table-column prop="baseUrl" :label="t('model.baseUrl')" min-width="200" show-overflow-tooltip />
      <el-table-column prop="temperature" :label="t('model.temperature')" width="80" align="center">
        <template #header>
          <el-tooltip :content="t('model.temperatureHint')" placement="top">
            <span>{{ t('model.temperature') }}</span>
          </el-tooltip>
        </template>
        <template #default="{ row }">
          {{ row.temperature != null ? row.temperature : '—' }}
        </template>
      </el-table-column>
      <el-table-column prop="maxTokens" :label="t('model.maxTokens')" width="100" align="center" />
      <el-table-column prop="sort" :label="t('model.sort')" width="90" align="center" sortable>
        <template #header>
          <el-tooltip :content="t('model.sortHint')" placement="top">
            <span>{{ t('model.sort') }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column :label="t('model.realTokens')" width="180" align="center">
        <template #default="{ row }">
          <span v-if="row._testResult" class="test-result">
            <el-tooltip placement="top" :content="`Prompt: ${row._testResult.promptTokens} · Completion: ${row._testResult.completionTokens}`">
              <el-tag size="small" type="success">{{ row._testResult.totalTokens }} tokens</el-tag>
            </el-tooltip>
            <el-tag v-if="row._testResult.contextWindow > 0" size="small" type="info" class="ml6">
              {{ formatContextWindow(row._testResult.contextWindow) }}
            </el-tag>
          </span>
          <span v-else class="test-pending">—</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="80" align="center">
        <template #default="{ row }">
          <el-switch
            :model-value="row.enabled === 1"
            :disabled="!userStore.hasPermission('ai:model:edit')"
            @change="(v: any) => toggleEnabled(row, v)"
          />
        </template>
      </el-table-column>
      <el-table-column :label="t('common.operation')" width="240" fixed="right">
        <template #default="{ row }">
          <el-button
            v-hasPermi="'ai:model:edit'"
            link
            type="success"
            :disabled="row.isDefault === 1 || row.enabled !== 1"
            @click="handleSetDefault(row)"
          >
            {{ t('model.setDefault') }}
          </el-button>
          <el-button v-hasPermi="'ai:model:edit'" link type="primary" @click="openEdit(row)">
            {{ t('common.edit') }}
          </el-button>
          <el-button v-hasPermi="'ai:model:edit'" link type="warning" :loading="testingId === row.id" @click="handleTest(row)">
            {{ t('model.test') }}
          </el-button>
          <el-button v-hasPermi="'ai:model:remove'" link type="danger" @click="handleDelete(row)">
            {{ t('common.delete') }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pagination-bar">
      <el-pagination
        v-model:current-page="query.current"
        v-model:page-size="query.size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @size-change="loadList"
        @current-change="loadList"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="620px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item :label="t('model.name')" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('model.provider')">
              <el-select v-model="form.provider" style="width: 100%" @change="onProviderChange">
                <el-option v-for="p in providers" :key="p.value" :label="p.label" :value="p.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('model.model')" prop="model">
              <el-input v-model="form.model" :placeholder="modelPlaceholder" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="t('model.baseUrl')" prop="baseUrl">
          <el-input v-model="form.baseUrl" :placeholder="t('model.baseUrlHint')" />
        </el-form-item>
        <el-form-item :label="t('model.apiKey')">
          <el-input v-model="form.apiKey" placeholder="sk-..." :prefix-icon="Key" show-password />
          <div class="field-hint">{{ t('model.apiKeyHint') }}</div>
          <div class="api-actions">
            <el-button size="small" plain :loading="fetchingModels" :disabled="!form.baseUrl || !form.apiKey" @click="handleFetchModels">
              <el-icon style="margin-right: 4px"><Download /></el-icon>
              {{ t('model.fetchRemoteModels') }}
            </el-button>
            <el-button size="small" plain :loading="fetchingBalance" :disabled="!form.baseUrl || !form.apiKey" @click="handleFetchBalance">
              <el-icon style="margin-right: 4px"><Wallet /></el-icon>
              {{ t('model.fetchBalance') }}
            </el-button>
          </div>
          <!-- 远程模型列表 -->
          <div v-if="remoteModels.length > 0" class="remote-models">
            <div class="remote-models-header">{{ t('model.remoteModelsCount', { count: remoteModels.length }) }}</div>
            <el-select v-model="form.model" :placeholder="t('model.selectModel')" filterable style="width: 100%" @change="onRemoteModelSelect">
              <el-option v-for="m in remoteModels" :key="m" :label="m" :value="m" />
            </el-select>
          </div>
          <!-- 余额信息 -->
          <el-alert v-if="balanceInfo" :title="t('model.balanceResult') + ': ' + balanceInfo" type="info" :closable="true" show-icon @close="balanceInfo = ''" class="balance-alert" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('model.temperature')">
              <el-input-number v-model="form.temperature" :min="0" :max="2" :step="0.1" :precision="1" style="width: 100%" />
              <div class="field-hint">{{ t('model.temperatureHint') }}</div>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('model.maxTokens')">
              <el-input-number v-model="form.maxTokens" :min="256" :max="1048576" :step="256" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="t('model.systemPrompt')">
          <el-input v-model="form.systemPrompt" type="textarea" :rows="4" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('common.status')">
              <el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('model.sort')">
              <el-input-number v-model="form.sort" :min="0" :step="1" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <!-- 测试结果 -->
        <el-alert
          v-if="draftTestResult"
          :title="t('model.testSuccess', { tokens: draftTestResult.totalTokens })"
          :description="`Prompt: ${draftTestResult.promptTokens} · Completion: ${draftTestResult.completionTokens}${draftTestResult.contextWindow > 0 ? ' · ' + t('model.contextWindow') + ': ' + formatContextWindow(draftTestResult.contextWindow) : ''}`"
          type="success"
          :closable="true"
          show-icon
          @close="draftTestResult = null"
          class="test-alert"
        />
        <div v-if="draftTestResult && draftTestResult.contextWindow > 0" class="context-action">
          <el-button size="small" type="primary" plain @click="applyContextWindow">
            {{ t('model.applyContextWindow') }}: {{ formatContextWindow(draftTestResult.contextWindow) }}
          </el-button>
        </div>
        <el-alert
          v-if="draftTestError"
          :title="draftTestError"
          type="error"
          :closable="true"
          show-icon
          @close="draftTestError = ''"
          class="test-alert"
        />
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button :loading="draftTesting" @click="handleDraftTest">
          <el-icon v-if="!draftTesting" style="margin-right: 4px"><Connection /></el-icon>
          {{ t('model.testConnection') }}
        </el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">{{ t('common.confirm') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Connection, Key, Plus, Refresh, Search, Download, Wallet } from '@element-plus/icons-vue'
import {
  addModel,
  changeModelEnabled,
  deleteModel,
  getModel,
  listModels,
  listRemoteModels,
  queryModelBalance,
  setDefaultModel,
  testDraftModel,
  testModel,
  updateModel
} from '@/api/ai'
import { useUserStore } from '@/store/user'
import type { SysAiModel } from '@/types/models'

const { t } = useI18n()
const userStore = useUserStore()

const loading = ref(false)
const submitting = ref(false)
const testingId = ref<number | undefined>(undefined)
const draftTesting = ref(false)
const draftTestResult = ref<{ promptTokens: number; completionTokens: number; totalTokens: number; contextWindow: number } | null>(null)
const draftTestError = ref('')
const fetchingModels = ref(false)
const fetchingBalance = ref(false)
const remoteModels = ref<string[]>([])
const balanceInfo = ref('')
const list = ref<(SysAiModel & { _testResult?: { promptTokens: number; completionTokens: number; totalTokens: number; contextWindow: number } })[]>([])
const total = ref(0)

const query = reactive({ current: 1, size: 10, keyword: '' })

// ── 协议预设 ──
interface ProviderPreset {
  value: string
  label: string
  baseUrl: string
  modelHint: string
}
const providers = computed<ProviderPreset[]>(() => [
  { value: 'openai', label: t('model.providerOpenai'), baseUrl: 'https://api.openai.com/v1', modelHint: 'gpt-4o-mini' },
  { value: 'deepseek', label: t('model.providerDeepseek'), baseUrl: 'https://api.deepseek.com', modelHint: 'deepseek-v4-flash' },
  { value: 'moonshot', label: t('model.providerMoonshot'), baseUrl: 'https://api.moonshot.cn/v1', modelHint: 'kimi-k2.6' },
  { value: 'zhipu', label: t('model.providerZhipu'), baseUrl: 'https://open.bigmodel.cn/api/paas/v4', modelHint: 'glm-5.3' },
  { value: 'qwen', label: t('model.providerQwen'), baseUrl: 'https://dashscope.aliyuncs.com/compatible-mode/v1', modelHint: 'qwen3.8-max' },
  { value: 'siliconflow', label: t('model.providerSiliconFlow'), baseUrl: 'https://api.siliconflow.cn/v1', modelHint: 'Qwen/Qwen2.5-7B-Instruct' },
  { value: 'ollama', label: t('model.providerOllama'), baseUrl: 'http://localhost:11434/v1', modelHint: 'llama3.2' },
  { value: 'custom', label: t('model.providerCustom'), baseUrl: '', modelHint: '' }
])

const modelPlaceholder = computed(() => {
  const p = providers.value.find((x) => x.value === form.provider)
  return p?.modelHint || 'gpt-4o-mini'
})

function providerLabel(value: string): string {
  return providers.value.find((x) => x.value === value)?.label || value
}

function providerTagType(value: string): 'primary' | 'success' | 'warning' | 'info' | 'danger' {
  const known = providers.value.find((x) => x.value === value)
  return known ? 'primary' : 'info'
}

function onProviderChange(val: string) {
  const preset = providers.value.find((x) => x.value === val)
  if (preset && preset.baseUrl) {
    form.baseUrl = preset.baseUrl
  }
  if (preset && preset.modelHint && !form.model) {
    form.model = preset.modelHint
  }
}

const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const emptyForm = (): SysAiModel => ({
  id: undefined,
  name: '',
  provider: 'deepseek',
  baseUrl: 'https://api.deepseek.com',
  apiKey: '',
  model: '',
  temperature: 0.7,
  maxTokens: 2048,
  systemPrompt: '',
  enabled: 1,
  isDefault: 0,
  sort: 0
})
const form = reactive<SysAiModel>(emptyForm())

const dialogTitle = computed(() => (form.id ? t('common.edit') : t('common.add')))

const rules: FormRules = {
  name: [{ required: true, message: t('common.required'), trigger: 'blur' }],
  baseUrl: [{ required: true, message: t('common.required'), trigger: 'blur' }],
  model: [{ required: true, message: t('common.required'), trigger: 'blur' }]
}

async function loadList() {
  loading.value = true
  try {
    const res = await listModels({ ...query })
    list.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.current = 1
  loadList()
}

function resetQuery() {
  query.keyword = ''
  query.current = 1
  loadList()
}

function openAdd() {
  Object.assign(form, emptyForm())
  draftTestResult.value = null
  draftTestError.value = ''
  remoteModels.value = []
  balanceInfo.value = ''
  dialogVisible.value = true
}

async function openEdit(row: SysAiModel) {
  Object.assign(form, emptyForm(), row)
  form.apiKey = ''
  draftTestResult.value = null
  draftTestError.value = ''
  remoteModels.value = []
  balanceInfo.value = ''
  dialogVisible.value = true
  try {
    const detail = await getModel(row.id!)
    Object.assign(form, { ...detail, apiKey: '' })
  } catch {
    /* ignore */
  }
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, emptyForm())
  draftTestResult.value = null
  draftTestError.value = ''
  remoteModels.value = []
  balanceInfo.value = ''
}

async function submitForm() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      const payload = { ...form }
      if (form.id && !payload.apiKey) delete (payload as any).apiKey
      if (form.id) {
        await updateModel(payload)
      } else {
        await addModel(payload)
      }
      ElMessage.success(t('common.success'))
      dialogVisible.value = false
      loadList()
    } finally {
      submitting.value = false
    }
  })
}

async function toggleEnabled(row: SysAiModel, val: boolean) {
  const enabled = val ? 1 : 0
  try {
    await changeModelEnabled(row.id!, enabled)
    row.enabled = enabled
    ElMessage.success(t('common.success'))
  } catch {
    /* 失败时开关回弹 */
  }
}

async function handleSetDefault(row: SysAiModel) {
  await setDefaultModel(row.id!)
  ElMessage.success(t('common.success'))
  loadList()
}

async function handleTest(row: SysAiModel & { _testResult?: any }) {
  testingId.value = row.id
  try {
    const result = await testModel(row.id!)
    row._testResult = result
    ElMessage.success(t('model.testSuccess', { tokens: result.totalTokens }))
  } catch (err: any) {
    ElMessage.error(err?.message || t('model.testFail'))
  } finally {
    testingId.value = undefined
  }
}

async function handleDraftTest() {
  if (!form.baseUrl || !form.model) {
    ElMessage.warning(t('model.testFillFirst'))
    return
  }
  draftTesting.value = true
  draftTestResult.value = null
  draftTestError.value = ''
  try {
    const result = await testDraftModel({
      id: form.id,
      provider: form.provider,
      baseUrl: form.baseUrl,
      apiKey: form.apiKey || undefined,
      model: form.model,
      temperature: form.temperature
    })
    draftTestResult.value = result
  } catch (err: any) {
    draftTestError.value = err?.message || t('model.testFail')
  } finally {
    draftTesting.value = false
  }
}

async function handleDelete(row: SysAiModel) {
  if (row.isDefault === 1) {
    ElMessage.warning(t('model.cannotDeleteDefault'))
    return
  }
  await ElMessageBox.confirm(t('common.deleteConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  await deleteModel(row.id!)
  ElMessage.success(t('common.success'))
  loadList()
}

onMounted(loadList)

/** 格式化上下文窗口大小，如 65536 -> "64K", 131072 -> "128K", 1048576 -> "1M" */
function formatContextWindow(tokens: number): string {
  if (tokens >= 1048576) {
    const m = tokens / 1048576
    return `${Number.isInteger(m) ? m : m.toFixed(1)}M`
  }
  if (tokens >= 1024) {
    const k = tokens / 1024
    return `${Number.isInteger(k) ? k : k.toFixed(0)}K`
  }
  return String(tokens)
}

/** 将测试得到的上下文窗口应用到表单的 maxTokens 字段 */
function applyContextWindow() {
  if (draftTestResult.value && draftTestResult.value.contextWindow > 0) {
    form.maxTokens = draftTestResult.value.contextWindow
    ElMessage.success(t('model.maxTokensApplied', { value: formatContextWindow(draftTestResult.value.contextWindow) }))
  }
}

/** 查询供应商可用模型列表 */
async function handleFetchModels() {
  if (!form.apiKey) {
    ElMessage.warning(t('model.noApiKey'))
    return
  }
  fetchingModels.value = true
  try {
    const raw = await listRemoteModels({ baseUrl: form.baseUrl, apiKey: form.apiKey })
    // 解析 OpenAI 格式 { data: [{ id: "model-name" }, ...] }
    const parsed = JSON.parse(raw)
    const models: string[] = (parsed.data || []).map((m: any) => m.id || m.name || m).filter(Boolean)
    if (models.length === 0) {
      ElMessage.warning('未查询到可用模型')
      return
    }
    remoteModels.value = models.sort()
    ElMessage.success(t('model.remoteModelsCount', { count: models.length }))
  } catch (err: any) {
    ElMessage.error(err?.message || '查询模型列表失败')
    remoteModels.value = []
  } finally {
    fetchingModels.value = false
  }
}

/** 远程模型下拉选择 */
function onRemoteModelSelect(val: string) {
  form.model = val
}

/** 查询供应商账户余额 */
async function handleFetchBalance() {
  if (!form.apiKey) {
    ElMessage.warning(t('model.noApiKey'))
    return
  }
  fetchingBalance.value = true
  try {
    const raw = await queryModelBalance({ baseUrl: form.baseUrl, apiKey: form.apiKey })
    const parsed = JSON.parse(raw)
    // Kimi 余额格式: { data: { available_balance, used_balance, ... } }
    const data = parsed.data || parsed
    const parts: string[] = []
    if (data.available_balance != null) parts.push(`可用: ${data.available_balance}`)
    if (data.used_balance != null) parts.push(`已用: ${data.used_balance}`)
    if (data.total_balance != null) parts.push(`总计: ${data.total_balance}`)
    balanceInfo.value = parts.length > 0 ? parts.join('，') : raw
  } catch (err: any) {
    ElMessage.error(err?.message || '查询余额失败')
    balanceInfo.value = ''
  } finally {
    fetchingBalance.value = false
  }
}
</script>

<style scoped>
.table-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
.toolbar-tip {
  flex: 1;
}
.ml6 {
  margin-left: 6px;
}
.field-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.4;
  margin-top: 2px;
}
.test-pending {
  color: var(--el-text-color-placeholder);
}
.test-result {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.test-alert {
  margin-bottom: 12px;
}
.context-action {
  margin-bottom: 12px;
}
.api-actions {
  display: flex;
  gap: 8px;
  margin-top: 6px;
}
.remote-models {
  margin-top: 8px;
}
.remote-models-header {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-bottom: 4px;
}
.balance-alert {
  margin-top: 8px;
}
</style>
