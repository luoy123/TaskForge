import { defineStore } from 'pinia'
import { computed, ref, watch } from 'vue'

const STORAGE_KEY = 'taskforge-theme'

function readStored() {
  try {
    const v = localStorage.getItem(STORAGE_KEY)
    return v === 'dark' ? 'dark' : 'light'
  } catch {
    return 'light'
  }
}

function applyDom(mode) {
  document.documentElement.classList.toggle('dark', mode === 'dark')
}

export const useThemeStore = defineStore('theme', () => {
  const mode = ref(readStored())
  applyDom(mode.value)

  const isDark = computed(() => mode.value === 'dark')

  function setTheme(next) {
    mode.value = next === 'dark' ? 'dark' : 'light'
  }

  function toggleTheme() {
    setTheme(isDark.value ? 'light' : 'dark')
  }

  watch(
    mode,
    (v) => {
      applyDom(v)
      try {
        localStorage.setItem(STORAGE_KEY, v)
      } catch {
        /* ignore */
      }
    },
    { immediate: true },
  )

  return { mode, isDark, setTheme, toggleTheme }
})
