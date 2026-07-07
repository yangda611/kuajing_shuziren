<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { gsap } from 'gsap'
import { useAuthStore } from '@/store/auth'
import { warmLikelyRoutes, warmRoute } from '@/utils/routeWarmup'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const routeSwitching = ref(false)
let routeSwitchTimer: ReturnType<typeof window.setTimeout> | undefined

const navItems = [
  { path: '/workbench',        icon: 'Edit',         label: '工作台' },
  { path: '/my-materials',     icon: 'FolderOpened', label: '素材中心' },
  { path: '/task-center',      icon: 'Clock',        label: '任务中心' },
  { path: '/membership/plans', icon: 'Star',         label: '会员中心' },
]

const adminItems = [
  { path: '/admin/dashboard',  label: '数据看板' },
  { path: '/admin/users',      label: '用户管理' },
  { path: '/admin/materials',   label: '素材管理' },
  { path: '/admin/tasks',       label: '任务记录' },
  { path: '/admin/orders',     label: '订单管理' },
  { path: '/admin/promotions', label: '营销活动' },
]

function isActive(path: string) {
  return route.path === path || route.path.startsWith(path + '/')
}

function warmPath(path: string) {
  warmRoute(path, authStore.isAdmin)
}

function goPath(path: string) {
  warmPath(path)
  if (route.path !== path) {
    router.push(path)
  }
}

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    authStore.logout()
    router.push('/login')
  } catch {
    // canceled
  }
}

onMounted(async () => {
  if (!authStore.user && authStore.token) {
    await authStore.fetchMe()
  }
  warmLikelyRoutes(route.path, authStore.isAdmin)

  gsap.from('.sidebar-nav-item', {
    x: -24,
    opacity: 0,
    duration: 0.4,
    stagger: 0.06,
    ease: 'power2.out',
    delay: 0.1,
    clearProps: 'transform,opacity',
  })
  gsap.from('.sidebar-logo-wrap', {
    y: -16,
    opacity: 0,
    duration: 0.45,
    ease: 'power2.out',
    clearProps: 'transform,opacity',
  })
  gsap.from('.main-content-area', {
    opacity: 0,
    duration: 0.4,
    ease: 'power2.out',
    delay: 0.2,
    clearProps: 'opacity',
  })
})

watch(
  () => route.path,
  (path) => {
    warmLikelyRoutes(path, authStore.isAdmin)
    routeSwitching.value = false
    void nextTick(() => {
      routeSwitching.value = true
      if (routeSwitchTimer) window.clearTimeout(routeSwitchTimer)
      routeSwitchTimer = window.setTimeout(() => {
        routeSwitching.value = false
      }, 240)
    })
  },
)

onBeforeUnmount(() => {
  if (routeSwitchTimer) window.clearTimeout(routeSwitchTimer)
})
</script>

<template>
  <div class="main-layout-container">
    <aside class="main-sidebar pc-only">
      <div class="sidebar-logo-wrap" @mouseenter="warmPath('/workbench')" @focusin="warmPath('/workbench')" @click="goPath('/workbench')">
        <div class="sidebar-logo-icon">
          <svg width="28" height="28" viewBox="0 0 48 48" fill="none">
            <rect x="4" y="4" width="18" height="18" rx="4" fill="#4e6ef2"/>
            <rect x="26" y="4" width="18" height="18" rx="4" fill="#00d2d3" opacity="0.85"/>
            <rect x="4" y="26" width="18" height="18" rx="4" fill="#00d2d3" opacity="0.85"/>
            <rect x="26" y="26" width="18" height="18" rx="4" fill="#4e6ef2" opacity="0.6"/>
          </svg>
        </div>
        <div class="sidebar-logo-group">
          <span class="sidebar-logo-text">AI 内容工厂</span>
          <span class="sidebar-logo-ver">V2.0</span>
        </div>
      </div>

      <nav class="sidebar-nav">
        <div
          v-for="item in navItems"
          :key="item.path"
          class="sidebar-nav-item"
          :class="{ active: isActive(item.path) }"
          @mouseenter="warmPath(item.path)"
          @focusin="warmPath(item.path)"
          @click="goPath(item.path)"
        >
          <el-icon class="nav-icon"><component :is="item.icon" /></el-icon>
          <span class="nav-label">{{ item.label }}</span>
          <span class="nav-active-pill" />
        </div>

        <template v-if="authStore.isAdmin">
          <div class="nav-section-header">
            <span class="nav-section-line" />
            <span class="nav-section-text">后台管理</span>
          </div>
          <div
            v-for="item in adminItems"
            :key="item.path"
            class="sidebar-nav-item sidebar-nav-item--admin"
            :class="{ active: isActive(item.path) }"
            @mouseenter="warmPath(item.path)"
            @focusin="warmPath(item.path)"
            @click="goPath(item.path)"
          >
            <el-icon class="nav-icon"><Setting /></el-icon>
            <span class="nav-label">{{ item.label }}</span>
            <span class="nav-active-pill" />
          </div>
        </template>
      </nav>

      <div class="sidebar-footer">
        <div class="sidebar-user-section" @mouseenter="warmPath('/membership/plans')" @focusin="warmPath('/membership/plans')" @click="goPath('/membership/plans')">
          <div class="user-avatar">
            <span class="avatar-initial">{{ authStore.isAdmin ? 'A' : 'U' }}</span>
          </div>
          <div class="user-info">
            <div class="user-name-row">
              <span class="user-name">{{ authStore.isAdmin ? '管理员' : '用户' }}</span>
              <span v-if="authStore.isSuperAdmin" class="admin-badge">SUPER</span>
              <span v-else-if="authStore.isAdmin" class="admin-badge">ADMIN</span>
            </div>
            <span class="user-phone">{{ authStore.user?.phone || '已认证用户' }}</span>
          </div>
        </div>
        <button class="logout-btn" @click="handleLogout">
          <el-icon><SwitchButton /></el-icon>
        </button>
      </div>
    </aside>

    <main class="main-content-area" :class="{ 'main-content-area--switching': routeSwitching }">
      <router-view v-slot="{ Component, route: childRoute }">
        <component :is="Component" :key="childRoute.fullPath" class="route-stage" />
      </router-view>
    </main>

    <nav class="mobile-bottom-nav mobile-only">
      <router-link
        v-for="item in navItems.slice(0, 4)"
        :key="item.path"
        :to="item.path"
        class="nav-item"
      >
        <el-icon><component :is="item.icon" /></el-icon>
        <span>{{ item.label }}</span>
      </router-link>
    </nav>
  </div>
</template>

<style lang="scss" scoped>
@use '@/styles/theme' as *;

.main-layout-container {
  display: flex;
  height: 100vh;
  background: var(--bg-primary);
  overflow: hidden;
}

.main-sidebar {
  width: 220px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, var(--bg-secondary) 0%, var(--bg-primary) 100%);
  border-right: 1px solid var(--border-default);
  position: relative;
  z-index: 10;

  &::after {
    content: '';
    position: absolute;
    top: 0;
    right: -1px;
    width: 1px;
    height: 100%;
    background: linear-gradient(180deg, transparent 0%, var(--accent-dim) 50%, transparent 100%);
    pointer-events: none;
  }
}

.sidebar-logo-wrap {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 20px 16px 16px;
  border-bottom: 1px solid var(--border-default);
  cursor: pointer;
  transition: opacity var(--transition-fast);
  margin-bottom: 4px;

  &:hover { opacity: 0.85; }
}

.sidebar-logo-icon {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  animation: pulse-ring 4s ease-in-out infinite;
}

.sidebar-logo-group {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.sidebar-logo-text {
  font-size: var(--font-size-md);
  font-weight: 700;
  color: var(--text-primary);
  letter-spacing: 0.5px;
  white-space: nowrap;
  line-height: 1.2;
}

.sidebar-logo-ver {
  font-size: 10px;
  font-weight: 500;
  color: var(--text-muted);
  letter-spacing: 0.5px;
}

.sidebar-nav {
  flex: 1;
  padding: 8px 0;
  overflow-y: auto;
  overflow-x: hidden;
}

.nav-section-header {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 16px 16px 8px;
}

.nav-section-line {
  width: 12px;
  height: 1px;
  background: var(--border-default);
  flex-shrink: 0;
}

.nav-section-text {
  font-size: 11px;
  font-weight: 600;
  color: var(--text-muted);
  text-transform: uppercase;
  letter-spacing: 1px;
}

.sidebar-nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  margin: 1px 8px;
  border-radius: var(--radius-sm);
  cursor: pointer;
  color: var(--text-secondary);
  font-size: var(--font-size-sm);
  font-weight: 500;
  transition: all var(--transition-base);
  overflow: hidden;
  user-select: none;

  &--admin {
    padding-left: 24px;
    font-size: var(--font-size-xs);
  }

  .nav-icon {
    font-size: 18px;
    flex-shrink: 0;
    transition: color var(--transition-fast), transform var(--transition-fast);
  }

  .nav-label {
    white-space: nowrap;
  }

  .nav-active-pill {
    position: absolute;
    left: 0;
    top: 4px;
    bottom: 4px;
    width: 3px;
    border-radius: 0 3px 3px 0;
    background: var(--accent);
    transform: scaleX(0);
    transform-origin: left;
    transition: transform var(--transition-base);
    box-shadow: 0 0 8px rgba(78, 110, 242, 0.6);
  }

  &:hover {
    color: var(--text-primary);
    background: var(--bg-hover);

    .nav-icon {
      transform: translateX(2px);
    }
  }

  &.active {
    color: var(--accent);
    background: var(--bg-active);
    font-weight: 600;

    .nav-active-pill {
      transform: scaleX(1);
    }

    .nav-icon {
      color: var(--accent);
    }
  }
}

.sidebar-footer {
  padding: 10px 12px;
  border-top: 1px solid var(--border-default);
  display: flex;
  align-items: center;
  gap: 10px;
  background: rgba(0, 0, 0, 0.15);
}

.sidebar-user-section {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: 1;
  min-width: 0;
  cursor: pointer;
  border-radius: var(--radius-sm);
  padding: 4px 8px 4px 0;
  transition: background var(--transition-fast);

  &:hover {
    background: var(--bg-hover);
  }
}

.user-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--accent-dim) 0%, rgba(78, 110, 242, 0.2) 100%);
  border: 2px solid rgba(78, 110, 242, 0.4);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.avatar-initial {
  font-size: var(--font-size-sm);
  font-weight: 700;
  color: var(--accent);
}

.user-info {
  display: flex;
  flex-direction: column;
  gap: 1px;
  min-width: 0;
}

.user-name-row {
  display: flex;
  align-items: center;
  gap: 6px;
}

.user-name {
  font-size: var(--font-size-sm);
  color: var(--text-primary);
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.admin-badge {
  display: inline-flex;
  align-items: center;
  font-size: 9px;
  font-weight: 700;
  color: var(--success);
  background: rgba(0, 200, 150, 0.12);
  border: 1px solid rgba(0, 200, 150, 0.25);
  border-radius: 3px;
  padding: 0 5px;
  line-height: 15px;
  letter-spacing: 0.5px;
  flex-shrink: 0;
}

.user-phone {
  font-size: 11px;
  color: var(--text-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.logout-btn {
  width: 32px;
  height: 32px;
  background: transparent;
  border: 1px solid var(--border-default);
  border-radius: var(--radius-sm);
  color: var(--text-muted);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all var(--transition-fast);
  flex-shrink: 0;
  font-size: 16px;

  &:hover {
    color: var(--error);
    border-color: rgba(240, 72, 100, 0.4);
    background: rgba(240, 72, 100, 0.06);
  }
}

.main-content-area {
  flex: 1;
  overflow-y: auto;
  background: var(--bg-primary);
  position: relative;
  contain: layout paint;

  &::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    height: 1px;
    background: linear-gradient(90deg, transparent 0%, var(--border-active) 50%, transparent 100%);
    opacity: 0.3;
    pointer-events: none;
    z-index: 1;
  }
}

.route-stage {
  min-height: 100%;
}

.main-content-area--switching .route-stage {
  animation: page-route-in 220ms cubic-bezier(0.22, 1, 0.36, 1) both;
}

@keyframes page-route-in {
  from {
    opacity: 0;
    transform: translate3d(0, 14px, 0) scale(0.995);
    filter: saturate(0.9);
  }
  to {
    opacity: 1;
    transform: translate3d(0, 0, 0) scale(1);
    filter: saturate(1);
  }
}

.route-fallback {
  min-height: 220px;
  padding: 28px 36px;
}

.route-fallback-bar {
  display: block;
  width: min(360px, 60vw);
  height: 3px;
  border-radius: 999px;
  overflow: hidden;
  background: rgba(78, 110, 242, 0.12);
  position: relative;
}

.route-fallback-bar::after {
  content: '';
  position: absolute;
  inset: 0;
  width: 40%;
  background: linear-gradient(90deg, transparent, var(--accent), transparent);
  animation: route-loading 900ms ease-in-out infinite;
}

@keyframes route-loading {
  from { transform: translateX(-100%); }
  to { transform: translateX(260%); }
}

.mobile-bottom-nav {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  height: 56px;
  background: var(--bg-secondary);
  border-top: 1px solid var(--border-default);
  display: flex;
  justify-content: space-around;
  align-items: center;
  z-index: 1000;
  backdrop-filter: blur(12px);

  .nav-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 2px;
    font-size: var(--font-size-xs);
    color: var(--text-secondary);
    text-decoration: none;

    &.router-link-active {
      color: var(--accent);
    }
  }
}

@media (max-width: 768px) {
  .main-content-area {
    padding-bottom: 64px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .main-content-area--switching .route-stage {
    animation: page-route-fade 120ms ease both;
  }

  .route-fallback-bar::after {
    animation: none;
  }
}

@keyframes page-route-fade {
  from { opacity: 0; }
  to { opacity: 1; }
}
</style>
