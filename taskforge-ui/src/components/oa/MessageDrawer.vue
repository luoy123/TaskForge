<template>
  <el-drawer v-model="visible" title="站内消息" size="400px" destroy-on-close @open="loadList">
    <div class="toolbar">
      <el-button link type="primary" :disabled="!unreadIds.length" @click="markAllRead">
        全部已读
      </el-button>
      <el-button link @click="loadList">刷新</el-button>
    </div>

    <el-skeleton v-if="loading" :rows="6" animated />
    <el-empty v-else-if="!list.length" description="暂无消息" />
    <div v-else class="list">
      <div
        v-for="item in list"
        :key="item.id"
        class="item"
        :class="{ unread: item.readFlag === 0 }"
        @click="onClickItem(item)"
      >
        <div class="title-row">
          <span class="dot" v-if="item.readFlag === 0" />
          <span class="title">{{ item.title || '(无标题)' }}</span>
          <el-tag size="small" type="info">{{ bizLabel(item.bizType) }}</el-tag>
        </div>
        <div class="content">{{ item.content || '' }}</div>
        <div class="meta">{{ item.createdTime || '' }}</div>
      </div>
    </div>
  </el-drawer>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listMyMessage, markMessageRead } from '@/api/oa/message'
import { getTaskDetail } from '@/api/project/task'
import { usePermissionStore } from '@/stores/permission'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
})
const emit = defineEmits(['update:modelValue', 'changed'])

const router = useRouter()
const permissionStore = usePermissionStore()
const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v),
})

const loading = ref(false)
const list = ref([])

const unreadIds = computed(() =>
  (list.value || []).filter((m) => m.readFlag === 0).map((m) => m.id),
)

watch(
  () => props.modelValue,
  (open) => {
    if (open) loadList()
  },
)

function bizLabel(type) {
  const map = {
    task_assign: '指派',
    task_overdue: '逾期',
    approve_pass: '审批通过',
    approve_reject: '审批驳回',
    approve_todo: '待办审批',
  }
  return map[type] || type || '消息'
}

async function loadList() {
  loading.value = true
  try {
    const { data: res } = await listMyMessage()
    list.value = res.data || []
    emit('changed', list.value)
  } catch {
    list.value = []
  } finally {
    loading.value = false
  }
}

async function markRead(ids) {
  if (!ids?.length) return
  await markMessageRead(ids)
  await loadList()
}

async function markAllRead() {
  await markRead(unreadIds.value)
  ElMessage.success('已全部标为已读')
}

async function onClickItem(item) {
  if (item.readFlag === 0) {
    try {
      await markRead([item.id])
    } catch {
      // 已读失败仍尝试跳转
    }
  }
  await navigateByMessage(item)
}

async function navigateByMessage(item) {
  const type = item.bizType
  const bizId = item.bizId
  try {
    if (type === 'task_assign' || type === 'task_overdue') {
      if (!bizId) {
        ElMessage.info('无关联任务，仅打开消息')
        return
      }
      const { data: res } = await getTaskDetail({ taskId: bizId })
      const projectId = res.data?.projectId
      if (!projectId) {
        ElMessage.warning('任务不存在或已删除')
        return
      }
      visible.value = false
      await router.push({ path: '/project/task', query: { projectId } })
      return
    }
    if (type === 'approve_todo') {
      visible.value = false
      await router.push(resolveWorkflowPath(['todo']))
      return
    }
    if (type === 'approve_pass' || type === 'approve_reject') {
      visible.value = false
      await router.push(resolveWorkflowPath(['own', 'finished']))
      return
    }
    ElMessage.info('暂无跳转规则')
  } catch (e) {
    ElMessage.warning(e?.message || '跳转失败，请从菜单进入对应页面')
  }
}

/**
 * 优先从侧栏动态菜单里找 path 含关键词的路由，再回退常见候选。
 * @param {string[]} keywords 如 ['todo'] / ['finished']
 */
function resolveWorkflowPath(keywords) {
  const fromMenu = findMenuPathByKeywords(permissionStore.sidebarRouters || [], keywords)
  if (fromMenu) return fromMenu

  const candidates = []
  for (const kw of keywords) {
    candidates.push(`/workflow/work/${kw}`, `/workflow/${kw}`, `/work/${kw}`)
  }
  for (const p of candidates) {
    const r = router.resolve(p)
    const hit = r.matched?.some((m) => m.components && !String(m.path).includes('pathMatch'))
    if (hit) return p
  }
  return candidates[0] || '/workflow/work/todo'
}

function findMenuPathByKeywords(routes, keywords, parentPath = '') {
  for (const r of routes || []) {
    if (!r || r.hidden) continue
    const raw = r.path || ''
    const full = raw.startsWith('/')
      ? raw
      : `${parentPath.replace(/\/$/, '')}/${raw.replace(/^\//, '')}`
    const lower = full.toLowerCase()
    if (keywords.some((kw) => lower.includes(String(kw).toLowerCase()))) {
      return full.startsWith('/') ? full : `/${full}`
    }
    const child = findMenuPathByKeywords(r.children, keywords, full)
    if (child) return child
  }
  return null
}

defineExpose({ loadList })
</script>

<style scoped lang="scss">
.toolbar {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-bottom: 12px;
}

.list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.item {
  padding: 10px 12px;
  border-radius: var(--tf-radius-sm);
  border: 1px solid var(--tf-border);
  cursor: pointer;
  transition: background 0.15s var(--tf-ease);

  &:hover {
    background: var(--tf-bg-subtle);
  }

  &.unread {
    background: var(--tf-primary-soft);
    border-color: transparent;
  }
}

.title-row {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 4px;
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--tf-primary);
  flex-shrink: 0;
}

.title {
  flex: 1;
  font-weight: 600;
  color: var(--tf-text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.content {
  font-size: 13px;
  color: var(--tf-text-secondary);
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.meta {
  margin-top: 6px;
  font-size: 12px;
  color: var(--tf-text-muted);
}
</style>
