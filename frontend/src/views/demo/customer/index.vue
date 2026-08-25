<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('common.keyword')">
          <el-input
            v-model="query.keyword"
            :placeholder="t('customer.keywordPlaceholder')"
            clearable
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
        </el-form-item>
        <el-form-item :label="t('customer.level')">
          <el-select v-model="query.level" clearable style="width: 120px" @change="handleSearch">
            <el-option :label="t('customer.levelNormal')" :value="1" />
            <el-option :label="t('customer.levelVip')" :value="2" />
            <el-option :label="t('customer.levelStrategy')" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('common.status')">
          <el-select v-model="query.status" clearable style="width: 120px" @change="handleSearch">
            <el-option :label="t('customer.statusPotential')" :value="0" />
            <el-option :label="t('customer.statusActive')" :value="1" />
            <el-option :label="t('customer.statusLost')" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="resetQuery">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="table-toolbar">
      <el-button v-hasPermi="'demo:customer:add'" type="primary" :icon="Plus" @click="openAdd">
        {{ t('common.add') }}
      </el-button>
      <el-button v-hasPermi="'demo:customer:add'" :icon="Upload" :loading="importing" @click="triggerImport">
        {{ t('customer.import') }}
      </el-button>
      <el-button v-hasPermi="'demo:customer:export'" :icon="Download" :loading="exporting" @click="handleExport">
        {{ t('customer.export') }}
      </el-button>
      <input
        ref="fileInputRef"
        type="file"
        accept=".csv"
        style="display: none"
        @change="handleImport"
      />
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="name" :label="t('customer.name')" min-width="140" show-overflow-tooltip />
      <el-table-column prop="contactPerson" :label="t('customer.contactPerson')" min-width="100" show-overflow-tooltip />
      <el-table-column prop="phone" :label="t('customer.phone')" min-width="130" show-overflow-tooltip />
      <el-table-column prop="email" :label="t('customer.email')" min-width="180" show-overflow-tooltip />
      <el-table-column prop="company" :label="t('customer.company')" min-width="160" show-overflow-tooltip />
      <el-table-column :label="t('customer.level')" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="levelTagType(row.level)" size="small">
            {{ levelText(row.level) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">
            {{ statusText(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" :label="t('common.createTime')" width="170" align="center" />
      <el-table-column :label="t('common.operation')" width="160" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'demo:customer:edit'" link type="primary" @click="openEdit(row)">
            {{ t('common.edit') }}
          </el-button>
          <el-button v-hasPermi="'demo:customer:remove'" link type="danger" @click="handleDelete(row)">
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="720px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('customer.name')" prop="name">
              <el-input v-model="form.name" maxlength="100" show-word-limit />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('customer.contactPerson')">
              <el-input v-model="form.contactPerson" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('customer.phone')">
              <el-input v-model="form.phone" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('customer.email')">
              <el-input v-model="form.email" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="t('customer.company')">
          <el-input v-model="form.company" />
        </el-form-item>
        <el-form-item :label="t('customer.address')">
          <el-input v-model="form.address" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('customer.level')">
              <el-select v-model="form.level" style="width: 100%">
                <el-option :label="t('customer.levelNormal')" :value="1" />
                <el-option :label="t('customer.levelVip')" :value="2" />
                <el-option :label="t('customer.levelStrategy')" :value="3" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('common.status')">
              <el-select v-model="form.status" style="width: 100%">
                <el-option :label="t('customer.statusPotential')" :value="0" />
                <el-option :label="t('customer.statusActive')" :value="1" />
                <el-option :label="t('customer.statusLost')" :value="2" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item :label="t('common.remark')">
          <el-input v-model="form.remark" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>

      <!-- 附件区域：仅在编辑已有客户时显示 -->
      <template v-if="form.id">
        <el-divider content-position="left">{{ t('customer.attachments') }}</el-divider>
        <div class="attachment-area">
          <el-upload
            :show-file-list="false"
            :auto-upload="true"
            :http-request="handleUploadAttachment"
            accept=".pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.jpg,.jpeg,.png,.gif,.zip,.rar"
          >
            <el-button :icon="Upload" :loading="attUploading" size="small">
              {{ t('customer.uploadAttachment') }}
            </el-button>
          </el-upload>
          <el-table v-loading="attLoading" :data="attachments" size="small" class="att-table">
            <el-table-column prop="fileName" :label="t('customer.fileName')" min-width="200" show-overflow-tooltip />
            <el-table-column :label="t('customer.fileSize')" width="100" align="center">
              <template #default="{ row }">{{ formatFileSize(row.fileSize) }}</template>
            </el-table-column>
            <el-table-column prop="createTime" :label="t('common.createTime')" width="170" align="center" />
            <el-table-column :label="t('common.operation')" width="130" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="downloadAtt(row)">{{ t('customer.download') }}</el-button>
                <el-button v-hasPermi="'demo:customer:edit'" link type="danger" @click="deleteAtt(row)">{{ t('common.delete') }}</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!attLoading && attachments.length === 0" :description="t('customer.noAttachments')" :image-size="60" />
        </div>
      </template>

      <template #footer>
        <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">
          {{ t('common.confirm') }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Download, Plus, Refresh, Search, Upload } from '@element-plus/icons-vue'
import { addCustomer, deleteCustomer, exportCustomers, importCustomers, listCustomers, updateCustomer, listAttachments, saveAttachment, deleteAttachment } from '@/api/demo'
import { downloadFile } from '@/api/common'
import type { DemoCustomer, DemoCustomerAttachment } from '@/types/models'
import type { UploadRequestOptions } from 'element-plus'

const { t } = useI18n()

const loading = ref(false)
const submitting = ref(false)
const exporting = ref(false)
const importing = ref(false)
const list = ref<DemoCustomer[]>([])
const total = ref(0)
const fileInputRef = ref<HTMLInputElement>()

const query = reactive<{ current: number; size: number; keyword: string; status?: number; level?: number }>({
  current: 1,
  size: 10,
  keyword: '',
  status: undefined,
  level: undefined
})

const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const emptyForm = (): DemoCustomer => ({
  id: undefined,
  name: '',
  contactPerson: '',
  phone: '',
  email: '',
  company: '',
  address: '',
  level: 1,
  status: 0,
  remark: ''
})
const form = reactive<DemoCustomer>(emptyForm())

// 附件相关
const attachments = ref<DemoCustomerAttachment[]>([])
const attLoading = ref(false)
const attUploading = ref(false)

const dialogTitle = computed(() => (form.id ? t('common.edit') : t('common.add')))

const rules: FormRules = {
  name: [{ required: true, message: t('common.required'), trigger: 'blur' }]
}

function levelText(level?: number) {
  if (level === 2) return t('customer.levelVip')
  if (level === 3) return t('customer.levelStrategy')
  return t('customer.levelNormal')
}

function levelTagType(level?: number) {
  if (level === 3) return 'danger'
  if (level === 2) return 'warning'
  return 'info'
}

function statusText(status?: number) {
  if (status === 1) return t('customer.statusActive')
  if (status === 2) return t('customer.statusLost')
  return t('customer.statusPotential')
}

function statusTagType(status?: number) {
  if (status === 1) return 'success'
  if (status === 2) return 'danger'
  return 'info'
}

async function loadList() {
  loading.value = true
  try {
    const res = await listCustomers({ ...query })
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
  query.status = undefined
  query.level = undefined
  query.current = 1
  loadList()
}

function openAdd() {
  Object.assign(form, emptyForm())
  attachments.value = []
  dialogVisible.value = true
}

async function openEdit(row: DemoCustomer) {
  Object.assign(form, emptyForm(), row)
  dialogVisible.value = true
  // 加载附件列表
  if (row.id) {
    attLoading.value = true
    try {
      attachments.value = await listAttachments(row.id)
    } finally {
      attLoading.value = false
    }
  }
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, emptyForm())
  attachments.value = []
}

async function submitForm() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      if (form.id) {
        await updateCustomer({ ...form })
      } else {
        await addCustomer({ ...form })
      }
      ElMessage.success(t('common.success'))
      dialogVisible.value = false
      loadList()
    } finally {
      submitting.value = false
    }
  })
}

async function handleDelete(row: DemoCustomer) {
  await ElMessageBox.confirm(t('common.deleteConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  await deleteCustomer(row.id!)
  ElMessage.success(t('common.success'))
  loadList()
}

async function handleExport() {
  exporting.value = true
  try {
    const blob = await exportCustomers({ ...query })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = 'customers.csv'
    link.click()
    window.URL.revokeObjectURL(url)
  } finally {
    exporting.value = false
  }
}

function triggerImport() {
  fileInputRef.value?.click()
}

async function handleImport(event: Event) {
  const target = event.target as HTMLInputElement
  const file = target.files?.[0]
  if (!file) return
  importing.value = true
  try {
    const res = await importCustomers(file)
    ElMessage.success(
      t('customer.importSuccess')
        .replace('{total}', String(res.total))
        .replace('{success}', String(res.success))
        .replace('{skipped}', String(res.skipped))
    )
    loadList()
  } finally {
    importing.value = false
    target.value = '' // reset so same file can be re-selected
  }
}

onMounted(loadList)

// ---- 附件相关 ----

async function handleUploadAttachment(options: UploadRequestOptions) {
  if (!form.id || !options.file) return
  attUploading.value = true
  try {
    // 第一步：统一上传接口上传文件
    const { uploadFile } = await import('@/api/common')
    const uploadRes = await uploadFile(options.file as File, 'customer')
    // 第二步：保存附件记录到客户
    await saveAttachment(form.id, {
      fileName: uploadRes.fileName,
      filePath: uploadRes.filePath,
      fileSize: uploadRes.fileSize,
      mimeType: uploadRes.mimeType
    })
    attachments.value = await listAttachments(form.id)
    ElMessage.success(t('common.success'))
  } finally {
    attUploading.value = false
  }
}

function downloadAtt(row: DemoCustomerAttachment) {
  if (row.filePath) {
    downloadFile(row.filePath).then(blob => {
      const link = document.createElement('a')
      link.href = window.URL.createObjectURL(blob)
      link.download = row.fileName || 'download'
      link.click()
      window.URL.revokeObjectURL(link.href)
    })
  }
}

async function deleteAtt(row: DemoCustomerAttachment) {
  await ElMessageBox.confirm(t('common.deleteConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  if (!row.id) return
  await deleteAttachment(row.id)
  ElMessage.success(t('common.success'))
  if (form.id) {
    attachments.value = await listAttachments(form.id)
  }
}

function formatFileSize(bytes?: number) {
  if (!bytes) return '-'
  if (bytes < 1024) return bytes + ' B'
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return (bytes / 1024 / 1024).toFixed(1) + ' MB'
}
</script>

<style scoped>
.table-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
.attachment-area {
  margin-bottom: 12px;
}
.att-table {
  margin-top: 10px;
}
</style>
