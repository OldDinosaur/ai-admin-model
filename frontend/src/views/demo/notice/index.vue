<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('common.keyword')">
          <el-input
            v-model="query.keyword"
            :placeholder="t('notice.keywordPlaceholder')"
            clearable
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
        </el-form-item>
        <el-form-item :label="t('notice.type')">
          <el-select v-model="query.type" clearable style="width: 120px" @change="handleSearch">
            <el-option :label="t('notice.typeNotify')" :value="1" />
            <el-option :label="t('notice.typeAnnounce')" :value="2" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('common.status')">
          <el-select v-model="query.status" clearable style="width: 120px" @change="handleSearch">
            <el-option :label="t('notice.draft')" :value="0" />
            <el-option :label="t('notice.published')" :value="1" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="resetQuery">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="table-toolbar">
      <el-button v-hasPermi="'demo:notice:add'" type="primary" :icon="Plus" @click="openAdd">
        {{ t('common.add') }}
      </el-button>
      <el-button v-hasPermi="'demo:notice:export'" :icon="Download" :loading="exporting" @click="handleExport">
        {{ t('notice.export') }}
      </el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="title" :label="t('notice.title')" min-width="180" show-overflow-tooltip />
      <el-table-column prop="content" :label="t('notice.content')" min-width="220" show-overflow-tooltip />
      <el-table-column :label="t('notice.type')" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="row.type === 2 ? 'warning' : 'info'" size="small">
            {{ row.type === 2 ? t('notice.typeAnnounce') : t('notice.typeNotify') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? t('notice.published') : t('notice.draft') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" :label="t('common.createTime')" width="170" align="center" />
      <el-table-column :label="t('common.operation')" width="160" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'demo:notice:edit'" link type="primary" @click="openEdit(row)">
            {{ t('common.edit') }}
          </el-button>
          <el-button v-hasPermi="'demo:notice:remove'" link type="danger" @click="handleDelete(row)">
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="600px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item :label="t('notice.title')" prop="title">
          <el-input v-model="form.title" maxlength="100" show-word-limit />
        </el-form-item>
        <el-form-item :label="t('notice.content')">
          <el-input v-model="form.content" type="textarea" :rows="5" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('notice.type')">
              <el-select v-model="form.type" style="width: 100%">
                <el-option :label="t('notice.typeNotify')" :value="1" />
                <el-option :label="t('notice.typeAnnounce')" :value="2" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('common.status')">
              <el-select v-model="form.status" style="width: 100%">
                <el-option :label="t('notice.draft')" :value="0" />
                <el-option :label="t('notice.published')" :value="1" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">{{ t('common.confirm') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Download, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { addNotice, deleteNotice, exportNotices, listNotices, updateNotice } from '@/api/demo'
import type { DemoNotice } from '@/types/models'

const { t } = useI18n()

const loading = ref(false)
const submitting = ref(false)
const exporting = ref(false)
const list = ref<DemoNotice[]>([])
const total = ref(0)

const query = reactive<{ current: number; size: number; keyword: string; status?: number; type?: number }>({
  current: 1,
  size: 10,
  keyword: '',
  status: undefined,
  type: undefined
})

const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const emptyForm = (): DemoNotice => ({ id: undefined, title: '', content: '', type: 1, status: 0 })
const form = reactive<DemoNotice>(emptyForm())

const dialogTitle = computed(() => (form.id ? t('common.edit') : t('common.add')))

const rules: FormRules = {
  title: [{ required: true, message: t('common.required'), trigger: 'blur' }]
}

async function loadList() {
  loading.value = true
  try {
    const res = await listNotices({ ...query })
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
  query.type = undefined
  query.current = 1
  loadList()
}

function openAdd() {
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(row: DemoNotice) {
  Object.assign(form, emptyForm(), row)
  dialogVisible.value = true
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, emptyForm())
}

async function submitForm() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    submitting.value = true
    try {
      if (form.id) {
        await updateNotice({ ...form })
      } else {
        await addNotice({ ...form })
      }
      ElMessage.success(t('common.success'))
      dialogVisible.value = false
      loadList()
    } finally {
      submitting.value = false
    }
  })
}

async function handleDelete(row: DemoNotice) {
  await ElMessageBox.confirm(t('common.deleteConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  await deleteNotice(row.id!)
  ElMessage.success(t('common.success'))
  loadList()
}

async function handleExport() {
  exporting.value = true
  try {
    const blob = await exportNotices({ ...query })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = 'notices.csv'
    link.click()
    window.URL.revokeObjectURL(url)
  } finally {
    exporting.value = false
  }
}

onMounted(loadList)
</script>

<style scoped>
.table-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}
</style>
