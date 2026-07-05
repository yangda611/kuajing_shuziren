<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/store/auth'
import { ElMessage } from 'element-plus'
import { gsap } from 'gsap'

const router = useRouter()
const authStore = useAuthStore()

const formRef = ref()
const form = reactive({
  phone: '',
  password: '',
  confirmPassword: '',
})
const loading = ref(false)

const validateConfirm = (_rule: unknown, value: string, callback: (err?: Error) => void) => {
  if (value !== form.password) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = {
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度6-32位', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    { validator: validateConfirm, trigger: 'blur' },
  ],
}

async function handleRegister() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await authStore.register(form.phone, form.password)
    ElMessage.success('注册成功')
    router.push('/workbench')
  } catch (e: unknown) {
    const msg = e instanceof Error ? e.message : '注册失败'
    ElMessage.error(msg)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  gsap.from('.register-logo-mark', {
    scale: 0.6,
    opacity: 0,
    duration: 0.9,
    ease: 'elastic.out(1, 0.5)',
    delay: 0.2,
    clearProps: 'transform,opacity',
  })
  gsap.from('.register-tagline-inner', {
    y: 20,
    opacity: 0,
    duration: 0.7,
    ease: 'power2.out',
    delay: 0.4,
    clearProps: 'transform,opacity',
  })
  gsap.from('.register-card-content', {
    y: 48,
    opacity: 0,
    duration: 0.7,
    ease: 'power3.out',
    delay: 0.35,
    clearProps: 'transform,opacity',
  })
  gsap.from('.register-form-item', {
    y: 20,
    opacity: 0,
    duration: 0.45,
    stagger: 0.08,
    ease: 'power2.out',
    delay: 0.55,
    clearProps: 'transform,opacity',
  })
})
</script>

<template>
  <div class="register-split-page">
    <!-- LEFT: Brand panel -->
    <div class="register-left pc-only">
      <div class="register-left-bg">
        <div class="particle particle-1" />
        <div class="particle particle-2" />
        <div class="particle particle-3" />
        <div class="particle particle-4" />
        <div class="particle particle-5" />
        <div class="particle particle-6" />
        <div class="geo-grid" />
        <div class="mesh-overlay" />
      </div>

      <div class="register-left-content">
        <div class="register-logo-mark">
          <div class="logo-mark-shape">
            <svg width="48" height="48" viewBox="0 0 48 48" fill="none">
              <rect x="4" y="4" width="18" height="18" rx="4" fill="#4e6ef2" opacity="0.9"/>
              <rect x="26" y="4" width="18" height="18" rx="4" fill="#00d2d3" opacity="0.7"/>
              <rect x="4" y="26" width="18" height="18" rx="4" fill="#00d2d3" opacity="0.7"/>
              <rect x="26" y="26" width="18" height="18" rx="4" fill="#4e6ef2" opacity="0.4"/>
            </svg>
          </div>
          <div class="logo-pulse-ring" />
        </div>

        <div class="register-tagline-inner">
          <h1 class="tagline-title">创建账号</h1>
          <p class="tagline-desc">开启您的 AI 内容创作之旅</p>
          <p class="tagline-sub">注册即可使用全流程自动化工具</p>
        </div>
      </div>
    </div>

    <!-- RIGHT: Register form -->
    <div class="register-right">
      <div class="register-card-content">
        <!-- Mobile brand -->
        <div class="mobile-brand mobile-only">
          <svg width="32" height="32" viewBox="0 0 48 48" fill="none">
            <rect x="4" y="4" width="18" height="18" rx="4" fill="#4e6ef2"/>
            <rect x="26" y="4" width="18" height="18" rx="4" fill="#00d2d3" opacity="0.8"/>
            <rect x="4" y="26" width="18" height="18" rx="4" fill="#00d2d3" opacity="0.8"/>
            <rect x="26" y="26" width="18" height="18" rx="4" fill="#4e6ef2" opacity="0.6"/>
          </svg>
          <span class="mobile-brand-text">AI 内容工厂</span>
        </div>

        <!-- Header -->
        <div class="register-form-item auth-header">
          <h1 class="auth-title">注册账号</h1>
          <p class="auth-subtitle">创建一个新账号开始使用</p>
        </div>

        <!-- Form -->
        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          @submit.prevent="handleRegister"
        >
          <div class="register-form-item">
            <el-form-item label="手机号" prop="phone">
              <el-input
                v-model="form.phone"
                placeholder="请输入手机号"
                maxlength="11"
                size="large"
                class="register-input"
              />
            </el-form-item>
          </div>
          <div class="register-form-item">
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="form.password"
                type="password"
                placeholder="6-32位密码"
                show-password
                size="large"
                class="register-input"
              />
            </el-form-item>
          </div>
          <div class="register-form-item">
            <el-form-item label="确认密码" prop="confirmPassword">
              <el-input
                v-model="form.confirmPassword"
                type="password"
                placeholder="请再次输入密码"
                show-password
                size="large"
                class="register-input"
              />
            </el-form-item>
          </div>
          <div class="register-form-item">
            <el-button
              type="primary"
              :loading="loading"
              native-type="submit"
              size="large"
              class="register-btn"
            >
              注册
            </el-button>
          </div>
        </el-form>

        <!-- Footer -->
        <div class="register-form-item auth-footer">
          <span class="footer-text">已有账号？</span>
          <el-link class="auth-link" @click="router.push('/login')">立即登录</el-link>
        </div>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '@/styles/theme' as *;

.register-split-page {
  display: flex;
  width: 100vw;
  height: 100vh;
  overflow: hidden;
  background: var(--bg-primary);
}

/* ===== LEFT: Brand panel ===== */
.register-left {
  width: 35%;
  min-width: 320px;
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--bg-secondary);
}

.register-left-bg {
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.geo-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(78, 110, 242, 0.04) 1px, transparent 1px),
    linear-gradient(90deg, rgba(78, 110, 242, 0.04) 1px, transparent 1px);
  background-size: 48px 48px;
  mask-image: radial-gradient(ellipse 80% 60% at center, black 30%, transparent 70%);
}

.mesh-overlay {
  position: absolute;
  inset: 0;
  background:
    radial-gradient(ellipse 60% 40% at 30% 30%, rgba(0, 210, 211, 0.1) 0%, transparent 60%),
    radial-gradient(ellipse 50% 50% at 70% 70%, rgba(78, 110, 242, 0.08) 0%, transparent 60%);
}

.particle {
  position: absolute;
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: rgba(0, 210, 211, 0.5);
  animation: particleFloat 6s ease-in-out infinite;

  &-1 { left: 15%; top: 70%; animation-delay: 0s; animation-duration: 7s; }
  &-2 { left: 25%; top: 45%; animation-delay: 1.2s; animation-duration: 5.5s; }
  &-3 { left: 40%; top: 60%; animation-delay: 2.4s; animation-duration: 6.5s; }
  &-4 { left: 55%; top: 35%; animation-delay: 0.6s; animation-duration: 8s; }
  &-5 { left: 70%; top: 50%; animation-delay: 3s; animation-duration: 5s; }
  &-6 { left: 80%; top: 65%; animation-delay: 1.8s; animation-duration: 7.5s; }
}

@keyframes particleFloat {
  0%   { transform: translateY(0) scale(1); opacity: 0; }
  20%  { opacity: 0.5; }
  80%  { opacity: 0.5; }
  100% { transform: translateY(-60px) scale(0.4); opacity: 0; }
}

.register-left-content {
  position: relative;
  z-index: 2;
  text-align: center;
  padding: 32px;
}

.register-logo-mark {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 40px;
}

.logo-mark-shape {
  position: relative;
  z-index: 2;
  display: flex;
}

.logo-pulse-ring {
  position: absolute;
  width: 80px;
  height: 80px;
  border-radius: 50%;
  background: transparent;
  border: 1.5px solid rgba(0, 210, 211, 0.15);
  animation: logoPulse 3s ease-in-out infinite;
}

@keyframes logoPulse {
  0%   { transform: scale(0.8); opacity: 0.6; border-color: rgba(0, 210, 211, 0.2); }
  50%  { transform: scale(1.3); opacity: 0; border-color: rgba(0, 210, 211, 0); }
  100% { transform: scale(1.5); opacity: 0; border-color: rgba(0, 210, 211, 0); }
}

.register-tagline-inner {
  .tagline-title {
    font-size: 28px;
    font-weight: 700;
    color: var(--text-primary);
    margin: 0 0 16px;
    letter-spacing: 1px;
  }

  .tagline-desc {
    font-size: var(--font-size-md);
    color: var(--text-secondary);
    margin: 0 0 8px;
    line-height: 1.6;
  }

  .tagline-sub {
    font-size: var(--font-size-sm);
    color: var(--text-muted);
    margin: 0;
  }
}

/* ===== RIGHT: Register form ===== */
.register-right {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;
  background: var(--bg-primary);
}

.register-card-content {
  width: 100%;
  max-width: 420px;
}

.mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 36px;

  .mobile-brand-text {
    font-size: 18px;
    font-weight: 700;
    color: var(--text-primary);
    letter-spacing: 0.5px;
  }
}

/* Header */
.auth-header {
  margin-bottom: 36px;
}

.auth-title {
  font-size: 28px;
  font-weight: 700;
  color: var(--text-primary);
  margin: 0 0 8px;
}

.auth-subtitle {
  font-size: var(--font-size-base);
  color: var(--text-secondary);
  margin: 0;
}

/* Form inputs — bottom border only */
:deep(.register-input .el-input__wrapper) {
  background: transparent !important;
  border: none !important;
  border-bottom: 1px solid var(--border-default) !important;
  border-radius: 0 !important;
  box-shadow: none !important;
  padding: 0 4px 8px !important;
  height: 40px !important;
  transition: border-color var(--transition-base) !important;

  &:hover {
    border-bottom-color: rgba(78, 110, 242, 0.4) !important;
  }

  &.is-focus {
    border-bottom-color: var(--accent) !important;
    box-shadow: 0 1px 0 0 var(--accent) !important;
  }
}

:deep(.register-input .el-input__inner) {
  color: var(--text-primary) !important;
  font-size: var(--font-size-base) !important;
  height: 32px !important;
  line-height: 32px !important;

  &::placeholder {
    color: var(--text-muted) !important;
  }
}

:deep(.el-form-item__label) {
  color: var(--text-secondary) !important;
  font-size: var(--font-size-sm) !important;
  margin-bottom: 4px !important;
  font-weight: 500 !important;
}

/* Register button */
.register-btn {
  width: 100% !important;
  height: 46px !important;
  font-size: var(--font-size-md) !important;
  font-weight: 600 !important;
  letter-spacing: 1px !important;
  border-radius: var(--radius-sm) !important;
  background: var(--accent) !important;
  border-color: var(--accent) !important;
  margin-top: 8px !important;
  transition: all var(--transition-base) !important;

  &:hover {
    background: var(--accent-light) !important;
    border-color: var(--accent-light) !important;
    box-shadow: 0 4px 20px rgba(78, 110, 242, 0.4) !important;
    transform: scale(1.02) !important;
  }
}

/* Footer */
.auth-footer {
  text-align: center;
  margin-top: 28px !important;
  margin-bottom: 0 !important;
}

.footer-text {
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
}

.auth-link {
  color: var(--accent) !important;
  font-size: var(--font-size-sm) !important;
  font-weight: 500 !important;
  margin-left: 4px;

  &:hover {
    color: var(--accent-light) !important;
  }
}

/* ===== Mobile ===== */
@media (max-width: 768px) {
  .register-split-page {
    flex-direction: column;
  }

  .register-right {
    flex: 1;
    padding: 32px 24px;
    align-items: flex-start;
    padding-top: 48px;
  }

  .register-card-content {
    max-width: 100%;
  }

  .mobile-brand {
    display: flex !important;
  }
}
</style>
