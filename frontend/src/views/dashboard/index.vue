<template>
  <div class="app-container dashboard">
    <!-- 欢迎卡片 -->
    <el-card class="welcome-card" shadow="never">
      <div class="welcome">
        <el-avatar :size="56" :src="user.avatar">{{ nickname.charAt(0).toUpperCase() }}</el-avatar>
        <div class="welcome__text">
          <h2>{{ t('dashboard.welcome') }}, {{ nickname }}</h2>
          <p>{{ welcomeMsg }}</p>
          <div class="welcome__roles">
            <el-tag v-for="r in roles" :key="r" size="small" effect="plain">{{ r }}</el-tag>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 系统统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col v-for="card in statCards" :key="card.key" :xs="12" :sm="6">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-card__body">
            <el-icon :size="36" :color="card.color"><component :is="card.icon" /></el-icon>
            <div class="stat-card__info">
              <div class="stat-card__value">{{ card.value }}</div>
              <div class="stat-card__label">{{ t(card.label) }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- AI 统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col v-for="card in aiStatCards" :key="card.key" :xs="12" :sm="6">
        <el-card shadow="hover" class="stat-card stat-card--ai">
          <div class="stat-card__body">
            <el-icon :size="32" :color="card.color"><component :is="card.icon" /></el-icon>
            <div class="stat-card__info">
              <div class="stat-card__value">{{ card.value }}</div>
              <div class="stat-card__label">{{ t(card.label) }}</div>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 图表区域 -->
    <el-row :gutter="16">
      <!-- 近 7 天趋势 -->
      <el-col :xs="24" :md="16">
        <el-card shadow="never" :header="t('dashboard.trend7Days')">
          <div ref="trendChartRef" class="chart-box" />
        </el-card>
      </el-col>
      <!-- 模型使用分布 -->
      <el-col :xs="24" :md="8">
        <el-card shadow="never" :header="t('dashboard.modelUsage')">
          <div ref="modelPieRef" class="chart-box" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <!-- Token 用量趋势 -->
      <el-col :xs="24" :md="12">
        <el-card shadow="never" :header="t('dashboard.tokenTrend')">
          <div ref="tokenTrendRef" class="chart-box" />
        </el-card>
      </el-col>
      <!-- 工具调用 Top 5 -->
      <el-col :xs="24" :md="12">
        <el-card shadow="never" :header="t('dashboard.toolTop5')">
          <div ref="toolBarRef" class="chart-box" />
        </el-card>
      </el-col>
    </el-row>

    <!-- 快捷入口 + 权限 -->
    <el-row :gutter="16">
      <el-col :xs="24" :md="14">
        <el-card shadow="never" :header="t('dashboard.quickStart')">
          <div class="quick-links">
            <el-button
              v-for="q in quickLinks"
              :key="q.path"
              @click="router.push(q.path)"
            >
              <el-icon><component :is="q.icon" /></el-icon>{{ t(q.label) }}
            </el-button>
            <el-button type="primary" @click="aiStore.open()">
              <el-icon><MagicStick /></el-icon>{{ t('ai.assistant') }}
            </el-button>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :md="10">
        <el-card shadow="never" :header="t('dashboard.myPerms')">
          <div class="perm-tags">
            <template v-if="permissions.includes('*:*:*')">
              <el-tag type="danger" effect="dark">*:*:* （超级管理员）</el-tag>
            </template>
            <template v-else>
              <el-tag v-for="p in permissions" :key="p" size="small" class="perm-tag">{{ p }}</el-tag>
              <el-empty v-if="!permissions.length" :image-size="60" description="无权限" />
            </template>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { storeToRefs } from 'pinia'
import { useUserStore } from '@/store/user'
import { useAiStore } from '@/store/ai'
import { useAppStore } from '@/store/app'
import { listUsers } from '@/api/user'
import { listRoles } from '@/api/role'
import { listOnline } from '@/api/monitor'
import { menuTree } from '@/api/menu'
import { getDashboardStats, type DashboardStats } from '@/api/ai'
import * as echarts from 'echarts'

const { t, te } = useI18n()
const router = useRouter()
const userStore = useUserStore()
const aiStore = useAiStore()
const appStore = useAppStore()
const { user, roles, permissions } = storeToRefs(userStore)

const nickname = computed(() => userStore.nickname)
const welcomeMsg = computed(() => (te('app.welcome') ? t('app.welcome') : t('login.subtitle')))

// ── 系统统计 ──
const stats = reactive({ users: '—', roles: '—', menus: '—', online: '—' })

const statCards = computed(() => [
  { key: 'users', label: 'dashboard.totalUsers', value: stats.users, icon: 'User', color: '#409eff' },
  { key: 'roles', label: 'dashboard.totalRoles', value: stats.roles, icon: 'UserFilled', color: '#67c23a' },
  { key: 'menus', label: 'dashboard.totalMenus', value: stats.menus, icon: 'Menu', color: '#e6a23c' },
  { key: 'online', label: 'dashboard.onlineUsers', value: stats.online, icon: 'Connection', color: '#f56c6c' }
])

// ── AI 统计 ──
const aiStats = ref<DashboardStats | null>(null)

const aiStatCards = computed(() => [
  { key: 'convs', label: 'dashboard.totalConversations', value: aiStats.value ? formatNum(aiStats.value.totalConversations) : '—', icon: 'ChatDotRound', color: '#7c5cfc' },
  { key: 'msgs', label: 'dashboard.totalMessages', value: aiStats.value ? formatNum(aiStats.value.totalMessages) : '—', icon: 'ChatLineRound', color: '#36cfc9' },
  { key: 'audits', label: 'dashboard.totalAudits', value: aiStats.value ? formatNum(aiStats.value.totalAudits) : '—', icon: 'Aim', color: '#ff85c0' },
  { key: 'tokens', label: 'dashboard.totalTokens', value: aiStats.value ? formatNum(aiStats.value.totalTokens) : '—', icon: 'DataLine', color: '#ffa940' }
])

function formatNum(n: number) {
  if (n >= 10000) return (n / 10000).toFixed(1) + 'w'
  return n.toLocaleString()
}

const allQuickLinks = [
  { path: '/system/user', label: 'menu.user', icon: 'User', perm: 'system:user:list' },
  { path: '/system/role', label: 'menu.role', icon: 'UserFilled', perm: 'system:role:list' },
  { path: '/ai/model', label: 'menu.aiModel', icon: 'Cpu', perm: 'ai:model:list' },
  { path: '/monitor/online', label: 'menu.online', icon: 'Connection', perm: 'monitor:online:list' }
]
const quickLinks = computed(() => allQuickLinks.filter((q) => userStore.hasPermission(q.perm)))

// ── ECharts ──
const trendChartRef = ref<HTMLElement>()
const modelPieRef = ref<HTMLElement>()
const tokenTrendRef = ref<HTMLElement>()
const toolBarRef = ref<HTMLElement>()

const charts: Record<string, ReturnType<typeof echarts.init> | null> = {}
const chartReady = ref(false)

const primaryColor = computed(() => appStore.primaryColor)

function initCharts() {
  if (trendChartRef.value && !charts.trend) {
    charts.trend = echarts.init(trendChartRef.value)
  }
  if (modelPieRef.value && !charts.pie) {
    charts.pie = echarts.init(modelPieRef.value)
  }
  if (tokenTrendRef.value && !charts.token) {
    charts.token = echarts.init(tokenTrendRef.value)
  }
  if (toolBarRef.value && !charts.tool) {
    charts.tool = echarts.init(toolBarRef.value)
  }
  chartReady.value = true
  updateCharts()
}

function updateCharts() {
  if (!aiStats.value || !chartReady.value) return

  const d = aiStats.value

  // 1. 趋势折线图
  charts.trend?.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: [t('dashboard.conversations'), t('dashboard.messages')], bottom: 0 },
    grid: { left: 40, right: 20, top: 20, bottom: 40 },
    xAxis: { type: 'category', data: d.trendDates, boundaryGap: false },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: t('dashboard.conversations'), type: 'line', smooth: true, areaStyle: { opacity: 0.15 }, itemStyle: { color: primaryColor.value }, data: d.trendConvs },
      { name: t('dashboard.messages'), type: 'line', smooth: true, areaStyle: { opacity: 0.15 }, itemStyle: { color: '#36cfc9' }, data: d.trendMsgs }
    ]
  })

  // 2. 模型使用饼图
  charts.pie?.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { bottom: 0, type: 'scroll' },
    series: [{
      type: 'pie',
      radius: ['35%', '60%'],
      center: ['50%', '45%'],
      avoidLabelOverlap: true,
      itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
      label: { show: false },
      emphasis: { label: { show: true, fontSize: 14, fontWeight: 'bold' } },
      data: d.modelPie.length > 0 ? d.modelPie : [{ name: t('dashboard.noData'), value: 1 }]
    }]
  })

  // 3. Token 用量柱状图
  charts.token?.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: d.trendDates },
    yAxis: { type: 'value' },
    series: [{
      type: 'bar',
      data: d.tokenTrend,
      itemStyle: {
        color: {
          type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: primaryColor.value },
            { offset: 1, color: primaryColor.value + '55' }
          ]
        },
        borderRadius: [4, 4, 0, 0]
      },
      barWidth: '50%'
    }]
  })

  // 4. 工具调用 Top 5 横向柱状图
  const toolNames = d.toolBar.map((i) => i.name)
  const toolValues = d.toolBar.map((i) => i.value)
  charts.tool?.setOption({
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    grid: { left: 100, right: 30, top: 20, bottom: 20 },
    xAxis: { type: 'value', minInterval: 1 },
    yAxis: { type: 'category', data: toolNames, inverse: true, axisLabel: { width: 80, overflow: 'truncate' } },
    series: [{
      type: 'bar',
      data: toolValues,
      itemStyle: {
        color: {
          type: 'linear', x: 0, y: 0, x2: 1, y2: 0,
          colorStops: [
            { offset: 0, color: '#ffa940' },
            { offset: 1, color: '#ff7a45' }
          ]
        },
        borderRadius: [0, 4, 4, 0]
      },
      barWidth: '55%'
    }]
  })
}

function resizeCharts() {
  Object.values(charts).forEach((c) => c?.resize())
}

watch(() => appStore.primaryColor, () => {
  updateCharts()
})

watch(() => appStore.isDark, () => {
  // 暗色模式切换后稍延迟刷新
  setTimeout(() => resizeCharts(), 100)
})

onMounted(async () => {
  // 系统统计
  await loadStats()
  // AI 统计
  try {
    aiStats.value = await getDashboardStats()
  } catch { /* ignore */ }
  // 初始化图表（等 DOM 渲染完）
  setTimeout(() => {
    initCharts()
    window.addEventListener('resize', resizeCharts)
  }, 100)
})

onUnmounted(() => {
  window.removeEventListener('resize', resizeCharts)
  Object.values(charts).forEach((c) => c?.dispose())
})

async function loadStats() {
  if (userStore.hasPermission('system:user:list')) {
    try {
      const res = await listUsers({ current: 1, size: 1 })
      stats.users = String(res.total)
    } catch { /* ignore */ }
  }
  if (userStore.hasPermission('system:role:list')) {
    try {
      const res = await listRoles({ current: 1, size: 1 })
      stats.roles = String(res.total)
    } catch { /* ignore */ }
  }
  if (userStore.hasPermission('system:menu:list')) {
    try {
      const tree = await menuTree()
      stats.menus = String(countMenus(tree))
    } catch { /* ignore */ }
  }
  if (userStore.hasPermission('monitor:online:list')) {
    try {
      const online = await listOnline()
      stats.online = String(online.length)
    } catch { /* ignore */ }
  }
}

function countMenus(tree: any[]): number {
  let n = 0
  for (const m of tree) {
    n += 1
    if (m.children?.length) n += countMenus(m.children)
  }
  return n
}
</script>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.welcome {
  display: flex;
  align-items: center;
  gap: 20px;
}
.welcome__text h2 {
  margin: 0 0 6px;
  font-size: 20px;
}
.welcome__text p {
  margin: 0 0 8px;
  color: var(--el-text-color-secondary);
}
.welcome__roles {
  display: flex;
  gap: 6px;
}
.stat-card__body {
  display: flex;
  align-items: center;
  gap: 16px;
}
.stat-card__value {
  font-size: 26px;
  font-weight: 700;
}
.stat-card__label {
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.stat-row {
  margin-bottom: 0;
}
.stat-card--ai {
  border-top: 3px solid var(--el-color-primary);
}
.chart-box {
  width: 100%;
  height: 300px;
}
.quick-links {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
}
.perm-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  max-height: 220px;
  overflow-y: auto;
}
</style>
