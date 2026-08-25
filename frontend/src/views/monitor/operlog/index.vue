<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('operlog.title')">
          <el-input v-model="query.title" clearable @keyup.enter="handleSearch" @clear="handleSearch" />
        </el-form-item>
        <el-form-item :label="t('common.status')">
          <el-select v-model="query.status" clearable :placeholder="t('common.all')" style="width: 120px">
            <el-option :label="t('audit.success')" :value="1" />
            <el-option :label="t('audit.failed')" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="handleSearch">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="resetQuery">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="expand">
        <template #default="{ row }">
          <div class="oper-detail">
            <div class="oper-detail__label">{{ t('operlog.url') }}</div>
            <pre class="oper-json">{{ row.requestMethod }} {{ row.operUrl }}\n{{ row.method }}</pre>
            <div class="oper-detail__label">{{ t('operlog.param') }}</div>
            <pre class="oper-json">{{ prettyJson(row.operParam) }}</pre>
            <div class="oper-detail__label">{{ t('operlog.result') }}</div>
            <pre class="oper-json">{{ prettyJson(row.jsonResult) }}</pre>
            <template v-if="row.errorMsg">
              <div class="oper-detail__label">{{ t('operlog.error') }}</div>
              <pre class="oper-json oper-json--error">{{ row.errorMsg }}</pre>
            </template>
          </div>
        </template>
      </el-table-column>
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="title" :label="t('operlog.title')" min-width="130" />
      <el-table-column prop="requestMethod" :label="t('operlog.method')" width="100" align="center" />
      <el-table-column prop="operName" :label="t('operlog.operator')" min-width="120" />
      <el-table-column prop="operUrl" :label="t('operlog.url')" min-width="200" show-overflow-tooltip />
      <el-table-column prop="operIp" :label="t('audit.ip')" min-width="130" />
      <el-table-column :label="t('common.status')" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
            {{ row.status === 1 ? t('audit.success') : t('audit.failed') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="operTime" :label="t('operlog.time')" min-width="170" />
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
import { listOperLogs } from '@/api/monitor'
import type { SysOperLog } from '@/types/models'

const { t } = useI18n()

const loading = ref(false)
const list = ref<SysOperLog[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, title: '', status: undefined as number | undefined })

function prettyJson(raw?: string) {
  if (!raw) return '-'
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

async function loadList() {
  loading.value = true
  try {
    const res = await listOperLogs({ ...query })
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
  query.title = ''
  query.status = undefined
  query.current = 1
  loadList()
}

onMounted(loadList)
</script>

<style scoped>
.oper-detail {
  padding: 8px 16px;
}
.oper-detail__label {
  font-weight: 600;
  margin: 6px 0 4px;
  color: var(--el-text-color-secondary);
}
.oper-json {
  margin: 0 0 8px;
  padding: 10px;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}
.oper-json--error {
  color: var(--el-color-danger);
}
</style>
