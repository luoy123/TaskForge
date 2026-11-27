<template>
  <div class="home page">
    <header class="hero">
      <p class="eyebrow">Overview</p>
      <h2>你好，{{ greetName }}</h2>
      <p class="sub">项目与任务概览 · 今日也保持专注</p>
    </header>

    <el-row :gutter="16" class="stats">
      <el-col :xs="12" :sm="6" v-for="item in cards" :key="item.key">
        <div class="stat-card" :data-tone="item.tone">
          <div class="stat-icon">
            <el-icon :size="18"><component :is="item.icon" /></el-icon>
          </div>
          <div class="stat-label">{{ item.label }}</div>
          <div class="stat-value">{{ item.value }}</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="lower">
      <el-col :xs="24" :md="14">
        <div class="panel shortcuts">
          <h3>常用入口</h3>
          <div class="shortcut-grid">
            <router-link class="shortcut" to="/project/task">我的任务</router-link>
            <router-link class="shortcut" to="/workflow/todo">待办审批</router-link>
            <router-link class="shortcut" to="/public/file">公共网盘</router-link>
            <router-link class="shortcut" to="/monitor/server">服务监控</router-link>
          </div>
        </div>
      </el-col>
      <el-col :xs="24" :md="10">
        <div class="panel meta-panel">
          <h3>账号信息</h3>
          <el-descriptions :column="1" border>
            <el-descriptions-item label="角色">
              {{ userStore.roles.join(', ') || '—' }}
            </el-descriptions-item>
            <el-descriptions-item label="权限数">
              {{ userStore.permissions.length }}
            </el-descriptions-item>
          </el-descriptions>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useUserStore } from '@/stores/user'
import { projectStatistics } from '@/api/project/project'

const userStore = useUserStore()
const stats = ref({
  projectNum: 0,
  taskNum: 0,
  todayTaskNum: 0,
  overdueTaskNum: 0,
})

const greetName = computed(() => userStore.nickName || userStore.name || '同学')

const cards = computed(() => [
  { key: 'project', label: '参与项目', value: stats.value.projectNum ?? 0, icon: 'Folder', tone: 'blue' },
  { key: 'task', label: '任务总数', value: stats.value.taskNum ?? 0, icon: 'List', tone: 'purple' },
  { key: 'today', label: '今日任务', value: stats.value.todayTaskNum ?? 0, icon: 'Calendar', tone: 'green' },
  { key: 'overdue', label: '逾期任务', value: stats.value.overdueTaskNum ?? 0, icon: 'Warning', tone: 'orange' },
])

/** 【学员填写 F04-8】projectStatistics() → 四个数字 */
async function loadStats() {
  try {
    const { data: res } = await projectStatistics()
    Object.assign(stats.value, res.data || {})
  } catch {
    /* 无权限时保持 0，不打断首页 */
  }
}

onMounted(() => {
  loadStats()
})
</script>

<style scoped lang="scss">
.home {
  max-width: 1120px;
}

.hero {
  margin-bottom: 24px;

  .eyebrow {
    margin: 0 0 6px;
    font-size: 12px;
    font-weight: 600;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--tf-text-muted);
  }

  h2 {
    margin: 0 0 6px;
    font-size: 34px;
    font-weight: 700;
    letter-spacing: -0.03em;
    color: var(--tf-text-primary);
  }

  .sub {
    margin: 0;
    color: var(--tf-text-secondary);
    font-size: 15px;
  }
}

.stats {
  margin-bottom: 8px;
}

.stat-card {
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  border-radius: var(--tf-radius-md);
  box-shadow: var(--tf-shadow-sm);
  padding: 18px 18px 16px;
  margin-bottom: 16px;
  transition: transform 0.2s var(--tf-ease), box-shadow 0.2s var(--tf-ease);

  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--tf-shadow-md);
  }
}

.stat-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: grid;
  place-items: center;
  margin-bottom: 14px;
  color: var(--tf-primary);
  background: var(--tf-primary-soft);
}

.stat-card[data-tone='green'] .stat-icon {
  color: var(--tf-success);
  background: color-mix(in srgb, var(--tf-success) 16%, transparent);
}

.stat-card[data-tone='orange'] .stat-icon {
  color: var(--tf-warning);
  background: color-mix(in srgb, var(--tf-warning) 16%, transparent);
}

.stat-card[data-tone='purple'] .stat-icon {
  color: var(--tf-primary);
  background: var(--tf-primary-soft);
}

.stat-label {
  font-size: 13px;
  color: var(--tf-text-secondary);
}

.stat-value {
  margin-top: 6px;
  font-size: 32px;
  font-weight: 700;
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
  color: var(--tf-text-primary);
}

.panel {
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  border-radius: var(--tf-radius-md);
  box-shadow: var(--tf-shadow-sm);
  padding: 18px 20px 20px;
  margin-bottom: 16px;

  h3 {
    margin: 0 0 14px;
    font-size: 15px;
    font-weight: 600;
    letter-spacing: -0.01em;
    color: var(--tf-text-primary);
  }
}

.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.shortcut {
  display: flex;
  align-items: center;
  min-height: 48px;
  padding: 0 14px;
  border-radius: var(--tf-radius-sm);
  border: 1px solid var(--tf-border);
  background: var(--tf-bg-subtle);
  color: var(--tf-text-primary);
  font-weight: 500;
  transition: background-color 0.2s var(--tf-ease), border-color 0.2s var(--tf-ease),
    color 0.2s var(--tf-ease);

  &:hover {
    background: var(--tf-primary-soft);
    border-color: transparent;
    color: var(--tf-primary);
  }
}
</style>
