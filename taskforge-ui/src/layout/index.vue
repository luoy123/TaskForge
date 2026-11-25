<template>
  <el-container class="layout">
    <el-aside width="220px" class="aside">
      <div class="brand">TaskForge</div>
      <el-menu :default-active="active" router>
        <el-menu-item index="/home">
          <span>首页</span>
        </el-menu-item>

        <SidebarItem
          v-for="route in permissionStore.sidebarRouters"
          :key="route.path || route.name"
          :item="route"
        />
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="header-right">
          <el-badge :value="unreadCount" :hidden="unreadCount === 0" :max="99" class="msg-badge">
            <el-button circle text @click="msgDrawerOpen = true" title="站内消息">
              <el-icon :size="20"><Bell /></el-icon>
            </el-button>
          </el-badge>
          <el-upload
            :show-file-list="false"
            accept="image/*"
            :http-request="handleAvatarUpload"
          >
            <el-avatar :size="32" :src="avatarSrc" class="avatar">
              {{ avatarLetter }}
            </el-avatar>
          </el-upload>
          <span class="uname">{{ displayName }}</span>
          <el-button link type="primary" @click="onLogout">退出</el-button>
        </div>
      </el-header>
      <MessageDrawer ref="msgDrawerRef" v-model="msgDrawerOpen" @changed="onMessagesChanged" />
      <el-main>
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElNotification } from 'element-plus'
import { uploadAvatar } from '@/api/system/profile'
import { listMyMessage } from '@/api/oa/message'
import { connectWs, closeWs } from '@/utils/websocket'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import SidebarItem from './SidebarItem.vue'
import MessageDrawer from '@/components/oa/MessageDrawer.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()
const active = computed(() => route.path)

const msgDrawerOpen = ref(false)
const msgDrawerRef = ref(null)
const unreadCount = ref(0)

const displayName = computed(
  () => userStore.nickName || userStore.name || '未拉取用户信息',
)

const avatarLetter = computed(() => {
  const n = displayName.value
  return n && n !== '未拉取用户信息' ? n.slice(0, 1).toUpperCase() : '?'
})

/** /profile/... → 经 vite 代理到后端 */
const avatarSrc = computed(() => {
  const a = userStore.avatar
  if (!a) return ''
  if (a.startsWith('http://') || a.startsWith('https://') || a.startsWith('data:')) {
    return a
  }
  const base = import.meta.env.VITE_APP_BASE_API || ''
  if (a.startsWith('/profile')) {
    return `${base}${a}`
  }
  return a
})

onMounted(async () => {
  if (userStore.token && !userStore.name) {
    try {
      await userStore.fetchUserInfo()
    } catch {
      // 401 时 request 会跳登录
    }
  }
  if (userStore.token) {
    refreshUnread()
    startWs()
  }
})

onUnmounted(() => {
  closeWs()
})

function startWs() {
  if (!userStore.token) return
  connectWs(userStore.token, {
    onMessage: (data) => {
      ElNotification({
        title: data.title || '新消息',
        message: data.content || '',
        duration: 4500,
      })
      refreshUnread()
      if (msgDrawerOpen.value) {
        msgDrawerRef.value?.loadList?.()
      }
    },
  })
}

function onMessagesChanged(list) {
  unreadCount.value = (list || []).filter((m) => m.readFlag === 0).length
}

async function refreshUnread() {
  try {
    const { data: res } = await listMyMessage()
    onMessagesChanged(res.data || [])
  } catch {
    unreadCount.value = 0
  }
}

async function handleAvatarUpload(option) {
  const form = new FormData()
  form.append('avatarfile', option.file)
  try {
    const { data: res } = await uploadAvatar(form)
    const imgUrl = res.data?.imgUrl || ''
    userStore.setAvatar(imgUrl)
    ElMessage.success('头像已更新')
    option.onSuccess?.()
  } catch (e) {
    option.onError?.(e)
  }
}

function onLogout() {
  closeWs()
  permissionStore.resetRoutes()
  userStore.logout()
  router.push('/login')
}
</script>

<style scoped lang="scss">
.layout {
  min-height: 100vh;
}

.aside {
  background: #0f172a;
  color: #e2e8f0;

  .brand {
    height: 56px;
    display: grid;
    place-items: center;
    font-weight: 700;
    letter-spacing: 0.06em;
    border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  }

  :deep(.el-menu) {
    border-right: none;
    background: transparent;
  }

  :deep(.el-menu-item),
  :deep(.el-sub-menu__title) {
    color: #cbd5e1;
  }

  :deep(.el-menu-item.is-active) {
    color: #fff;
    background: rgba(15, 118, 110, 0.35);
  }
}

.header {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  border-bottom: 1px solid #e2e8f0;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.msg-badge {
  margin-right: 4px;
  :deep(.el-badge__content) {
    border: none;
  }
}

.avatar {
  cursor: pointer;
  background: #0f766e;
  color: #fff;
  font-size: 14px;
}

.uname {
  color: #334155;
  font-size: 14px;
}
</style>
