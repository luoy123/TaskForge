import { createRouter, createWebHistory } from 'vue-router'
import { usePermissionStore } from '@/stores/permission'

/**
 * 常量路由：只保留公开页 + 布局壳 + 首页 + 不进菜单的详情页（项目任务列表）。
 * 业务页全部走 getRouters 动态挂载（F04-2）。
 */
export const constantRoutes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { public: true },
  },
  {
    path: '/share',
    name: 'PublicShare',
    component: () => import('@/views/public/share/index.vue'),
    meta: { public: true, title: '文件分享' },
  },
  {
    path: '/',
    name: 'RootLayout',
    component: () => import('@/layout/index.vue'),
    redirect: '/home',
    children: [
      {
        path: 'home',
        name: 'Home',
        component: () => import('@/views/home/index.vue'),
        meta: { title: '首页' },
      },
      {
        path: 'project/task',
        name: 'ProjectTask',
        component: () => import('@/views/project/task/index.vue'),
        meta: { title: '任务列表' },
      },
      {
        path: 'project/task-type',
        name: 'ProjectTaskType',
        component: () => import('@/views/project/task-type/index.vue'),
        meta: { title: '任务类型' },
      },
      {
        path: 'materials/list',
        name: 'MaterialsList',
        component: () => import('@/views/materials/list/index.vue'),
        meta: { title: '物料管理' },
      },
      {
        path: 'document/type',
        name: 'DocumentType',
        component: () => import('@/views/document/type/index.vue'),
        meta: { title: '文档类型' },
      },
      {
        path: 'document/data',
        name: 'DocumentData',
        component: () => import('@/views/document/data/index.vue'),
        meta: { title: '文档记录' },
      },
      {
        path: 'public/file',
        name: 'PublicFile',
        component: () => import('@/views/public/file/index.vue'),
        meta: { title: '公共网盘' },
      },
      // 不能加 name：beforeEach 里 next({ ...to }) 会带着 name 停在 404，动态路由加完也匹配不到
      {
        path: ':pathMatch(.*)*',
        component: () => import('@/views/error/404.vue'),
        meta: { title: '页面不存在' },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: constantRoutes,
})

router.beforeEach(async (to, _from, next) => {
  const token = localStorage.getItem('Admin-Token')
  if (to.meta.public) {
    next()
    return
  }
  if (!token) {
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }

  const permissionStore = usePermissionStore()
  if (permissionStore.routesLoaded) {
    next()
    return
  }

  try {
    const { useUserStore } = await import('@/stores/user')
    const userStore = useUserStore()
    if (!userStore.name) await userStore.fetchUserInfo()
    await permissionStore.generateRoutes()
    next({ ...to, replace: true })
  } catch (e) {
    permissionStore.resetRoutes()
    try {
      const { useUserStore } = await import('@/stores/user')
      useUserStore().logout()
    } catch {
      localStorage.removeItem('Admin-Token')
    }
    next({ path: '/login', query: { redirect: to.fullPath } })
  }
})

export default router
