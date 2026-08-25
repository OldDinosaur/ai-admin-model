<template>
  <div class="app-container">
    <el-alert class="page-tip" type="info" :closable="false" show-icon :title="t('aiTool.securityTip')" />

    <!-- 模块筛选 Tab -->
    <el-tabs v-model="activeModule" class="module-tabs">
      <el-tab-pane :label="t('aiTool.moduleAll')" name="all" />
      <el-tab-pane
        v-for="mod in moduleList"
        :key="mod.key"
        :label="mod.label + ' (' + (moduleGroups[mod.key]?.length ?? 0) + ')'"
        :name="mod.key"
      />
    </el-tabs>

    <!-- 按模块分组的折叠面板 -->
    <el-collapse v-model="expandedModules" v-loading="loading" class="tool-collapse">
      <el-collapse-item
        v-for="mod in displayedModules"
        :key="mod.key"
        :name="mod.key"
      >
        <template #title>
          <div class="module-header">
            <el-icon :size="16" class="module-icon"><FolderOpened /></el-icon>
            <span class="module-title">{{ mod.label }}</span>
            <el-tag size="small" type="info" round class="module-count">{{ moduleGroups[mod.key]?.length ?? 0 }}</el-tag>
          </div>
        </template>

        <el-table :data="moduleGroups[mod.key]" border stripe size="small" class="tool-table">
          <el-table-column type="index" :label="t('common.index')" width="55" align="center" />
          <el-table-column :label="t('aiTool.name')" min-width="160">
            <template #default="{ row }"><span class="tool-name">{{ row.name }}</span></template>
          </el-table-column>
          <el-table-column :label="t('aiTool.type')" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="row.write ? 'danger' : 'info'" size="small" effect="plain">
                {{ row.write ? t('aiTool.write') : t('aiTool.read') }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :label="t('aiTool.description')" min-width="240" show-overflow-tooltip>
            <template #default="{ row }">{{ row.description }}</template>
          </el-table-column>
          <el-table-column :label="t('aiTool.permission')" min-width="160">
            <template #default="{ row }">
              <span v-if="row.requiredPermission">{{ row.requiredPermission }}</span>
              <span v-else class="muted">{{ t('aiTool.noPermission') }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="t('aiTool.sort')" width="70" align="center" prop="sort" />
          <el-table-column :label="t('common.remark')" min-width="120" show-overflow-tooltip>
            <template #default="{ row }">{{ row.remark }}</template>
          </el-table-column>
          <el-table-column :label="t('common.status')" width="80" align="center">
            <template #default="{ row }">
              <el-switch
                :model-value="row.enabled === 1"
                :disabled="!userStore.hasPermission('ai:tool:edit')"
                @change="(v: any) => toggleEnabled(row, v)"
              />
            </template>
          </el-table-column>
          <el-table-column :label="t('common.operation')" width="80" fixed="right">
            <template #default="{ row }">
              <el-button v-hasPermi="'ai:tool:edit'" link type="primary" @click="openEdit(row)">
                {{ t('common.edit') }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-collapse-item>
    </el-collapse>

    <el-dialog v-model="dialogVisible" :title="t('aiTool.editTitle')" width="460px">
      <el-form :model="form" label-width="90px">
        <el-form-item :label="t('aiTool.name')">
          <el-input :model-value="form.name" disabled />
        </el-form-item>
        <el-form-item :label="t('aiTool.sort')">
          <el-input-number v-model="form.sort" :min="0" />
        </el-form-item>
        <el-form-item :label="t('common.remark')">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" show-word-limit />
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
import { ElMessage } from 'element-plus'
import { FolderOpened } from '@element-plus/icons-vue'
import { changeToolEnabled, listTools, updateTool } from '@/api/ai'
import { useUserStore } from '@/store/user'
import type { SysAiTool } from '@/types/models'

const { t } = useI18n()
const userStore = useUserStore()
const loading = ref(false)
const submitting = ref(false)
const list = ref<SysAiTool[]>([])
const activeModule = ref('all')
const expandedModules = ref<string[]>([])
const dialogVisible = ref(false)
const form = reactive<{ name: string; sort: number; remark: string }>({ name: '', sort: 0, remark: '' })

/** 模块定义：key 对应后端 module() 返回值，label 取 i18n。 */
const moduleList = computed(() => [
  { key: 'notice', label: t('aiTool.moduleNotice') },
  { key: 'customer', label: t('aiTool.moduleCustomer') },
  { key: 'user', label: t('aiTool.moduleUser') },
  { key: 'monitor', label: t('aiTool.moduleMonitor') },
  { key: 'system', label: t('aiTool.moduleSystem') },
  { key: 'other', label: t('aiTool.moduleOther') }
])

/** 按模块分组：过滤出有工具的模块。 */
const moduleGroups = computed(() => {
  const groups: Record<string, SysAiTool[]> = {}
  for (const mod of moduleList.value) {
    const items = list.value.filter((item) => (item.module || 'other') === mod.key)
    if (items.length > 0) {
      groups[mod.key] = items
    }
  }
  return groups
})

/** 当前 Tab 下要展示的模块列表。 */
const displayedModules = computed(() => {
  if (activeModule.value === 'all') {
    return moduleList.value.filter((mod) => moduleGroups.value[mod.key]?.length > 0)
  }
  return moduleList.value.filter((mod) => mod.key === activeModule.value && moduleGroups.value[mod.key]?.length > 0)
})

async function loadList() {
  loading.value = true
  try {
    list.value = await listTools()
    // 默认展开所有有工具的模块
    expandedModules.value = moduleList.value
      .filter((mod) => list.value.some((item) => (item.module || 'other') === mod.key))
      .map((mod) => mod.key)
  } finally {
    loading.value = false
  }
}

async function toggleEnabled(row: SysAiTool, val: boolean) {
  const enabled = val ? 1 : 0
  try {
    await changeToolEnabled(row.name!, enabled)
    row.enabled = enabled
    ElMessage.success(t('common.success'))
  } catch {
    /* 失败时开关回弹 */
  }
}

function openEdit(row: SysAiTool) {
  form.name = row.name || ''
  form.sort = row.sort ?? 0
  form.remark = row.remark || ''
  dialogVisible.value = true
}

async function submitForm() {
  submitting.value = true
  try {
    await updateTool({ toolName: form.name, sort: form.sort, remark: form.remark })
    ElMessage.success(t('common.success'))
    dialogVisible.value = false
    loadList()
  } finally {
    submitting.value = false
  }
}

onMounted(loadList)
</script>

<style scoped>
.page-tip {
  margin-bottom: 16px;
}

/* Tab 顶部标签居中 */
.module-tabs :deep(.el-tabs__header) {
  margin-bottom: 0;
}
.module-tabs :deep(.el-tabs__nav-wrap) {
  display: flex;
  align-items: center;
}
.module-tabs :deep(.el-tabs__nav) {
  display: flex;
  align-items: center;
}
.module-tabs :deep(.el-tabs__item) {
  display: flex;
  align-items: center;
  height: 40px;
  line-height: 40px;
}
.module-tabs {
  margin-bottom: 20px;
}

/* 折叠面板整体：每个面板之间留间距 */
.tool-collapse {
  border: none;
}
.tool-collapse :deep(.el-collapse-item) {
  margin-bottom: 14px;
  border: 1px solid var(--el-border-color-light);
  border-radius: 8px;
  overflow: hidden;
}
.tool-collapse :deep(.el-collapse-item__header) {
  height: 46px;
  line-height: 46px;
  padding: 0 16px;
  background: var(--el-fill-color-light);
  border: none;
  font-size: 14px;
  transition: background 0.2s;
}
.tool-collapse :deep(.el-collapse-item__header:hover) {
  background: var(--el-fill-color);
}
.tool-collapse :deep(.el-collapse-item__header.is-active) {
  background: var(--el-color-primary-light-9);
  border-bottom: 1px solid var(--el-border-color-light);
}
.tool-collapse :deep(.el-collapse-item__wrap) {
  border: none;
  background: var(--el-bg-color);
}
.tool-collapse :deep(.el-collapse-item__content) {
  padding: 14px 16px 18px;
}

/* 模块标题行 */
.module-header {
  display: flex;
  align-items: center;
  gap: 8px;
  font-weight: 600;
}
.module-icon {
  color: var(--el-color-primary);
}
.module-title {
  font-size: 14px;
}
.module-count {
  margin-left: 2px;
}

/* 工具表格 */
.tool-table {
  border-radius: 6px;
  overflow: hidden;
}
.tool-name {
  font-family: var(--el-font-family-mono, monospace);
  font-weight: 600;
}
.muted {
  color: var(--el-text-color-secondary);
}
</style>
