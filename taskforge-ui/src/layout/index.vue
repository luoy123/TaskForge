<template>
  <el-container class="layout" :class="{ 'is-collapsed': collapsed }">
    <el-aside :width="asideWidth" class="aside">
      <div class="brand">
        <img :src="brandLogo" alt="TaskForge" class="brand-logo" />
        <span v-show="!collapsed" class="brand-text">TaskForge</span>
      </div>
      <el-scrollbar class="aside-scroll">
        <el-menu
          :default-active="active"
          :collapse="collapsed"
          :collapse-transition="false"
          router
        >
          <el-menu-item index="/home">
            <el-icon><HomeFilled /></el-icon>
            <span>首页</span>
          </el-menu-item>

          <SidebarItem
            v-for="route in permissionStore.sidebarRouters"
            :key="route.path || route.name"
            :item="route"
          />
        </el-menu>
      </el-scrollbar>
    </el-aside>

    <el-container class="main-wrap">
      <el-header class="header" height="56px">
        <div class="header-left">
          <el-button class="icon-btn" text circle @click="collapsed = !collapsed" title="折叠侧栏">
            <el-icon :size="18"><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/home' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-if="route.meta?.title && route.path !== '/home'">
              {{ route.meta.title }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <el-button
            class="icon-btn"
            text
            circle
            :title="themeStore.isDark ? '切换浅色' : '切换深色'"
            @click="themeStore.toggleTheme()"
          >
            <el-icon :size="18"><Moon v-if="!themeStore.isDark" /><Sunny v-else /></el-icon>
          </el-button>

          <el-badge :value="unreadCount" :hidden="unreadCount === 0" :max="99" class="msg-badge">
            <el-button class="icon-btn" text circle @click="msgDrawerOpen = true" title="站内消息">
              <el-icon :size="18"><Bell /></el-icon>
            </el-button>
          </el-badge>

          <el-dropdown trigger="click" @command="onUserCommand">
            <div class="user-chip">
              <el-avatar :size="32" :src="avatarSrc" class="avatar" @error="onAvatarError">
                <img :src="defaultAvatar" alt="avatar" />
              </el-avatar>
              <span class="uname">{{ displayName }}</span>
              <el-icon class="chev"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="avatar">
                  <el-upload
                    class="avatar-upload-item"
                    :show-file-list="false"
                    accept="image/*"
                    :http-request="handleAvatarUpload"
                  >
                    <span>更换头像</span>
                  </el-upload>
                </el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <MessageDrawer ref="msgDrawerRef" v-model="msgDrawerOpen" @changed="onMessagesChanged" />
      <el-main class="main">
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
import { useThemeStore } from '@/stores/theme'
import SidebarItem from './SidebarItem.vue'
import MessageDrawer from '@/components/oa/MessageDrawer.vue'
import brandLogo from '@/assets/brand-logo.png'
import defaultAvatar from '@/assets/default-avatar.jpg'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()
const themeStore = useThemeStore()
const active = computed(() => route.path)

const collapsed = ref(false)
const asideWidth = computed(() => (collapsed.value ? '64px' : '240px'))

const msgDrawerOpen = ref(false)
const msgDrawerRef = ref(null)
const unreadCount = ref(0)

const displayName = computed(
  () => userStore.nickName || userStore.name || '未拉取用户信息',
)

const avatarFailed = ref(false)

/** /profile/... → 经代理到后端；未上传或加载失败时使用内置精致头像 */
const avatarSrc = computed(() => {
  if (avatarFailed.value) return defaultAvatar
  const a = userStore.avatar
  if (!a) return defaultAvatar
  if (a.startsWith('http://') || a.startsWith('https://') || a.startsWith('data:')) {
    return a
  }
  const base = import.meta.env.VITE_APP_BASE_API || ''
  if (a.startsWith('/profile')) {
    return `${base}${a}`
  }
  return a
})

function onAvatarError() {
  avatarFailed.value = true
  return true
}

onMounted(async () => {
  if (userStore.token && !userStore.name) {
    try {
      await userStore.fetchUserInfo()
    } catch {
      // 401 时 request 会跳登录
    }
  }
  // 动态路由曾套第二层 Layout 时会反复 mount/unmount；WS 只在有 token 时连一次即可
  if (userStore.token) {
    refreshUnread()
    startWs()
  }
})

onUnmounted(() => {
  // RootLayout 常驻后几乎不卸；若卸了再关，避免泄漏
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
    onRetryExhausted: () => {
      ElMessage.warning('实时消息连接失败，铃铛需手动刷新；可刷新页面重试')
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
    avatarFailed.value = false
    userStore.setAvatar(imgUrl)
    ElMessage.success('头像已更新')
    option.onSuccess?.()
  } catch (e) {
    option.onError?.(e)
  }
}

function onUserCommand(cmd) {
  if (cmd === 'logout') onLogout()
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
  background: var(--tf-bg-page);
}

.aside {
  position: sticky;
  top: 0;
  height: 100vh;
  z-index: 20;
  display: flex;
  flex-direction: column;
  background: var(--tf-bg-surface);
  border-right: 1px solid var(--tf-border);
  transition: width 0.25s var(--tf-ease);
  overflow: hidden;

  .brand {
    height: var(--tf-header-height);
    flex-shrink: 0;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 0 16px;
    border-bottom: 1px solid var(--tf-border-subtle);
  }

  .brand-logo {
    width: 30px;
    height: 30px;
    border-radius: 8px;
    object-fit: cover;
    flex-shrink: 0;
    box-shadow: 0 2px 8px rgba(0, 113, 227, 0.24);
  }

  .brand-text {
    font-weight: 700;
    font-size: 15px;
    letter-spacing: -0.02em;
    color: var(--tf-text-primary);
    white-space: nowrap;
  }

  .aside-scroll {
    flex: 1;
    padding: 10px 8px 16px;
  }

  :deep(.el-menu) {
    border-right: none;
    background: transparent;
    --el-menu-bg-color: transparent;
    --el-menu-hover-bg-color: var(--tf-primary-soft);
    --el-menu-active-color: var(--tf-primary);
    --el-menu-text-color: var(--tf-text-secondary);
    --el-menu-item-height: 40px;
  }

  :deep(.el-menu-item),
  :deep(.el-sub-menu__title) {
    border-radius: 999px;
    margin: 2px 0;
    color: var(--tf-text-secondary);
    transition: background-color 0.2s var(--tf-ease), color 0.2s var(--tf-ease);
  }

  :deep(.el-menu-item:hover),
  :deep(.el-sub-menu__title:hover) {
    background: var(--tf-primary-soft) !important;
    color: var(--tf-primary);
  }

  :deep(.el-menu-item.is-active) {
    color: var(--tf-primary) !important;
    background: var(--tf-primary-soft) !important;
    font-weight: 600;
  }

  :deep(.el-menu--collapse) {
    width: 100%;
  }
}

.main-wrap {
  min-width: 0;
}

.header {
  position: sticky;
  top: 0;
  z-index: 15;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 16px;
  background: color-mix(in srgb, var(--tf-bg-surface) 88%, transparent);
  backdrop-filter: saturate(160%) blur(12px);
  -webkit-backdrop-filter: saturate(160%) blur(12px);
  border-bottom: 1px solid var(--tf-border);
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.header-left {
  gap: 4px;
  min-width: 0;

  :deep(.el-breadcrumb__inner),
  :deep(.el-breadcrumb__inner a) {
    color: var(--tf-text-secondary);
    font-weight: 500;
  }

  :deep(.el-breadcrumb__item:last-child .el-breadcrumb__inner) {
    color: var(--tf-text-primary);
  }
}

.icon-btn {
  color: var(--tf-text-secondary);

  &:hover {
    color: var(--tf-primary);
    background: var(--tf-primary-soft);
  }
}

.msg-badge {
  :deep(.el-badge__content) {
    border: none;
  }
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 4px 8px 4px 4px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 0.2s var(--tf-ease);

  &:hover {
    background: var(--tf-primary-soft);
  }
}

.avatar {
  background: var(--tf-bg-subtle);
  border: 1px solid var(--tf-border);
  box-shadow: var(--tf-shadow-xs);
}

.uname {
  color: var(--tf-text-primary);
  font-size: 13px;
  font-weight: 500;
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chev {
  color: var(--tf-text-muted);
  font-size: 12px;
}

.avatar-upload-item {
  display: block;
  width: 100%;

  :deep(.el-upload) {
    display: block;
    width: 100%;
    text-align: left;
  }
}

.main {
  padding: 0;
  background: var(--tf-bg-page);
  min-height: calc(100vh - var(--tf-header-height));
}

@media (max-width: 768px) {
  .uname {
    display: none;
  }
}
</style>
