import { watch } from 'vue'
import { authHasPermi } from '@/utils/auth'
import { useUserStore } from '@/stores/user'

/**
 * v-hasPermi="'system:user:add'"
 * v-hasPermi="['system:user:edit', 'system:user:add']"
 * 无权限则隐藏节点（不用 removeChild，避免与 EP dropdown/Teleport 互殴卡死主线程）。
 * 监听 permissions，避免 getInfo 晚于挂载时按钮一直显示。
 */
function apply(el, value) {
  if (value == null || value === '' || (Array.isArray(value) && !value.length)) {
    throw new Error(`v-hasPermi 需要权限字，例如 v-hasPermi="'system:user:add'"`)
  }
  const ok = authHasPermi(value)
  el.style.display = ok ? '' : 'none'
  if (ok) {
    el.removeAttribute('aria-hidden')
  } else {
    el.setAttribute('aria-hidden', 'true')
  }
  // 仅表单控件 / 按钮写 disabled，避免给普通节点乱打属性
  const canDisable =
    el instanceof HTMLButtonElement ||
    el instanceof HTMLInputElement ||
    el instanceof HTMLSelectElement ||
    el instanceof HTMLTextAreaElement ||
    el.getAttribute('role') === 'button' ||
    el.classList?.contains('el-button')
  if (canDisable) {
    if (ok) el.removeAttribute('disabled')
    else el.setAttribute('disabled', 'disabled')
  }
}

export default {
  mounted(el, binding) {
    const userStore = useUserStore()
    const run = () => apply(el, binding.value)
    run()
    el.__tfHasPermiStop = watch(() => userStore.permissions, run, { deep: true })
  },
  updated(el, binding) {
    apply(el, binding.value)
  },
  unmounted(el) {
    el.__tfHasPermiStop?.()
    delete el.__tfHasPermiStop
  },
}
