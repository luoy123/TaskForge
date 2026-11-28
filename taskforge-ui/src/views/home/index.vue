<template>
  <div class="home page">
    <!-- Top Executive Hero Bento -->
    <section class="hero-card">
      <div class="hero-ambient" aria-hidden="true" />
      <div class="hero-left">
        <div class="hero-kicker">
          <span class="live-dot" />
          <span>{{ todayText }}</span>
          <span class="sep">·</span>
          <span>WORKSPACE OVERVIEW</span>
        </div>
        <h2>{{ greetingText }}，{{ greetName }}</h2>
        <p class="hero-sub">
          实时掌握项目推进、任务排期与流程审批动态，保持清晰与专注。
        </p>
      </div>
      <div class="hero-actions">
        <el-button type="primary" round class="hero-btn" @click="goTo(myTaskRoute)">
          <el-icon><Tickets /></el-icon>
          <span>进入任务看板</span>
        </el-button>
        <el-button round class="hero-btn ghost" @click="goTo(todoRoute)">
          <el-icon><Stamp /></el-icon>
          <span>待办审批</span>
          <span v-if="todoCount > 0" class="pill-count">{{ todoCount }}</span>
        </el-button>
      </div>
    </section>

    <!-- KPI Row -->
    <el-row :gutter="16" class="kpi-row">
      <el-col :xs="12" :sm="6" v-for="item in cards" :key="item.key">
        <div
          class="kpi-card"
          :data-tone="item.tone"
          role="button"
          tabindex="0"
          @click="goTo(item.to)"
          @keyup.enter="goTo(item.to)"
        >
          <div class="kpi-top">
            <div class="kpi-icon">
              <el-icon :size="18"><component :is="item.icon" /></el-icon>
            </div>
            <span class="kpi-badge">{{ item.badge }}</span>
          </div>
          <div class="kpi-value">{{ item.value }}</div>
          <div class="kpi-label">{{ item.label }}</div>
          <div class="kpi-bar">
            <span class="kpi-bar-fill" :style="{ width: `${item.progress}%` }" />
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- Main Asymmetric Bento Grid -->
    <el-row :gutter="16" class="bento-grid">
      <!-- Left Primary Column -->
      <el-col :xs="24" :lg="15">
        <!-- My Recent Tasks -->
        <div class="bento-panel">
          <div class="panel-head">
            <div class="panel-title-wrap">
              <h3>近期任务聚焦</h3>
              <div class="segmented" role="tablist">
                <button
                  type="button"
                  :class="['seg-btn', { active: taskTab === 1 }]"
                  @click="switchTaskTab(1)"
                >
                  我执行的
                </button>
                <button
                  type="button"
                  :class="['seg-btn', { active: taskTab === 3 }]"
                  @click="switchTaskTab(3)"
                >
                  我创建的
                </button>
              </div>
            </div>
            <el-button link type="primary" @click="goTo(myTaskRoute)">
              查看全部
              <el-icon class="ml-4"><ArrowRight /></el-icon>
            </el-button>
          </div>

          <div v-loading="tasksLoading" class="task-list">
            <template v-if="recentTasks.length">
              <div
                v-for="task in recentTasks"
                :key="task.taskId || task.id || task.taskName"
                class="task-row"
                @click="openProjectTasks(task.projectId)"
              >
                <span class="priority-dot" :data-priority="priorityTone(task.priorityName)" />
                <div class="task-main">
                  <div class="task-name">{{ task.taskName || '未命名任务' }}</div>
                  <div class="task-meta">
                    <span v-if="task.projectName" class="meta-chip">{{ task.projectName }}</span>
                    <span v-if="task.createdTime" class="meta-time">{{ formatShortDate(task.createdTime) }}</span>
                  </div>
                </div>
                <div class="task-right">
                  <el-tag
                    v-if="task.priorityName"
                    size="small"
                    effect="plain"
                    :type="priorityTagType(task.priorityName)"
                  >
                    {{ task.priorityName }}
                  </el-tag>
                  <el-tag size="small" effect="light" type="info">
                    {{ task.statusName || '处理中' }}
                  </el-tag>
                  <el-icon class="row-arrow"><ArrowRight /></el-icon>
                </div>
              </div>
            </template>
            <div v-else class="empty-box">
              <el-icon :size="26" class="empty-ico"><Finished /></el-icon>
              <div class="empty-title">当前暂无待聚焦任务</div>
              <div class="empty-sub">在项目模块创建任务后，将在此实时同步展示</div>
            </div>
          </div>
        </div>

        <!-- Recent Projects -->
        <div class="bento-panel">
          <div class="panel-head">
            <div class="panel-title-wrap">
              <h3>最近参与项目</h3>
              <span class="panel-count">{{ recentProjects.length }} 个活跃</span>
            </div>
            <el-button link type="primary" @click="goTo(projectListRoute)">
              项目列表
              <el-icon class="ml-4"><ArrowRight /></el-icon>
            </el-button>
          </div>

          <div v-loading="projectsLoading" class="project-grid">
            <template v-if="recentProjects.length">
              <div
                v-for="proj in recentProjects"
                :key="proj.projectId || proj.id"
                class="project-card"
                @click="openProjectTasks(proj.projectId || proj.id)"
              >
                <div class="project-card-top">
                  <div class="project-avatar">{{ (proj.projectName || 'P').slice(0, 1) }}</div>
                  <div class="project-info">
                    <div class="project-name">{{ proj.projectName || '未命名项目' }}</div>
                    <div class="project-owner">
                      负责人：{{ proj.nickName || proj.createBy || '—' }}
                    </div>
                  </div>
                  <ApprovalTag v-if="proj.approved !== undefined && proj.approved !== null" :approved="proj.approved" />
                </div>
                <div class="project-card-foot">
                  <span class="stage-pill">{{ proj.stageName || proj.statusName || '推进中' }}</span>
                  <span class="foot-link">
                    进入任务
                    <el-icon><ArrowRight /></el-icon>
                  </span>
                </div>
              </div>
            </template>
            <div v-else class="empty-box span-all">
              <el-icon :size="26" class="empty-ico"><FolderOpened /></el-icon>
              <div class="empty-title">暂无参与中的项目</div>
              <div class="empty-sub">前往项目管理新建或加入项目，即可在这里快速进入</div>
            </div>
          </div>
        </div>
      </el-col>

      <!-- Right Secondary Column -->
      <el-col :xs="24" :lg="9">
        <!-- Apple Activity Ring Health Card -->
        <div class="bento-panel health-panel">
          <div class="panel-head">
            <h3>任务履约健康度</h3>
            <span class="health-status" :data-healthy="healthRate >= 85">
              {{ healthRate >= 85 ? '状态良好' : '需关注逾期' }}
            </span>
          </div>

          <div class="ring-layout">
            <div class="ring-wrap">
              <svg viewBox="0 0 120 120" class="ring-svg" aria-label="任务健康度环形图">
                <circle class="ring-track" cx="60" cy="60" r="46" />
                <circle
                  class="ring-progress"
                  cx="60"
                  cy="60"
                  r="46"
                  :stroke-dasharray="ringCircumference"
                  :stroke-dashoffset="ringOffset"
                />
              </svg>
              <div class="ring-center">
                <div class="ring-pct">{{ healthRate }}<span>%</span></div>
                <div class="ring-caption">按期率</div>
              </div>
            </div>

            <div class="ring-legend">
              <div class="legend-item">
                <span class="dot blue" />
                <span class="legend-name">正常推进</span>
                <strong class="legend-val">{{ normalTaskCount }}</strong>
              </div>
              <div class="legend-item">
                <span class="dot green" />
                <span class="legend-name">今日任务</span>
                <strong class="legend-val">{{ stats.todayTaskNum ?? 0 }}</strong>
              </div>
              <div class="legend-item">
                <span class="dot purple" />
                <span class="legend-name">待办审批</span>
                <strong class="legend-val">{{ todoCount }}</strong>
              </div>
              <div class="legend-item">
                <span class="dot orange" />
                <span class="legend-name">逾期预警</span>
                <strong class="legend-val">{{ stats.overdueTaskNum ?? 0 }}</strong>
              </div>
            </div>
          </div>
        </div>

        <!-- Quick Workbench Tiles -->
        <div class="bento-panel">
          <div class="panel-head">
            <h3>快捷工作台</h3>
          </div>
          <div class="shortcut-grid">
            <button
              v-for="s in shortcuts"
              :key="s.title"
              type="button"
              class="shortcut-tile"
              @click="goTo(s.to)"
            >
              <span class="tile-icon" :data-tone="s.tone">
                <el-icon :size="17"><component :is="s.icon" /></el-icon>
              </span>
              <span class="tile-text">
                <span class="tile-title">{{ s.title }}</span>
                <span class="tile-sub">{{ s.sub }}</span>
              </span>
            </button>
          </div>
        </div>

        <!-- Identity Profile Card -->
        <div class="bento-panel profile-panel">
          <div class="profile-row">
            <el-avatar :size="46" :src="avatarSrc" class="profile-avatar" @error="onAvatarError">
              <img :src="defaultAvatar" alt="avatar" />
            </el-avatar>
            <div class="profile-info">
              <div class="profile-name">{{ greetName }}</div>
              <div class="profile-roles">
                <el-tag
                  v-for="role in displayRoles"
                  :key="role"
                  size="small"
                  effect="plain"
                  round
                >
                  {{ role }}
                </el-tag>
              </div>
            </div>
            <div class="perm-pill">
              <span class="perm-num">{{ userStore.permissions.length }}</span>
              <span class="perm-txt">项权限</span>
            </div>
          </div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import request from '@/utils/request'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import ApprovalTag from '@/components/workflow/ApprovalTag.vue'
import defaultAvatar from '@/assets/default-avatar.jpg'

const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()

const stats = ref({
  projectNum: 0,
  taskNum: 0,
  todayTaskNum: 0,
  overdueTaskNum: 0,
})

const taskTab = ref(1)
const tasksLoading = ref(false)
const projectsLoading = ref(false)
const recentTasks = ref([])
const recentProjects = ref([])
const todoCount = ref(0)
const avatarFailed = ref(false)

const greetName = computed(() => userStore.nickName || userStore.name || '同学')

const greetingText = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const todayText = computed(() => {
  const now = new Date()
  const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
  return `${now.getFullYear()}年${now.getMonth() + 1}月${now.getDate()}日 · ${weekdays[now.getDay()]}`
})

const avatarSrc = computed(() => {
  if (avatarFailed.value) return defaultAvatar
  const a = userStore.avatar
  if (!a) return defaultAvatar
  if (a.startsWith('http://') || a.startsWith('https://') || a.startsWith('data:')) {
    return a
  }
  const base = import.meta.env.VITE_APP_BASE_API || ''
  return a.startsWith('/profile') ? `${base}${a}` : a
})

function onAvatarError() {
  avatarFailed.value = true
  return true
}

const displayRoles = computed(() => (userStore.roles.length ? userStore.roles : ['成员']))

/** 从动态侧栏菜单中按 component 或 path 解析真实路由，避免硬编码路径失配 */
function findMenuRoute(keywords, fallback) {
  const stack = (permissionStore.sidebarRouters || []).map((r) => ({
    ...r,
    _fullPath: String(r?.path || '').startsWith('/') ? String(r.path) : `/${String(r?.path || '')}`,
  }))
  while (stack.length) {
    const item = stack.shift()
    const full = item._fullPath.replace(/\/+/g, '/')
    const comp = String(item?.component || '')
    if (keywords.some((k) => comp === k || comp.includes(k) || full.endsWith(k))) {
      return full
    }
    if (Array.isArray(item?.children)) {
      for (const child of item.children) {
        const base = full.replace(/\/$/, '')
        const seg = String(child?.path || '').replace(/^\//, '')
        stack.push({
          ...child,
          _fullPath: seg ? `${base}/${seg}` : base,
        })
      }
    }
  }
  return fallback
}

const projectListRoute = computed(() =>
  findMenuRoute(['pmhub-project/my-project', '/my-project'], '/pmhub-project/my-project'),
)
const myTaskRoute = computed(() =>
  findMenuRoute(['pmhub-project/my-task', '/my-task'], '/pmhub-project/my-task'),
)
const todoRoute = computed(() =>
  findMenuRoute(['workflow/work/todo', '/work/todo'], '/work/todo'),
)
const serverRoute = computed(() =>
  findMenuRoute(['monitor/server/index', '/monitor/server'], '/monitor/server'),
)

const normalTaskCount = computed(() => {
  const total = Number(stats.value.taskNum ?? 0)
  const overdue = Number(stats.value.overdueTaskNum ?? 0)
  return Math.max(0, total - overdue)
})

const healthRate = computed(() => {
  const total = Number(stats.value.taskNum ?? 0)
  const overdue = Number(stats.value.overdueTaskNum ?? 0)
  if (total <= 0) return 100
  return Math.max(0, Math.min(100, Math.round(((total - overdue) / total) * 100)))
})

const ringCircumference = 2 * Math.PI * 46
const ringOffset = computed(() => ringCircumference * (1 - healthRate.value / 100))

const cards = computed(() => {
  const proj = Number(stats.value.projectNum ?? 0)
  const total = Number(stats.value.taskNum ?? 0)
  const today = Number(stats.value.todayTaskNum ?? 0)
  const overdue = Number(stats.value.overdueTaskNum ?? 0)
  const todayPct = total > 0 ? Math.min(100, Math.max(12, Math.round((today / total) * 100))) : 16
  const overduePct = total > 0 ? Math.min(100, overdue > 0 ? Math.max(14, Math.round((overdue / total) * 100)) : 6) : 6
  return [
    {
      key: 'project',
      label: '参与项目',
      value: proj,
      badge: proj > 0 ? '活跃中' : '待启动',
      progress: proj > 0 ? Math.min(100, 35 + proj * 12) : 12,
      icon: 'Folder',
      tone: 'blue',
      to: projectListRoute.value,
    },
    {
      key: 'task',
      label: '任务总数',
      value: total,
      badge: `健康 ${healthRate.value}%`,
      progress: healthRate.value,
      icon: 'List',
      tone: 'indigo',
      to: { path: myTaskRoute.value, query: { type: '0', scope: 'all' } },
    },
    {
      key: 'today',
      label: '今日任务',
      value: today,
      badge: '今日聚焦',
      progress: todayPct,
      icon: 'Calendar',
      tone: 'green',
      to: { path: myTaskRoute.value, query: { type: '0', scope: 'today' } },
    },
    {
      key: 'overdue',
      label: '逾期任务',
      value: overdue,
      badge: overdue > 0 ? '需关注' : '零逾期',
      progress: overduePct,
      icon: 'Warning',
      tone: overdue > 0 ? 'red' : 'orange',
      to: { path: myTaskRoute.value, query: { type: '0', scope: 'overdue' } },
    },
  ]
})

const shortcuts = computed(() => [
  { title: '项目管理', sub: '进度与成员', icon: 'FolderOpened', tone: 'blue', to: projectListRoute.value },
  { title: '任务清单', sub: '排期与跟进', icon: 'Checked', tone: 'indigo', to: myTaskRoute.value },
  { title: '待办审批', sub: todoCount.value > 0 ? `${todoCount.value} 条待办` : '流程流转', icon: 'Stamp', tone: 'green', to: todoRoute.value },
  { title: '公共网盘', sub: '文件与分享', icon: 'Files', tone: 'orange', to: '/public/file' },
  { title: '文档记录', sub: '知识沉淀', icon: 'Document', tone: 'purple', to: '/document/data' },
  { title: '服务监控', sub: 'JVM 与缓存', icon: 'Monitor', tone: 'teal', to: serverRoute.value },
])

function goTo(path) {
  if (!path) return
  router.push(path)
}

function openProjectTasks(projectId) {
  if (projectId) {
    router.push({ path: '/project/task', query: { projectId } })
  } else {
    router.push(myTaskRoute.value)
  }
}

function formatShortDate(val) {
  if (!val) return ''
  return String(val).slice(0, 10)
}

function priorityTone(name) {
  const s = String(name || '')
  if (s.includes('紧') || s.includes('高')) return 'high'
  if (s.includes('中')) return 'mid'
  return 'low'
}

function priorityTagType(name) {
  const s = String(name || '')
  if (s.includes('紧') || s.includes('高')) return 'danger'
  if (s.includes('中')) return 'warning'
  return 'info'
}

async function loadStats() {
  try {
    const { data: res } = await request.get('/project/statistics', { silent: true })
    Object.assign(stats.value, res.data || {})
  } catch {
    /* 无权限时保持默认值，不打断首页 */
  }
}

async function loadRecentTasks(type = taskTab.value) {
  tasksLoading.value = true
  try {
    const { data: res } = await request.post(
      '/project/task/queryMyTaskList',
      { type, pageNum: 1, pageSize: 5 },
      { silent: true },
    )
    recentTasks.value = res.data?.records || []
  } catch {
    recentTasks.value = []
  } finally {
    tasksLoading.value = false
  }
}

async function loadRecentProjects() {
  projectsLoading.value = true
  try {
    const { data: res } = await request.post(
      '/project/list',
      { pageNum: 1, pageSize: 4, type: 'my' },
      { silent: true },
    )
    recentProjects.value = res.data?.records || []
  } catch {
    recentProjects.value = []
  } finally {
    projectsLoading.value = false
  }
}

async function loadTodoCount() {
  try {
    const { data: res } = await request.get('/workflow/process/todoList', { silent: true })
    const d = res.data
    if (Array.isArray(d)) todoCount.value = d.length
    else if (Array.isArray(d?.records)) todoCount.value = d.total ?? d.records.length
    else todoCount.value = 0
  } catch {
    todoCount.value = 0
  }
}

function switchTaskTab(type) {
  if (taskTab.value === type) return
  taskTab.value = type
  loadRecentTasks(type)
}

onMounted(() => {
  Promise.allSettled([loadStats(), loadRecentTasks(1), loadRecentProjects(), loadTodoCount()])
})
</script>

<style scoped lang="scss">
.home {
  max-width: 1240px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

/* Hero Banner */
.hero-card {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 26px 28px;
  border-radius: var(--tf-radius-lg);
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  box-shadow: var(--tf-shadow-sm);
}

.hero-ambient {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background:
    radial-gradient(640px 260px at 88% -20%, color-mix(in srgb, var(--tf-primary) 16%, transparent), transparent 65%),
    radial-gradient(420px 220px at 8% 120%, color-mix(in srgb, var(--tf-success) 10%, transparent), transparent 65%);
}

.hero-left,
.hero-actions {
  position: relative;
  z-index: 1;
}

.hero-kicker {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.04em;
  color: var(--tf-text-muted);
  margin-bottom: 10px;
}

.live-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: var(--tf-success);
  box-shadow: 0 0 0 4px color-mix(in srgb, var(--tf-success) 20%, transparent);
}

.hero-left h2 {
  margin: 0 0 6px;
  font-size: 30px;
  font-weight: 700;
  letter-spacing: -0.03em;
  color: var(--tf-text-primary);
}

.hero-sub {
  margin: 0;
  font-size: 14px;
  color: var(--tf-text-secondary);
}

.hero-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.hero-btn {
  height: 40px;
  padding: 0 18px;
  font-weight: 500;

  &.ghost {
    background: var(--tf-bg-subtle);
    border-color: var(--tf-border);
    color: var(--tf-text-primary);

    &:hover {
      background: var(--tf-primary-soft);
      border-color: transparent;
      color: var(--tf-primary);
    }
  }
}

.pill-count {
  margin-left: 6px;
  min-width: 18px;
  height: 18px;
  padding: 0 6px;
  border-radius: 999px;
  background: var(--tf-primary);
  color: var(--tf-on-primary);
  font-size: 11px;
  font-weight: 600;
  display: inline-grid;
  place-items: center;
}

/* KPI Cards */
.kpi-card {
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  border-radius: var(--tf-radius-md);
  box-shadow: var(--tf-shadow-sm);
  padding: 18px 18px 16px;
  margin-bottom: 16px;
  cursor: pointer;
  transition: transform 0.22s var(--tf-ease), box-shadow 0.22s var(--tf-ease), border-color 0.22s var(--tf-ease);

  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--tf-shadow-md);
    border-color: color-mix(in srgb, var(--tf-primary) 28%, var(--tf-border));
  }
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.kpi-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  color: var(--tf-primary);
  background: var(--tf-primary-soft);
}

.kpi-badge {
  font-size: 11px;
  font-weight: 600;
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--tf-bg-subtle);
  color: var(--tf-text-secondary);
}

.kpi-value {
  font-size: 32px;
  font-weight: 700;
  letter-spacing: -0.03em;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
  color: var(--tf-text-primary);
}

.kpi-label {
  margin-top: 4px;
  font-size: 13px;
  color: var(--tf-text-secondary);
}

.kpi-bar {
  margin-top: 14px;
  height: 4px;
  border-radius: 999px;
  background: var(--tf-bg-subtle);
  overflow: hidden;
}

.kpi-bar-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: var(--tf-primary);
  transition: width 0.5s var(--tf-ease);
}

.kpi-card[data-tone='indigo'] {
  .kpi-icon {
    color: #5856d6;
    background: color-mix(in srgb, #5856d6 14%, transparent);
  }
  .kpi-bar-fill {
    background: #5856d6;
  }
}

.kpi-card[data-tone='green'] {
  .kpi-icon {
    color: var(--tf-success);
    background: color-mix(in srgb, var(--tf-success) 15%, transparent);
  }
  .kpi-bar-fill {
    background: var(--tf-success);
  }
}

.kpi-card[data-tone='orange'] {
  .kpi-icon {
    color: var(--tf-warning);
    background: color-mix(in srgb, var(--tf-warning) 15%, transparent);
  }
  .kpi-bar-fill {
    background: var(--tf-warning);
  }
}

.kpi-card[data-tone='red'] {
  .kpi-icon {
    color: var(--tf-danger);
    background: color-mix(in srgb, var(--tf-danger) 15%, transparent);
  }
  .kpi-badge {
    color: var(--tf-danger);
    background: color-mix(in srgb, var(--tf-danger) 12%, transparent);
  }
  .kpi-bar-fill {
    background: var(--tf-danger);
  }
}

/* Bento Panels */
.bento-panel {
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  border-radius: var(--tf-radius-md);
  box-shadow: var(--tf-shadow-sm);
  padding: 20px;
  margin-bottom: 16px;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;

  h3 {
    margin: 0;
    font-size: 15px;
    font-weight: 600;
    letter-spacing: -0.01em;
    color: var(--tf-text-primary);
  }
}

.panel-title-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.panel-count {
  font-size: 12px;
  color: var(--tf-text-muted);
}

.ml-4 {
  margin-left: 4px;
}

/* Apple Segmented Control */
.segmented {
  display: inline-flex;
  padding: 2px;
  border-radius: 999px;
  background: var(--tf-bg-subtle);
  border: 1px solid var(--tf-border-subtle);
}

.seg-btn {
  border: none;
  background: transparent;
  color: var(--tf-text-secondary);
  font-size: 12px;
  font-weight: 500;
  padding: 4px 12px;
  border-radius: 999px;
  cursor: pointer;
  transition: background-color 0.2s var(--tf-ease), color 0.2s var(--tf-ease), box-shadow 0.2s var(--tf-ease);

  &.active {
    background: var(--tf-bg-surface);
    color: var(--tf-text-primary);
    box-shadow: var(--tf-shadow-xs);
  }
}

/* Task Rows */
.task-list {
  min-height: 120px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.task-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 12px;
  border-radius: 10px;
  border: 1px solid transparent;
  background: var(--tf-bg-subtle);
  cursor: pointer;
  transition: background-color 0.2s var(--tf-ease), border-color 0.2s var(--tf-ease), transform 0.15s var(--tf-ease);

  &:hover {
    background: var(--tf-primary-soft);
    border-color: color-mix(in srgb, var(--tf-primary) 24%, transparent);
    .row-arrow {
      color: var(--tf-primary);
      transform: translateX(2px);
    }
  }
}

.priority-dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  flex-shrink: 0;
  background: var(--tf-primary);

  &[data-priority='high'] {
    background: var(--tf-danger);
  }
  &[data-priority='mid'] {
    background: var(--tf-warning);
  }
}

.task-main {
  flex: 1;
  min-width: 0;
}

.task-name {
  font-size: 14px;
  font-weight: 500;
  color: var(--tf-text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 3px;
  font-size: 12px;
  color: var(--tf-text-muted);
}

.meta-chip {
  max-width: 180px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.row-arrow {
  color: var(--tf-text-muted);
  font-size: 13px;
  transition: transform 0.2s var(--tf-ease), color 0.2s var(--tf-ease);
}

/* Project Sub-cards */
.project-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  min-height: 110px;
}

.project-card {
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 14px;
  padding: 14px;
  border-radius: 12px;
  border: 1px solid var(--tf-border);
  background: var(--tf-bg-subtle);
  cursor: pointer;
  transition: border-color 0.2s var(--tf-ease), background-color 0.2s var(--tf-ease), transform 0.2s var(--tf-ease);

  &:hover {
    transform: translateY(-1px);
    border-color: color-mix(in srgb, var(--tf-primary) 30%, var(--tf-border));
    background: var(--tf-bg-surface);
    .foot-link {
      color: var(--tf-primary);
    }
  }
}

.project-card-top {
  display: flex;
  align-items: center;
  gap: 10px;
}

.project-avatar {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  font-weight: 700;
  font-size: 14px;
  color: var(--tf-on-primary);
  background: linear-gradient(145deg, var(--tf-primary), var(--tf-primary-hover));
  flex-shrink: 0;
}

.project-info {
  flex: 1;
  min-width: 0;
}

.project-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--tf-text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.project-owner {
  font-size: 12px;
  color: var(--tf-text-muted);
  margin-top: 2px;
}

.project-card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
}

.stage-pill {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  color: var(--tf-text-secondary);
}

.foot-link {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: var(--tf-text-secondary);
  font-weight: 500;
  transition: color 0.2s var(--tf-ease);
}

/* Health Ring Card */
.health-status {
  font-size: 12px;
  font-weight: 600;
  padding: 3px 10px;
  border-radius: 999px;
  color: var(--tf-warning);
  background: color-mix(in srgb, var(--tf-warning) 14%, transparent);

  &[data-healthy='true'] {
    color: var(--tf-success);
    background: color-mix(in srgb, var(--tf-success) 14%, transparent);
  }
}

.ring-layout {
  display: flex;
  align-items: center;
  gap: 20px;
}

.ring-wrap {
  position: relative;
  width: 118px;
  height: 118px;
  flex-shrink: 0;
}

.ring-svg {
  width: 100%;
  height: 100%;
  transform: rotate(-90deg);
}

.ring-track {
  fill: none;
  stroke: var(--tf-bg-subtle);
  stroke-width: 10;
}

.ring-progress {
  fill: none;
  stroke: var(--tf-primary);
  stroke-width: 10;
  stroke-linecap: round;
  transition: stroke-dashoffset 0.7s var(--tf-ease);
}

.ring-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
}

.ring-pct {
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
  color: var(--tf-text-primary);
  line-height: 1.1;

  span {
    font-size: 12px;
    font-weight: 600;
    color: var(--tf-text-muted);
    margin-left: 1px;
  }
}

.ring-caption {
  margin-top: 2px;
  font-size: 11px;
  color: var(--tf-text-muted);
}

.ring-legend {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  flex-shrink: 0;

  &.blue { background: var(--tf-primary); }
  &.green { background: var(--tf-success); }
  &.purple { background: #5856d6; }
  &.orange { background: var(--tf-warning); }
}

.legend-name {
  flex: 1;
  color: var(--tf-text-secondary);
}

.legend-val {
  font-variant-numeric: tabular-nums;
  color: var(--tf-text-primary);
}

/* Shortcut Tiles */
.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.shortcut-tile {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 12px;
  border: 1px solid var(--tf-border);
  background: var(--tf-bg-subtle);
  cursor: pointer;
  text-align: left;
  transition: background-color 0.2s var(--tf-ease), border-color 0.2s var(--tf-ease), transform 0.15s var(--tf-ease);

  &:hover {
    transform: translateY(-1px);
    background: var(--tf-primary-soft);
    border-color: color-mix(in srgb, var(--tf-primary) 26%, transparent);
  }
}

.tile-icon {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  color: var(--tf-primary);
  background: var(--tf-primary-soft);

  &[data-tone='indigo'] {
    color: #5856d6;
    background: color-mix(in srgb, #5856d6 15%, transparent);
  }
  &[data-tone='green'] {
    color: var(--tf-success);
    background: color-mix(in srgb, var(--tf-success) 15%, transparent);
  }
  &[data-tone='orange'] {
    color: var(--tf-warning);
    background: color-mix(in srgb, var(--tf-warning) 15%, transparent);
  }
  &[data-tone='purple'] {
    color: #af52de;
    background: color-mix(in srgb, #af52de 15%, transparent);
  }
  &[data-tone='teal'] {
    color: #30b0c7;
    background: color-mix(in srgb, #30b0c7 15%, transparent);
  }
}

.tile-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.tile-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--tf-text-primary);
}

.tile-sub {
  font-size: 11px;
  color: var(--tf-text-muted);
  margin-top: 1px;
}

/* Profile Identity Card */
.profile-panel {
  padding: 16px 18px;
}

.profile-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.profile-avatar {
  flex-shrink: 0;
  border: 1px solid var(--tf-border);
  box-shadow: var(--tf-shadow-xs);
}

.profile-info {
  flex: 1;
  min-width: 0;
}

.profile-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--tf-text-primary);
  margin-bottom: 5px;
}

.profile-roles {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.perm-pill {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  padding-left: 12px;
  border-left: 1px solid var(--tf-border);
}

.perm-num {
  font-size: 18px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
  color: var(--tf-primary);
  line-height: 1.1;
}

.perm-txt {
  font-size: 11px;
  color: var(--tf-text-muted);
  margin-top: 2px;
}

/* Empty State */
.empty-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  padding: 28px 16px;
  border-radius: 12px;
  background: var(--tf-bg-subtle);
  color: var(--tf-text-secondary);
}

.span-all {
  grid-column: 1 / -1;
}

.empty-ico {
  color: var(--tf-text-muted);
  margin-bottom: 8px;
}

.empty-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--tf-text-primary);
}

.empty-sub {
  margin-top: 4px;
  font-size: 12px;
  color: var(--tf-text-muted);
}

@media (max-width: 900px) {
  .hero-card {
    flex-direction: column;
    align-items: flex-start;
  }

  .project-grid {
    grid-template-columns: 1fr;
  }
}
</style>
