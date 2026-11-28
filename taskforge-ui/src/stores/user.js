import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getInfo, login as loginApi, logout as logoutApi } from '@/api/auth'
import { usePermissionStore } from '@/stores/permission'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('Admin-Token') || '')
  const name = ref('')
  const nickName = ref('')
  const avatar = ref('')
  const userId = ref(null)
  const roles = ref([])
  const permissions = ref([])

  /**
   * @param {{ username: string, password: string, code?: string, uuid?: string }} payload
   */
  async function login(payload) {
    const body = {
      username: payload.username,
      password: payload.password,
    }
    if (payload.uuid) {
      body.code = payload.code ?? ''
      body.uuid = payload.uuid
    }
    const { data: res } = await loginApi(body)
    const raw = res.data
    const nextToken = typeof raw === 'string' ? raw : raw?.token
    if (!nextToken) {
      throw new Error('登录响应缺少 token')
    }
    token.value = nextToken
    localStorage.setItem('Admin-Token', nextToken)
  }

  async function fetchUserInfo() {
    const { data: res } = await getInfo()
    const payload = res.data || {}
    const user = payload.user || {}
    name.value = user.userName || ''
    nickName.value = user.nickName || ''
    avatar.value = user.avatar || ''
    userId.value = user.userId ?? null
    roles.value = payload.roles || []
    permissions.value = payload.permissions || []
  }

  function setAvatar(url) {
    avatar.value = url || ''
  }

  async function logout() {
    if (token.value) {
      try {
        await logoutApi()
      } catch {
        // 令牌已失效或网络异常时仍继续清理本地状态
      }
    }
    try {
      usePermissionStore().resetRoutes()
    } catch {
      // pinia 未就绪时忽略
    }
    token.value = ''
    name.value = ''
    nickName.value = ''
    avatar.value = ''
    userId.value = null
    roles.value = []
    permissions.value = []
    localStorage.removeItem('Admin-Token')
  }

  return {
    token,
    name,
    nickName,
    avatar,
    userId,
    roles,
    permissions,
    login,
    fetchUserInfo,
    setAvatar,
    logout,
  }
})
