<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('i18nMgr.lang')">
          <el-select v-model="query.lang" clearable :placeholder="t('common.all')" style="width: 140px" @change="handleSearch">
            <el-option label="简体中文" value="zh-CN" />
            <el-option label="English" value="en-US" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('common.keyword')">
          <el-input
            v-model="query.keyword"
            :placeholder="t('i18nMgr.key') + ' / ' + t('i18nMgr.value')"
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
      <el-button v-hasPermi="'i18n:message:add'" type="primary" :icon="Plus" @click="openAdd">
        {{ t('common.add') }}
      </el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="lang" :label="t('i18nMgr.lang')" width="110" />
      <el-table-column prop="msgKey" :label="t('i18nMgr.key')" min-width="180" show-overflow-tooltip />
      <el-table-column prop="msgValue" :label="t('i18nMgr.value')" min-width="200" show-overflow-tooltip />
      <el-table-column prop="module" :label="t('i18nMgr.module')" width="120" />
      <el-table-column :label="t('common.operation')" width="150" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'i18n:message:edit'" link type="primary" @click="openEdit(row)">
            {{ t('common.edit') }}
          </el-button>
          <el-button v-hasPermi="'i18n:message:remove'" link type="danger" @click="handleDelete(row)">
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item :label="t('i18nMgr.lang')" prop="lang">
          <el-select v-model="form.lang" style="width: 100%">
            <el-option label="简体中文 (zh-CN)" value="zh-CN" />
            <el-option label="English (en-US)" value="en-US" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('i18nMgr.key')" prop="msgKey">
          <el-input v-model="form.msgKey" placeholder="menu.user" />
        </el-form-item>
        <el-form-item :label="t('i18nMgr.value')" prop="msgValue">
          <el-input v-model="form.msgValue" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item :label="t('i18nMgr.module')">
          <el-input v-model="form.module" placeholder="menu / common ..." />
        </el-form-item>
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
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { addI18n, deleteI18n, listI18n, updateI18n } from '@/api/i18n'
import type { SysI18n } from '@/types/models'

const { t } = useI18n()

const loading = ref(false)
const submitting = ref(false)
const list = ref<SysI18n[]>([])
const total = ref(0)

const query = reactive({ current: 1, size: 10, lang: '', keyword: '' })

const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const emptyForm = (): SysI18n => ({ id: undefined, lang: 'zh-CN', msgKey: '', msgValue: '', module: '' })
const form = reactive<SysI18n>(emptyForm())

const dialogTitle = computed(() => (form.id ? t('common.edit') : t('common.add')))

const rules: FormRules = {
  lang: [{ required: true, message: t('common.required'), trigger: 'change' }],
  msgKey: [{ required: true, message: t('common.required'), trigger: 'blur' }],
  msgValue: [{ required: true, message: t('common.required'), trigger: 'blur' }]
}

async function loadList() {
  loading.value = true
  try {
    const res = await listI18n({ ...query })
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
  query.lang = ''
  query.keyword = ''
  query.current = 1
  loadList()
}

function openAdd() {
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

function openEdit(row: SysI18n) {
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
        await updateI18n({ ...form })
      } else {
        await addI18n({ ...form })
      }
      ElMessage.success(t('common.success'))
      dialogVisible.value = false
      loadList()
    } finally {
      submitting.value = false
    }
  })
}

async function handleDelete(row: SysI18n) {
  await ElMessageBox.confirm(t('common.deleteConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  await deleteI18n(row.id!)
  ElMessage.success(t('common.success'))
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.table-toolbar {
  margin-bottom: 12px;
}
</style>
