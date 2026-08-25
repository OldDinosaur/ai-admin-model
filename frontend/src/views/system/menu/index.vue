<template>
  <div class="app-container">
    <div class="table-toolbar">
      <el-button v-hasPermi="'system:menu:add'" type="primary" :icon="Plus" @click="openAdd(0)">
        {{ t('common.add') }}
      </el-button>
      <el-button :icon="Refresh" @click="loadList">{{ t('common.refresh') }}</el-button>
    </div>

    <el-table
      v-loading="loading"
      :data="list"
      row-key="id"
      border
      :tree-props="{ children: 'children' }"
      default-expand-all
    >
      <el-table-column :label="t('menuMgr.name')" min-width="200">
        <template #default="{ row }">
          <el-icon v-if="row.icon" class="menu-icon"><component :is="row.icon" /></el-icon>
          <span>{{ labelOf(row) }}</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('menuMgr.type')" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="typeTag(row.type)" size="small">{{ typeText(row.type) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="path" :label="t('menuMgr.path')" min-width="140" />
      <el-table-column prop="component" :label="t('menuMgr.component')" min-width="160" />
      <el-table-column prop="perms" :label="t('menuMgr.perms')" min-width="160" />
      <el-table-column prop="sort" :label="t('menuMgr.sort')" width="70" align="center" />
      <el-table-column :label="t('menuMgr.visible')" width="80" align="center">
        <template #default="{ row }">
          <el-tag :type="row.visible === 1 ? 'success' : 'info'" size="small">
            {{ row.visible === 1 ? t('common.yes') : t('common.no') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.operation')" width="200" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'system:menu:add'" link type="primary" @click="openAdd(row.id)">
            {{ t('common.add') }}
          </el-button>
          <el-button v-hasPermi="'system:menu:edit'" link type="primary" @click="openEdit(row)">
            {{ t('common.edit') }}
          </el-button>
          <el-button v-hasPermi="'system:menu:remove'" link type="danger" @click="handleDelete(row)">
            {{ t('common.delete') }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="640px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item :label="t('menuMgr.parent')">
          <el-tree-select
            v-model="form.parentId"
            :data="parentOptions"
            node-key="id"
            :props="{ label: labelOf, children: 'children' }"
            check-strictly
            :render-after-expand="false"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item :label="t('menuMgr.type')">
          <el-radio-group v-model="form.type">
            <el-radio-button value="M">{{ t('menuMgr.dir') }}</el-radio-button>
            <el-radio-button value="C">{{ t('menuMgr.menu') }}</el-radio-button>
            <el-radio-button value="F">{{ t('menuMgr.button') }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('menuMgr.name')" prop="name">
              <el-input v-model="form.name" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="i18nKey">
              <el-input v-model="form.i18nKey" placeholder="menu.xxx" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row v-if="form.type !== 'F'" :gutter="12">
          <el-col :span="12">
            <el-form-item :label="t('menuMgr.icon')">
              <el-input v-model="form.icon" placeholder="Menu / User ..." />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item :label="t('menuMgr.path')" prop="path">
              <el-input v-model="form.path" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item v-if="form.type === 'C'" :label="t('menuMgr.component')">
          <el-input v-model="form.component" placeholder="system/user/index" />
        </el-form-item>
        <el-form-item v-if="form.type !== 'M'" :label="t('menuMgr.perms')">
          <el-input v-model="form.perms" placeholder="system:user:list" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item :label="t('menuMgr.sort')">
              <el-input-number v-model="form.sort" :min="0" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.type !== 'F'" :span="8">
            <el-form-item :label="t('menuMgr.visible')">
              <el-switch v-model="form.visible" :active-value="1" :inactive-value="0" />
            </el-form-item>
          </el-col>
          <el-col v-if="form.type === 'C'" :span="8">
            <el-form-item :label="t('menuMgr.keepAlive')">
              <el-switch v-model="form.keepAlive" :active-value="1" :inactive-value="0" />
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
import { Plus, Refresh } from '@element-plus/icons-vue'
import { addMenu, deleteMenu, menuTree, updateMenu } from '@/api/menu'
import type { MenuType, SysMenu } from '@/types/models'

const { t, te } = useI18n()

const loading = ref(false)
const submitting = ref(false)
const list = ref<SysMenu[]>([])

const dialogVisible = ref(false)
const formRef = ref<FormInstance>()
const emptyForm = (): SysMenu => ({
  id: undefined,
  parentId: 0,
  name: '',
  type: 'C' as MenuType,
  path: '',
  component: '',
  perms: '',
  icon: '',
  sort: 0,
  visible: 1,
  keepAlive: 0,
  i18nKey: ''
})
const form = reactive<SysMenu>(emptyForm())

const dialogTitle = computed(() => (form.id ? t('common.edit') : t('common.add')))

const rules: FormRules = {
  name: [{ required: true, message: t('common.required'), trigger: 'blur' }]
}

// 上级菜单下拉：虚拟根 + 现有目录/菜单（按钮不可作为父级）
const parentOptions = computed<SysMenu[]>(() => [
  { id: 0, name: t('menuMgr.parent'), i18nKey: '', children: filterDirs(list.value) }
])
function filterDirs(nodes: SysMenu[]): SysMenu[] {
  return nodes
    .filter((n) => n.type !== 'F')
    .map((n) => ({ ...n, children: n.children ? filterDirs(n.children) : [] }))
}

function labelOf(data: SysMenu) {
  if (data.i18nKey && te(data.i18nKey)) return t(data.i18nKey)
  return data.name
}
function typeText(type?: MenuType) {
  return type === 'M' ? t('menuMgr.dir') : type === 'C' ? t('menuMgr.menu') : t('menuMgr.button')
}
function typeTag(type?: MenuType): 'primary' | 'success' | 'info' {
  return type === 'M' ? 'primary' : type === 'C' ? 'success' : 'info'
}

async function loadList() {
  loading.value = true
  try {
    list.value = await menuTree()
  } finally {
    loading.value = false
  }
}

function openAdd(parentId: number) {
  Object.assign(form, emptyForm(), { parentId: parentId || 0 })
  dialogVisible.value = true
}

function openEdit(row: SysMenu) {
  Object.assign(form, emptyForm(), { ...row, children: undefined })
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
      const payload = { ...form }
      delete (payload as any).children
      if (form.id) {
        await updateMenu(payload)
      } else {
        await addMenu(payload)
      }
      ElMessage.success(t('common.success'))
      dialogVisible.value = false
      loadList()
    } finally {
      submitting.value = false
    }
  })
}

async function handleDelete(row: SysMenu) {
  if (row.children?.length) {
    ElMessage.warning(t('menuMgr.hasChildren'))
    return
  }
  await ElMessageBox.confirm(t('common.deleteConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  await deleteMenu(row.id!)
  ElMessage.success(t('common.success'))
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.table-toolbar {
  margin-bottom: 12px;
}
.menu-icon {
  margin-right: 6px;
  vertical-align: middle;
}
</style>
