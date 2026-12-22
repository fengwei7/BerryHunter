import { defineStore } from 'pinia'
import { ref, watch } from 'vue'

const THEME_KEY = 'ui_theme'

export const useUiStore = defineStore('ui', () => {
  const dark = ref<boolean>(localStorage.getItem(THEME_KEY) === 'dark')
  const siderCollapsed = ref(false)

  watch(dark, (value) => {
    localStorage.setItem(THEME_KEY, value ? 'dark' : 'light')
  })

  function toggleTheme(): void {
    dark.value = !dark.value
  }

  function toggleSider(): void {
    siderCollapsed.value = !siderCollapsed.value
  }

  return { dark, siderCollapsed, toggleTheme, toggleSider }
})