<script setup lang="ts">
import { onMounted } from 'vue'
import { useAuthStore } from '@/store/auth'
import { useRouter, useRoute } from 'vue-router'

const authStore = useAuthStore()
const router = useRouter()
const route = useRoute()

onMounted(async () => {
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
</script>

<template>
  <router-view />
</template>
