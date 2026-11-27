import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getRouters } from '@/api/auth'
import { filterAsyncRouter } from '@/utils/permission'
import router from '@/router'

export const usePermissionStore = defineStore('permission', () => {
  /** 侧栏用的菜单树（后端 RouterVo） */
  const sidebarRouters = ref([])
  /** 已 addRoute 的顶层路由 name，退出时 remove */
  const addedRouteNames = ref([])
  const routesLoaded = ref(false)

  /** 拉 getRouters → 转换 → 写入 sidebar → 挂到 RootLayout */
  async function generateRoutes() {
    const { data: res } = await getRouters()
    const raw = res.data || []
    sidebarRouters.value = raw
    const accessRoutes = filterAsyncRouter(raw)
    // 顶层 Layout 的 children 挂到已有 RootLayout，避免再挂一套 Layout → 切菜单 remount → WS/消息请求踩 401
    accessRoutes.forEach((r) => {
      const kids = r.children?.length ? r.children : [r]
      kids.forEach((child) => {
        const path = joinRoutePath(r.children?.length ? r.path : '', child.path)
        const route = { ...child, path }
        router.addRoute('RootLayout', route)
        if (route.name) addedRouteNames.value.push(route.name)
      })
    })
    routesLoaded.value = true
    return accessRoutes
  }

  /** /monitor + server → monitor/server（RootLayout 子路由不要前导 /） */
  function joinRoutePath(parentPath, childPath) {
    const p = String(parentPath || '').replace(/^\//, '').replace(/\/$/, '')
    const c = String(childPath || '').replace(/^\//, '')
    if (!c) return p
    if (!p) return c
    return `${p}/${c}`
  }

  function resetRoutes() {
    addedRouteNames.value.forEach((name) => {
      if (router.hasRoute(name)) {
        router.removeRoute(name)
      }
    })
    addedRouteNames.value = []
    sidebarRouters.value = []
    routesLoaded.value = false
  }

  return { sidebarRouters, addedRouteNames, routesLoaded, generateRoutes, resetRoutes }
})
