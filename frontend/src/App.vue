<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useAuthStore } from '@/store/auth'
import { useRouter, useRoute } from 'vue-router'
import { gsap } from 'gsap'

const authStore = useAuthStore()
const router = useRouter()
const route = useRoute()
const globalLoading = ref(false)
let loadingTimer: ReturnType<typeof window.setTimeout> | undefined

onMounted(async () => {
  router.beforeEach((_to, _from, next) => {
    if (loadingTimer) window.clearTimeout(loadingTimer)
    globalLoading.value = true
    void nextTick(() => {
      gsap.fromTo('.global-loading-bar', { scaleX: 0 }, { scaleX: 0.72, duration: 0.42, ease: 'power2.out' })
    })
    next()
  })
  router.afterEach(() => {
    void nextTick(() => {
      gsap.to('.global-loading-bar', {
        scaleX: 1,
        duration: 0.18,
        ease: 'power1.out',
        onComplete: () => {
          loadingTimer = window.setTimeout(() => {
            globalLoading.value = false
          }, 120)
        },
      })
    })
  })

  if (authStore.isLoggedIn) {
    try {
      await authStore.fetchMe()
    } catch {
      authStore.logout()
      if (!route.meta.public) {
        router.push('/login')
      }
    }
  }
})

onBeforeUnmount(() => {
  if (loadingTimer) window.clearTimeout(loadingTimer)
})
</script>

<template>
  <div v-show="globalLoading" class="global-loading">
    <span class="global-loading-bar" />
  </div>
  <router-view v-slot="{ Component, route }">
    <transition name="app-shell" appear>
      <component :is="Component" :key="route.matched[0]?.path || route.path" />
    </transition>
  </router-view>
</template>

<style scoped>
.global-loading {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  height: 3px;
  z-index: 3000;
  pointer-events: none;
  background: rgba(78, 110, 242, 0.08);
}

.global-loading-bar {
  display: block;
  width: 100%;
  height: 100%;
  transform: scaleX(0);
  transform-origin: left;
  background: linear-gradient(90deg, var(--accent), #00d2d3);
  box-shadow: 0 0 18px rgba(78, 110, 242, 0.55);
}

.app-shell-enter-active,
.app-shell-leave-active {
  transition: opacity 180ms ease, transform 180ms ease;
}

.app-shell-enter-from {
  opacity: 0;
  transform: translateY(8px);
}

.app-shell-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}

@media (prefers-reduced-motion: reduce) {
  .app-shell-enter-active,
  .app-shell-leave-active {
    transition: none;
  }

  .app-shell-enter-from,
  .app-shell-leave-to {
    transform: none;
  }
}
</style>
