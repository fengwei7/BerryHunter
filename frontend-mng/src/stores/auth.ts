import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as authApi from '@/api/auth'
import { clearToken, getToken, setToken } from '@/api/http'
import type { LoginDTO, UserVO } from '@/api/types'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(getToken())
  const user = ref<UserVO | null>(null)

  const isLoggedIn = computed(() => !!token.value)
  const permissions = computed<string[]>(() => user.value?.permissions ?? [])
  const roles = computed<string[]>(() => user.value?.roles ?? [])
  const isAdmin = computed(() => roles.value.includes('admin'))

  function hasPermission(code: string): boolean {
    return permissions.value.includes(code)
  }

  function hasRole(code: string): boolean {
    return roles.value.includes(code)
  }

  async function login(dto: LoginDTO): Promise<void> {
    const newToken = await authApi.login(dto)
    token.value = newToken
    setToken(newToken)
    await loadInfo()
  }

  async function loadInfo(): Promise<void> {
    user.value = await authApi.getInfo()
  }

  function clearSession(): void {
    token.value = null
    user.value = null
    clearToken()
  }

  async function logout(): Promise<void> {
    try {
      if (token.value) {
        await authApi.logout()
      }
    } catch {
      // 会话可能已失效，忽略登出接口错误
    } finally {
      clearSession()
    }
  }

  return {
    token,
    user,
    isLoggedIn,
    permissions,
    roles,
    isAdmin,
    hasPermission,
    hasRole,
    login,
    loadInfo,
    clearSession,
    logout,
  }
})