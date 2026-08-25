<template>
  <div class="app-container">
    <div class="search-bar">
      <el-form :inline="true" @submit.prevent>
        <el-form-item :label="t('common.keyword')">
          <el-input
            v-model="keyword"
            :placeholder="t('user.username') + ' / ' + t('user.nickname')"
            clearable
            @keyup.enter="loadList"
            @clear="loadList"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :icon="Search" @click="loadList">{{ t('common.search') }}</el-button>
          <el-button :icon="Refresh" @click="resetQuery">{{ t('common.reset') }}</el-button>
        </el-form-item>
      </el-form>
    </div>

    <el-table v-loading="loading" :data="list" border stripe>
      <el-table-column type="index" :label="t('common.index')" width="60" align="center" />
      <el-table-column prop="username" :label="t('user.username')" min-width="120" />
      <el-table-column prop="nickname" :label="t('user.nickname')" min-width="120" />
      <el-table-column prop="ip" :label="t('audit.ip')" min-width="130" />
      <el-table-column prop="browser" :label="t('monitor.browser')" min-width="140" />
      <el-table-column prop="os" :label="t('monitor.os')" min-width="120" />
      <el-table-column :label="t('monitor.loginTime')" min-width="170">
        <template #default="{ row }">{{ formatTime(row.loginTime) }}</template>
      </el-table-column>
      <el-table-column :label="t('common.operation')" width="120" fixed="right">
        <template #default="{ row }">
          <el-button
            v-hasPermi="'monitor:online:forceLogout'"
            link
            type="danger"
            :disabled="row.username === 'admin'"
            @click="handleForceLogout(row)"
          >
            {{ t('monitor.forceLogout') }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { forceLogout, listOnline } from '@/api/monitor'
import type { OnlineUser } from '@/types/models'

const { t } = useI18n()

const loading = ref(false)
const list = ref<OnlineUser[]>([])
const keyword = ref('')

function formatTime(ts?: number) {
  return ts ? new Date(ts).toLocaleString() : '-'
}

async function loadList() {
  loading.value = true
  try {
    list.value = await listOnline(keyword.value || undefined)
  } finally {
    loading.value = false
  }
}

function resetQuery() {
  keyword.value = ''
  loadList()
}

async function handleForceLogout(row: OnlineUser) {
  await ElMessageBox.confirm(t('monitor.forceLogoutConfirm'), t('common.tip'), {
    type: 'warning',
    confirmButtonText: t('common.confirm'),
    cancelButtonText: t('common.cancel')
  })
  await forceLogout(row.token!)
  ElMessage.success(t('common.success'))
  loadList()
}

onMounted(loadList)
</script>
