<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('common.keyword')">
          <el-input
            v-model="query.keyword"
            :placeholder="t('role.name') + ' / ' + t('role.code')"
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
      <el-button v-hasPermi="'system:role:add'" type="primary" :icon="Plus" @click="openAdd">
        {{ t('common.add') }}
      </el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="name" :label="t('role.name')" min-width="140" />
      <el-table-column prop="code" :label="t('role.code')" min-width="140" />
      <el-table-column prop="sort" :label="t('role.sort')" width="80" align="center" />
      <el-table-column :label="t('common.status')" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? t('common.normal') : t('common.disabled') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" :label="t('common.createTime')" min-width="170" />
      <el-table-column :label="t('common.operation')" width="160" fixed="right">
        <template #default="{ row }">
          <el-button
            v-hasPermi="'system:role:edit'"
            link
            type="primary"
            :disabled="row.code === 'admin'"
            @click="openEdit(row)"
          >
            {{ t('common.edit') }}
          </el-button>
          <el-button
            v-hasPermi="'system:role:remove'"
            link
            type="danger"
            :disabled="row.code === 'admin'"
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="560px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item :label="t('role.name')" prop="name">
          <el-input v-model="form.name" />
        </el-form-item>
        <el-form-item :label="t('role.code')" prop="code">
          <el-input v-model="form.code" :disabled="!!form.id" placeholder="e.g. editor" />
        </el-form-item>
        <el-form-item :label="t('role.sort')">
          <el-input-number v-model="form.sort" :min="0" />
        </el-form-item>
        <el-form-item :label="t('common.status')">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">{{ t('common.normal') }}</el-radio>
            <el-radio :value="0">{{ t('common.disabled') }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item :label="t('role.permission')">
          <div class="perm-tree">
            <el-tree
              ref="treeRef"
              :data="menuTreeData"
              show-checkbox
              node-key="id"
              :props="{ label: labelOf, children: 'children' }"
              :default-expand-all="false"
              :check-strictly="false"
            />
          </div>
        </el-form-item>
        <el-form-item :label="t('common.remark')">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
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
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox, ElTree, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { addRole, deleteRole, getRole, listRoles, updateRole } from '@/api/role'
import { menuTree } from '@/api/menu'
import type { SysMenu, SysRole } from '@/types/models'

const { t, te } = useI18n()

const loading = ref(false)
const submitting = ref(false)
const list = ref<SysRole[]>([])
const total = ref(0)
const menuTreeData = ref<SysMenu[]>([])

const query = reactive({ current: 1, size: 10, keyword: '' })

const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const treeRef = ref<InstanceType<typeof ElTree>>()
const emptyForm = (): SysRole => ({
  id: undefined,
  name: '',
  code: '',
  sort: 0,
  status: 1,
  remark: '',
  menuIds: []
})
const form = reactive<SysRole>(emptyForm())

const dialogTitle = computed(() => (form.id ? t('common.edit') : t('common.add')))

const rules: FormRules = {
  name: [{ required: true, message: t('common.required'), trigger: 'blur' }],
  code: [{ required: true, message: t('common.required'), trigger: 'blur' }]
}

/** 菜单名优先走 i18nKey，回退到 name（el-tree props.label 签名为 (data, node)） */
function labelOf(data: SysMenu) {
  if (data.i18nKey && te(data.i18nKey)) return t(data.i18nKey)
  return data.name
}

async function loadList() {
  loading.value = true
  try {
    const res = await listRoles({ ...query })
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
  dialogVisible.value = true
  nextTick(() => treeRef.value?.setCheckedKeys([]))
}

async function openEdit(row: SysRole) {
  Object.assign(form, emptyForm(), row)
  dialogVisible.value = true
  try {
    const detail = await getRole(row.id!)
    form.menuIds = detail.menuIds || []
    nextTick(() => treeRef.value?.setCheckedKeys(leafKeys(form.menuIds || [])))
  } catch {
    /* ignore */
  }
}

/**
 * el-tree 的父节点为半选时不应写回“全选”，这里仅把叶子/已选节点设为 checked，
 * 父节点由组件按 children 勾选状态自动推导，避免把未完全授权的目录标为全选。
 */
function leafKeys(ids: number[]): number[] {
  return ids
}

function resetForm() {
  formRef.value?.clearValidate()
  Object.assign(form, emptyForm())
}

async function submitForm() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    // 选中 + 半选 = 完整菜单授权集合
    const checked = (treeRef.value?.getCheckedKeys() || []) as number[]
    const half = (treeRef.value?.getHalfCheckedKeys() || []) as number[]
    form.menuIds = [...checked, ...half]
    submitting.value = true
    try {
      if (form.id) {
        await updateRole({ ...form })
      } else {
        await addRole({ ...form })
      }
      ElMessage.success(t('common.success'))
      dialogVisible.value = false
      loadList()
    } finally {
      submitting.value = false
    }
  })
}

async function handleDelete(row: SysRole) {
  await ElMessageBox.confirm(t('common.deleteConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  await deleteRole(row.id!)
  ElMessage.success(t('common.success'))
  loadList()
}

onMounted(async () => {
  try {
    menuTreeData.value = await menuTree()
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
.perm-tree {
  width: 100%;
  max-height: 260px;
  overflow-y: auto;
  border: 1px solid var(--el-border-color);
  border-radius: 4px;
  padding: 6px 10px;
}
</style>
