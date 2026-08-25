<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('user.username')">
          <el-input v-model="query.username" clearable @keyup.enter="handleSearch" @clear="handleSearch" />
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
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="username" :label="t('user.username')" min-width="120" />
      <el-table-column prop="ip" :label="t('audit.ip')" min-width="130" />
      <el-table-column prop="location" :label="t('monitor.location')" min-width="120" />
      <el-table-column prop="browser" :label="t('monitor.browser')" min-width="140" />
      <el-table-column prop="os" :label="t('monitor.os')" min-width="120" />
      <el-table-column :label="t('common.status')" width="90" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
            {{ row.status === 1 ? t('audit.success') : t('audit.failed') }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="msg" :label="t('monitor.msg')" min-width="140" show-overflow-tooltip />
      <el-table-column prop="loginTime" :label="t('monitor.loginTime')" min-width="170" />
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
import { listLoginLogs } from '@/api/monitor'
import type { SysLoginLog } from '@/types/models'

const { t } = useI18n()

const loading = ref(false)
const list = ref<SysLoginLog[]>([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, username: '', status: undefined as number | undefined })

async function loadList() {
  loading.value = true
  try {
    const res = await listLoginLogs({ ...query })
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
  query.username = ''
  query.status = undefined
  query.current = 1
  loadList()
}

onMounted(loadList)
</script>
