import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api/auth'
import type { UserVO } from '@/types/api'
import type { AxiosResponse } from 'axios'
import type { ApiResult, LoginResult } from '@/types/api'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem('token') || '')
  const user = ref<UserVO | null>(null)

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => !!user.value?.admin)
  const isSuperAdmin = computed(() => !!user.value?.superAdmin)

  async function login(phone: string, password: string) {
    const res: AxiosResponse<ApiResult<LoginResult>> = await authApi.login(phone, password)
    const data = res.data.data
    token.value = data.token
    localStorage.setItem('token', data.token)
    await fetchMe()
  }

  async function register(phone: string, password: string) {
    const res: AxiosResponse<ApiResult<LoginResult>> = await authApi.register(phone, password)
    const data = res.data.data
    token.value = data.token
    localStorage.setItem('token', data.token)
    await fetchMe()
  }

  async function fetchMe() {
    try {
      const res: AxiosResponse<ApiResult<UserVO>> = await authApi.getMe()
      user.value = res.data.data
    } catch {
      // token may be stale
      user.value = null
    }
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('token')
  }

  return { token, user, isLoggedIn, isAdmin, isSuperAdmin, login, register, fetchMe, logout }
})
