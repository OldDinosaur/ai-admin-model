<template>
  <div class="app-container profile-page">
    <!-- 左侧：头像 + 基本信息 -->
    <div class="profile-left">
      <div class="profile-card">
        <!-- 头像区 -->
        <div class="avatar-section">
          <div class="avatar-wrapper" @click="triggerUpload">
            <el-avatar :size="100" :src="avatarUrl">
              {{ avatarText }}
            </el-avatar>
            <div class="avatar-overlay">
              <el-icon :size="22"><Camera /></el-icon>
            </div>
          </div>
          <p class="avatar-hint">{{ t('profile.avatarHint') }}</p>
          <input ref="fileInputRef" type="file" accept="image/png,image/jpeg,image/gif,image/webp" style="display:none" @change="onFileChange" />
        </div>

        <!-- 用户名 + 角色 -->
        <h3 class="username">{{ user.nickname || user.username }}</h3>
        <div class="role-tags">
          <el-tag v-for="r in roles" :key="r" size="small" effect="plain" round>{{ r }}</el-tag>
        </div>

        <!-- 账号信息 -->
        <el-divider content-position="left">{{ t('profile.accountInfo') }}</el-divider>
        <el-descriptions :column="1" border size="small">
          <el-descriptions-item :label="t('user.username')">
            <el-icon><User /></el-icon> {{ user.username }}
          </el-descriptions-item>
          <el-descriptions-item :label="t('user.email')">
            {{ user.email || '—' }}
          </el-descriptions-item>
          <el-descriptions-item :label="t('user.phone')">
            {{ user.phone || '—' }}
          </el-descriptions-item>
          <el-descriptions-item :label="t('user.gender')">
            {{ genderText }}
          </el-descriptions-item>
        </el-descriptions>

        <!-- Token 用量 -->
        <el-divider content-position="left">{{ t('profile.tokenUsage') }}</el-divider>
        <div class="token-usage">
          <div class="token-bar">
            <div class="token-bar__fill" :style="{ width: tokenPercent + '%' }"></div>
          </div>
          <div class="token-text">
            <span>{{ t('profile.tokenUsed') }}: {{ formatNum(user.tokenUsed) }}</span>
            <span>{{ t('profile.tokenQuota') }}: {{ user.tokenQuota && user.tokenQuota > 0 ? formatNum(user.tokenQuota) : t('profile.unlimited') }}</span>
          </div>
        </div>

        <!-- 操作按钮 -->
        <div class="action-buttons">
          <el-button type="primary" plain :icon="Edit" @click="openEditDialog">{{ t('profile.editInfo') }}</el-button>
          <el-button type="warning" plain :icon="Key" @click="openPwdDialog">{{ t('profile.changePassword') }}</el-button>
        </div>
      </div>
    </div>

    <!-- 右侧：偏好设置 -->
    <div class="profile-right">
      <el-card shadow="never" :header="t('profile.preference')">
        <el-form label-width="120px" class="pref-form">
          <el-form-item :label="t('theme.primaryColor')">
            <el-color-picker
              :model-value="appStore.primaryColor"
              :predefine="presetColors"
              @change="(v: any) => appStore.update({ primaryColor: v || '#7c5cfc' })"
            />
          </el-form-item>
          <el-form-item :label="t('theme.darkMode')">
            <el-switch
              :model-value="appStore.isDark"
              @change="(v: any) => appStore.update({ dark: !!v })"
            />
          </el-form-item>
          <el-form-item :label="t('theme.layout')">
            <el-radio-group
              :model-value="appStore.layout"
              @change="(v: any) => appStore.update({ layout: v })"
            >
              <el-radio-button value="side">{{ t('theme.sideLayout') }}</el-radio-button>
              <el-radio-button value="top">{{ t('theme.topLayout') }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item :label="t('theme.componentSize')">
            <el-radio-group
              :model-value="appStore.size"
              @change="(v: any) => appStore.update({ size: v })"
            >
              <el-radio-button value="large">{{ t('theme.sizeLarge') }}</el-radio-button>
              <el-radio-button value="default">{{ t('theme.sizeDefault') }}</el-radio-button>
              <el-radio-button value="small">{{ t('theme.sizeSmall') }}</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item :label="t('theme.language')">
            <el-radio-group
              :model-value="appStore.language"
              @change="(v: any) => appStore.update({ language: v })"
            >
              <el-radio-button value="zh-CN">简体中文</el-radio-button>
              <el-radio-button value="en-US">English</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item>
            <el-button @click="appStore.resetSettings()">{{ t('theme.reset') }}</el-button>
          </el-form-item>
        </el-form>
        <el-alert :title="t('theme.tip')" type="info" :closable="false" show-icon />
      </el-card>
    </div>

    <!-- 编辑资料弹窗 -->
    <el-dialog v-model="editDialogVisible" :title="t('profile.editInfo')" width="440px" append-to-body>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="80px">
        <el-form-item :label="t('user.nickname')" prop="nickname">
          <el-input v-model="editForm.nickname" :placeholder="t('user.nickname')" />
        </el-form-item>
        <el-form-item :label="t('user.email')" prop="email">
          <el-input v-model="editForm.email" :placeholder="t('user.email')" />
        </el-form-item>
        <el-form-item :label="t('user.phone')" prop="phone">
          <el-input v-model="editForm.phone" :placeholder="t('user.phone')" />
        </el-form-item>
        <el-form-item :label="t('user.gender')" prop="gender">
          <el-radio-group v-model="editForm.gender">
            <el-radio :value="1">{{ t('user.male') }}</el-radio>
            <el-radio :value="2">{{ t('user.female') }}</el-radio>
            <el-radio :value="0">{{ t('user.unknown') }}</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="editSaving" @click="submitEdit">{{ t('common.save') }}</el-button>
      </template>
    </el-dialog>

    <!-- 修改密码弹窗 -->
    <el-dialog v-model="pwdDialogVisible" :title="t('profile.changePassword')" width="440px" append-to-body>
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="100px">
        <el-form-item :label="t('profile.oldPassword')" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password :placeholder="t('profile.oldPasswordPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('profile.newPassword')" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password :placeholder="t('profile.newPasswordPlaceholder')" />
        </el-form-item>
        <el-form-item :label="t('profile.confirmPassword')" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password :placeholder="t('profile.confirmPasswordPlaceholder')" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdDialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="pwdSaving" @click="submitPwd">{{ t('common.save') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { storeToRefs } from 'pinia'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Camera, Edit, Key, User } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'
import { useAppStore } from '@/store/app'
import { updateProfile, uploadAvatar, changePassword } from '@/api/profile'
import { getToken, removeToken } from '@/utils/auth'
import router from '@/router'

const { t } = useI18n()
const userStore = useUserStore()
const appStore = useAppStore()
const { user, roles } = storeToRefs(userStore)

const presetColors = ['#7c5cfc', '#409eff', '#67c23a', '#e6a23c', '#f56c6c', '#909399', '#722ed1', '#13c2c2']

// ── 头像 ──
const fileInputRef = ref<HTMLInputElement>()
const avatarText = computed(() => (user.value.nickname || user.value.username || '?').charAt(0).toUpperCase())
const avatarUrl = computed(() => {
  const a = user.value.avatar
  if (!a) return undefined
  // 后端存的是相对路径如 "avatars/xxx.png"，拼成可访问的 URL
  const base = import.meta.env.VITE_API_BASE_URL || '/api'
  return `${base}/uploads/${a}?_t=${Date.now()}`
})

function triggerUpload() {
  fileInputRef.value?.click()
}

async function onFileChange(e: Event) {
  const input = e.target as HTMLInputElement
  if (!input.files?.length) return
  const file = input.files[0]
  input.value = ''
  try {
    const updated = await uploadAvatar(file)
    userStore.updateUser(updated)
    ElMessage.success(t('profile.avatarChanged'))
  } catch {
    // request 拦截器已统一提示
  }
}

// ── 编辑资料 ──
const editDialogVisible = ref(false)
const editSaving = ref(false)
const editFormRef = ref<FormInstance>()
const editForm = ref({ nickname: '', email: '', phone: '', gender: 0 })

const editRules: FormRules = {
  email: [{ type: 'email', message: t('profile.avatarHint'), trigger: 'blur' }]
}

function openEditDialog() {
  editForm.value = {
    nickname: user.value.nickname || '',
    email: user.value.email || '',
    phone: user.value.phone || '',
    gender: user.value.gender ?? 0
  }
  editDialogVisible.value = true
}

async function submitEdit() {
  if (!editFormRef.value) return
  await editFormRef.value.validate()
  editSaving.value = true
  try {
    const updated = await updateProfile(editForm.value)
    userStore.updateUser(updated)
    ElMessage.success(t('profile.infoSaved'))
    editDialogVisible.value = false
  } catch {
    // 忽略
  } finally {
    editSaving.value = false
  }
}

// ── 修改密码 ──
const pwdDialogVisible = ref(false)
const pwdSaving = ref(false)
const pwdFormRef = ref<FormInstance>()
const pwdForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })

const pwdRules: FormRules = {
  oldPassword: [{ required: true, message: t('profile.oldPasswordPlaceholder'), trigger: 'blur' }],
  newPassword: [
    { required: true, message: t('profile.newPasswordPlaceholder'), trigger: 'blur' },
    { min: 6, max: 50, message: t('profile.newPasswordPlaceholder'), trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: t('profile.confirmPasswordPlaceholder'), trigger: 'blur' },
    {
      validator: (_rule: any, value: string, callback: any) => {
        if (value !== pwdForm.value.newPassword) {
          callback(new Error(t('profile.passwordMismatch')))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

function openPwdDialog() {
  pwdForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  pwdDialogVisible.value = true
}

async function submitPwd() {
  if (!pwdFormRef.value) return
  await pwdFormRef.value.validate()
  pwdSaving.value = true
  try {
    await changePassword({ oldPassword: pwdForm.value.oldPassword, newPassword: pwdForm.value.newPassword })
    ElMessage.success(t('profile.passwordChanged'))
    pwdDialogVisible.value = false
    // 密码已改，token 失效，需重新登录
    removeToken()
    userStore.resetState()
    router.push('/login')
  } catch {
    // 忽略
  } finally {
    pwdSaving.value = false
  }
}

// ── 杂项 ──
const genderText = computed(() => {
  const g = user.value.gender
  if (g === 1) return t('user.male')
  if (g === 2) return t('user.female')
  return t('user.unknown')
})

const tokenPercent = computed(() => {
  const quota = user.value.tokenQuota
  const used = user.value.tokenUsed ?? 0
  if (!quota || quota <= 0) return 0
  return Math.min(100, Math.round((used / quota) * 100))
})

function formatNum(n?: number) {
  if (!n) return '0'
  return n.toLocaleString()
}

// 保留 getToken 引用避免 TS unused 警告
void getToken
</script>

<style scoped>
.profile-page {
  display: flex;
  gap: 16px;
  max-width: 1100px;
  margin: 0 auto;
}

.profile-left {
  flex: 0 0 360px;
}

.profile-right {
  flex: 1;
  min-width: 0;
}

/* ── 左侧卡片 ── */
.profile-card {
  background: var(--el-bg-color);
  border-radius: 12px;
  border: 1px solid var(--el-border-color-lighter);
  padding: 28px 24px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.04);
}

/* 头像 */
.avatar-section {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}

.avatar-wrapper {
  position: relative;
  width: 100px;
  height: 100px;
  border-radius: 50%;
  cursor: pointer;
  overflow: hidden;
}

.avatar-wrapper :deep(.el-avatar) {
  width: 100px !important;
  height: 100px !important;
  font-size: 36px;
}

.avatar-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0.45);
  color: #fff;
  opacity: 0;
  transition: opacity 0.2s;
  border-radius: 50%;
}

.avatar-wrapper:hover .avatar-overlay {
  opacity: 1;
}

.avatar-hint {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  margin: 0;
  text-align: center;
}

/* 用户名 + 角色 */
.username {
  text-align: center;
  margin: 16px 0 10px;
  font-size: 18px;
  font-weight: 600;
}

.role-tags {
  display: flex;
  gap: 6px;
  justify-content: center;
  flex-wrap: wrap;
  margin-bottom: 4px;
}

/* Token 用量条 */
.token-usage {
  margin-top: 4px;
}

.token-bar {
  height: 8px;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  overflow: hidden;
}

.token-bar__fill {
  height: 100%;
  background: var(--el-color-primary);
  border-radius: 4px;
  transition: width 0.3s;
}

.token-text {
  display: flex;
  justify-content: space-between;
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

/* 操作按钮 */
.action-buttons {
  display: flex;
  gap: 10px;
  margin-top: 20px;
  justify-content: center;
}

/* 右侧表单 */
.pref-form {
  max-width: 480px;
  margin-bottom: 8px;
}

/* 响应式 */
@media (max-width: 768px) {
  .profile-page {
    flex-direction: column;
  }
  .profile-left {
    flex: none;
  }
}
</style>
