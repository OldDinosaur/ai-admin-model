<template>
  <div class="login-wrap">
    <!-- 左侧品牌面板 -->
    <div class="login-brand">
      <div class="login-brand__inner">
        <div class="login-brand__logo">
          <svg viewBox="0 0 32 32" class="login-brand__logo-svg" fill="none">
            <rect x="2" y="2" width="28" height="28" rx="7" fill="rgba(124,92,252,0.15)" />
            <path d="M16 7L25 21H7L16 7Z" fill="#7c5cfc" />
            <circle cx="16" cy="17" r="2.5" fill="#fff" />
          </svg>
          <span class="login-brand__name">{{ t('login.brandName') }}</span>
        </div>
        <h1 class="login-brand__headline" v-html="t('login.headline')"></h1>
        <p class="login-brand__sub">{{ t('login.tagline') }}</p>
        <ul class="login-brand__features">
          <li v-for="i in 3" :key="i">
            <span class="login-brand__dot"></span>
            {{ t(`login.feature${i}`) }}
          </li>
        </ul>
      </div>
      <div class="ai-stripe login-brand__stripe" />
    </div>

    <!-- 右侧表单面板 -->
    <div class="login-form-side">
      <div class="login-card">
        <div class="login-header">
          <h2>{{ t('login.title') }}</h2>
          <p>{{ t('login.subtitle') }}</p>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="handleLogin">
          <el-form-item prop="username">
            <el-input v-model="form.username" :placeholder="t('login.username')" :prefix-icon="User" />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              :placeholder="t('login.password')"
              :prefix-icon="Lock"
            />
          </el-form-item>
          <el-form-item v-if="captcha.enabled" prop="captchaCode">
            <div class="captcha-row">
              <el-input
                v-model="form.captchaCode"
                :placeholder="t('login.captcha')"
                :prefix-icon="Key"
              />
              <img
                v-if="captcha.img"
                :src="captcha.img"
                class="captcha-img"
                alt="captcha"
                @click="refreshCaptcha"
              />
            </div>
          </el-form-item>

          <el-button
            type="primary"
            class="login-btn"
            size="large"
            :loading="loading"
            @click="handleLogin"
          >
            {{ loading ? t('login.logging') : t('login.submit') }}
          </el-button>
        </el-form>

        <div class="login-tip">
          <div class="lang-switch"><lang-select /></div>
          <el-text size="small" type="info">
            admin / admin123 &nbsp;·&nbsp; user / user123
          </el-text>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Key, Lock, User } from '@element-plus/icons-vue'
import { getCaptcha } from '@/api/auth'
import { useUserStore } from '@/store/user'
import type { Captcha } from '@/types/models'
import LangSelect from '@/layout/components/LangSelect.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({
  username: 'admin',
  password: 'admin123',
  captchaKey: '',
  captchaCode: ''
})
const captcha = reactive<Captcha>({ key: '', img: '', enabled: true })

const rules: FormRules = {
  username: [{ required: true, message: t('login.usernameRequired'), trigger: 'blur' }],
  password: [{ required: true, message: t('login.passwordRequired'), trigger: 'blur' }],
  captchaCode: [{ required: true, message: t('login.captchaRequired'), trigger: 'blur' }]
}

async function refreshCaptcha() {
  try {
    const res = await getCaptcha()
    captcha.enabled = res.enabled
    captcha.img = res.img
    captcha.key = res.key
    form.captchaKey = res.key
    form.captchaCode = ''
  } catch {
    /* 验证码接口异常时不阻塞登录页 */
  }
}

async function handleLogin() {
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      await userStore.login({
        username: form.username,
        password: form.password,
        captchaKey: form.captchaKey,
        captchaCode: form.captchaCode
      })
      const redirect = (route.query.redirect as string) || '/'
      router.push(redirect)
    } catch {
      refreshCaptcha()
    } finally {
      loading.value = false
    }
  })
}

onMounted(refreshCaptcha)
</script>

<style scoped>
.login-wrap {
  height: 100%;
  display: flex;
}

/* ── 左侧品牌面板（始终深色，品牌展示区） ── */
.login-brand {
  flex: 1;
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #1a1b2e;
  overflow: hidden;
}
.login-brand::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image: radial-gradient(circle, rgba(124, 92, 252, 0.08) 1px, transparent 1px);
  background-size: 24px 24px;
  pointer-events: none;
}
.login-brand::after {
  content: '';
  position: absolute;
  bottom: -30%;
  right: -10%;
  width: 60%;
  height: 60%;
  background: radial-gradient(circle, rgba(124, 92, 252, 0.12), transparent 70%);
  pointer-events: none;
}
.login-brand__inner {
  position: relative;
  z-index: 1;
  max-width: 380px;
  padding: 40px;
}
.login-brand__logo {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 48px;
}
.login-brand__logo-svg {
  width: 32px;
  height: 32px;
}
.login-brand__name {
  font-size: 18px;
  font-weight: 600;
  color: #fff;
  letter-spacing: 0.02em;
}
.login-brand__headline {
  font-size: 28px;
  font-weight: 700;
  color: #fff;
  margin: 0 0 12px;
  line-height: 1.35;
}
.login-brand__headline :deep(strong) {
  color: var(--brand-primary-light);
}
.login-brand__sub {
  font-size: 14px;
  color: #8b8ea8;
  margin: 0 0 36px;
  line-height: 1.6;
}
.login-brand__features {
  list-style: none;
  padding: 0;
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.login-brand__features li {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
  color: #c5c8e0;
}
.login-brand__dot {
  flex-shrink: 0;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--brand-primary);
  box-shadow: 0 0 8px rgba(124, 92, 252, 0.5);
}
.login-brand__stripe {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
}

/* ── 右侧表单面板 ── */
.login-form-side {
  width: 480px;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--el-bg-color);
}
.login-card {
  width: 100%;
  max-width: 360px;
  padding: 0 40px;
}
.login-header {
  margin-bottom: 28px;
}
.login-header h2 {
  margin: 0 0 6px;
  font-size: 22px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}
.login-header p {
  margin: 0;
  font-size: 13px;
  color: var(--el-text-color-secondary);
}
.captcha-row {
  display: flex;
  gap: 10px;
  width: 100%;
}
.captcha-img {
  height: 40px;
  width: 120px;
  border-radius: 4px;
  cursor: pointer;
  border: 1px solid var(--el-border-color);
  object-fit: cover;
}
.login-btn {
  width: 100%;
  margin-top: 4px;
  background: var(--brand-primary);
  border-color: var(--brand-primary);
}
.login-btn:hover {
  background: var(--brand-primary-light);
  border-color: var(--brand-primary-light);
}
.login-btn:active {
  background: var(--brand-primary-dark);
  border-color: var(--brand-primary-dark);
}
.login-tip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 20px;
}

/* ── 响应式：窄屏隐藏品牌面板 ── */
@media (max-width: 768px) {
  .login-brand {
    display: none;
  }
  .login-form-side {
    width: 100%;
  }
}
</style>
