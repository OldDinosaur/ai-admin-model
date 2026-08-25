<template>
  <div class="app-container">
    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('common.keyword')">
          <el-input
            v-model="query.keyword"
            :placeholder="t('user.username') + ' / ' + t('user.nickname')"
            clearable
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          />
        </el-form-item>
        <el-form-item :label="t('common.status')">
          <el-select v-model="query.status" clearable :placeholder="t('common.all')" style="width: 120px">
            <el-option :label="t('common.normal')" :value="1" />
            <el-option :label="t('common.disabled')" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="resetQuery">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 工具栏 -->
    <div class="table-toolbar">
      <el-button v-hasPermi="'system:user:add'" type="primary" :icon="Plus" @click="openAdd">
        {{ t('common.add') }}
      </el-button>
    </div>

    <!-- 表格 -->
    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="username" :label="t('user.username')" min-width="120" />
      <el-table-column prop="nickname" :label="t('user.nickname')" min-width="120" />
      <el-table-column :label="t('user.roles')" min-width="160">
        <template #default="{ row }">
          <el-tag v-for="rid in row.roleIds || []" :key="rid" size="small" class="mr4">
            {{ roleName(rid) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="phone" :label="t('user.phone')" min-width="120" />
      <el-table-column :label="t('user.tokenQuota')" min-width="140" align="center">
        <template #default="{ row }">
          <span v-if="row.tokenQuota === 0 || row.tokenQuota == null" class="quota-unlimited">{{ t('user.quotaUnlimited') }}</span>
          <span v-else>
            <el-progress
              :percentage="Math.min(100, Math.round(((row.tokenUsed || 0) / row.tokenQuota) * 100))"
              :stroke-width="14"
              :text-inside="true"
              :status="(row.tokenUsed || 0) >= row.tokenQuota ? 'exception' : 'success'"
              style="min-width: 100px"
            />
            <div class="quota-text">{{ formatNum(row.tokenUsed || 0) }} / {{ formatNum(row.tokenQuota) }}</div>
          </span>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="100" align="center">
        <template #default="{ row }">
          <el-switch
            :model-value="row.status === 1"
            :disabled="!userStore.hasPermission('system:user:edit') || row.username === 'admin'"
            @change="(v: any) => toggleStatus(row, v)"
          />
        </template>
      </el-table-column>
      <el-table-column prop="createTime" :label="t('common.createTime')" min-width="170" />
      <el-table-column :label="t('common.operation')" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'system:user:edit'" link type="primary" @click="openEdit(row)">
            {{ t('common.edit') }}
          </el-button>
          <el-button
            v-hasPermi="'system:user:resetPwd'"
            link
            type="warning"
            @click="handleResetPwd(row)"
          >
            {{ t('user.resetPwd') }}
          </el-button>
          <el-button
            v-hasPermi="'system:user:remove'"
            link
            type="danger"
            :disabled="row.username === 'admin'"
            @click="handleDelete(row)"
          >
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

    <!-- 新增/编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="560px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item :label="t('user.username')" prop="username">
          <el-input v-model="form.username" :disabled="!!form.id" />
        </el-form-item>
        <el-form-item v-if="!form.id" :label="t('user.password')" prop="password">
          <el-input v-model="form.password" type="password" show-password />
        </el-form-item>
        <el-form-item :label="t('user.nickname')" prop="nickname">
          <el-input v-model="form.nickname" />
        </el-form-item>
        <el-form-item :label="t('user.email')" prop="email">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item :label="t('user.phone')" prop="phone">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item :label="t('user.gender')">
          <el-radio-group v-model="form.gender">
            <el-radio :value="1">{{ t('user.male') }}</el-radio>
            <el-radio :value="2">{{ t('user.female') }}</el-radio>
            <el-radio :value="0">{{ t('user.unknown') }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('user.roles')">
          <el-select v-model="form.roleIds" multiple style="width: 100%">
            <el-option v-for="r in allRoles" :key="r.id" :label="r.name" :value="r.id!" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('common.status')">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">{{ t('common.normal') }}</el-radio>
            <el-radio :value="0">{{ t('common.disabled') }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('common.remark')">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item :label="t('user.tokenQuota')">
          <el-input-number
            v-model="form.tokenQuota"
            :min="0"
            :step="10000"
            :step-strictly="false"
            style="width: 100%"
            :placeholder="t('user.tokenQuotaHint')"
          />
          <div class="form-tip">{{ t('user.tokenQuotaTip') }}</div>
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
import {
  addUser,
  changeUserStatus,
  deleteUser,
  getUser,
  listUsers,
  resetUserPassword,
  updateUser
} from '@/api/user'
import { listAllRoles } from '@/api/role'
import { useUserStore } from '@/store/user'
import type { SysRole, SysUser } from '@/types/models'

const { t } = useI18n()
const userStore = useUserStore()

const loading = ref(false)
const submitting = ref(false)
const list = ref<SysUser[]>([])
const total = ref(0)
const allRoles = ref<SysRole[]>([])

const query = reactive({ current: 1, size: 10, keyword: '', status: undefined as number | undefined })

const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const emptyForm = (): SysUser & { password?: string } => ({
  id: undefined,
  username: '',
  password: '',
  nickname: '',
  email: '',
  phone: '',
  gender: 0,
  status: 1,
  roleIds: [],
  remark: '',
  tokenQuota: 0,
  tokenUsed: 0
})
const form = reactive<SysUser & { password?: string }>(emptyForm())

const dialogTitle = computed(() => (form.id ? t('common.edit') : t('common.add')))

const rules: FormRules = {
  username: [{ required: true, message: t('common.required'), trigger: 'blur' }],
  password: [{ required: true, min: 6, message: t('common.required'), trigger: 'blur' }],
  nickname: [{ required: true, message: t('common.required'), trigger: 'blur' }],
  email: [{ type: 'email', message: 'Email', trigger: 'blur' }]
}

function roleName(id: number) {
  return allRoles.value.find((r) => r.id === id)?.name || id
}

function formatNum(n: number): string {
  if (n >= 1_000_000) return (n / 1_000_000).toFixed(1) + 'M'
  if (n >= 1_000) return (n / 1_000).toFixed(1) + 'K'
  return String(n)
}

async function loadList() {
  loading.value = true
  try {
    const res = await listUsers({ ...query })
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
  query.current = 1
  loadList()
}

function openAdd() {
  Object.assign(form, emptyForm())
  dialogVisible.value = true
}

async function openEdit(row: SysUser) {
  // 通过详情接口获取完整数据（含 roleIds），分页查询不返回 roleIds
  try {
    const detail = await getUser(row.id!)
    Object.assign(form, emptyForm(), { ...detail, password: '' })
  } catch {
    Object.assign(form, emptyForm(), { ...row, password: '' })
  }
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
        await updateUser({ ...form })
      } else {
        await addUser({ ...form })
      }
      ElMessage.success(t('common.success'))
      dialogVisible.value = false
      loadList()
    } finally {
      submitting.value = false
    }
  })
}

async function toggleStatus(row: SysUser, val: boolean) {
  const status = val ? 1 : 0
  try {
    await changeUserStatus(row.id!, status)
    row.status = status
    ElMessage.success(t('common.success'))
  } catch {
    /* 失败时开关自动回弹（未修改 row.status） */
  }
}

async function handleResetPwd(row: SysUser) {
  const { value } = await ElMessageBox.prompt(t('user.newPassword'), t('user.resetPwd'), {
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel'),
    inputType: 'password',
    inputValidator: (v) => (v && v.length >= 6 ? true : '≥ 6')
  }).catch(() => ({ value: null }))
  if (!value) return
  await resetUserPassword(row.id!, value)
  ElMessage.success(t('common.success'))
}

async function handleDelete(row: SysUser) {
  await ElMessageBox.confirm(t('common.deleteConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  await deleteUser(row.id!)
  ElMessage.success(t('common.success'))
  loadList()
}

onMounted(async () => {
  try {
    allRoles.value = await listAllRoles()
  } catch {
    /* ignore */
  }
  loadList()
})
</script>

<style scoped>
.table-toolbar {
  margin-bottom: 12px;
}
.mr4 {
  margin-right: 4px;
}
.quota-unlimited {
  color: var(--el-color-success);
  font-weight: 600;
}
.quota-text {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 2px;
}
.form-tip {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin-top: 4px;
}
</style>
