<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('audit.toolName')">
          <el-input v-model="query.toolName" clearable @keyup.enter="handleSearch" @clear="handleSearch" />
        </el-form-item>
        <el-form-item :label="t('audit.operator')">
          <el-input v-model="query.userName" clearable @keyup.enter="handleSearch" @clear="handleSearch" />
        </el-form-item>
        <el-form-item :label="t('common.status')">
          <el-select v-model="query.status" clearable :placeholder="t('common.all')" style="width: 120px">
            <el-option :label="t('audit.success')" :value="1" />
            <el-option :label="t('audit.failed')" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('common.createTime')">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            :start-placeholder="t('common.startTime')"
            :end-placeholder="t('common.endTime')"
            value-format="YYYY-MM-DD"
            @change="onDateChange"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="resetQuery">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>
    </div>

    <el-alert class="audit-tip" type="info" :closable="false" show-icon :title="t('audit.tip')" />

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="expand">
        <template #default="{ row }">
          <div class="audit-detail">
            <div class="audit-detail__label">{{ t('audit.arguments') }}</div>
            <pre class="audit-json">{{ prettyJson(row.arguments) }}</pre>
            <div class="audit-detail__label">{{ t('audit.result') }}</div>
            <pre class="audit-json">{{ row.resultSummary || '-' }}</pre>
          </div>
        </template>
      </el-table-column>
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="userName" :label="t('audit.operator')" min-width="100">
        <template #default="{ row }">{{ row.userName || '-' }}</template>
      </el-table-column>
      <el-table-column prop="toolName" :label="t('audit.toolName')" min-width="180">
        <template #default="{ row }"><code>{{ row.toolName }}</code></template>
      </el-table-column>
      <el-table-column prop="model" :label="t('audit.model')" min-width="140">
        <template #default="{ row }">
          <el-tag v-if="row.model" size="small" type="info">{{ row.model }}</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column :label="t('audit.aiInitiated')" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="row.isAiInitiated === 1 ? 'warning' : 'info'" size="small">
            {{ row.isAiInitiated === 1 ? 'AI' : t('common.no') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column :label="t('common.status')" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
            {{ row.status === 1 ? t('audit.success') : t('audit.failed') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="ip" :label="t('audit.ip')" min-width="130" />
      <el-table-column prop="createTime" :label="t('common.createTime')" min-width="170" />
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
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { Refresh, Search } from '@element-plus/icons-vue'
import { listAudit } from '@/api/ai'
import type { SysAiAudit } from '@/types/models'

const { t } = useI18n()

const loading = ref(false)
const list = ref<SysAiAudit[]>([])
const total = ref(0)
const dateRange = ref<[string, string] | null>(null)
const query = reactive({
  current: 1, size: 10, toolName: '', status: undefined as number | undefined,
  userName: '', startTime: '', endTime: ''
})

function prettyJson(raw?: string) {
  if (!raw) return '-'
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

function onDateChange(val: [string, string] | null) {
  if (val) {
    query.startTime = val[0] + ' 00:00:00'
    query.endTime = val[1] + ' 23:59:59'
  } else {
    query.startTime = ''
    query.endTime = ''
  }
}

async function loadList() {
  loading.value = true
  try {
    const res = await listAudit({ ...query })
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
  query.toolName = ''
  query.status = undefined
  query.userName = ''
  query.startTime = ''
  query.endTime = ''
  dateRange.value = null
  query.current = 1
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.audit-tip {
  margin-bottom: 12px;
}
.audit-detail {
  padding: 8px 16px;
}
.audit-detail__label {
  font-weight: 600;
  margin: 6px 0 4px;
  color: var(--el-text-color-secondary);
}
.audit-json {
  margin: 0 0 8px;
  padding: 10px;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
