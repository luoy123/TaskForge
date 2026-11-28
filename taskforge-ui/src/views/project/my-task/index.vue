<template>
  <div class="page">
    <div class="head">
      <span class="title">我的任务</span>
      <el-radio-group v-model="query.scope" size="small" @change="handleScopeChange">
        <el-radio-button value="all">全部</el-radio-button>
        <el-radio-button value="today">今日任务</el-radio-button>
        <el-radio-button value="overdue">逾期任务</el-radio-button>
      </el-radio-group>
    </div>

    <el-tabs v-model="query.type" @tab-change="handleTypeChange">
      <el-tab-pane label="参与项目任务" name="0" />
      <el-tab-pane label="我执行的" name="1" />
      <el-tab-pane label="我创建的" name="3" />
    </el-tabs>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="taskName" label="任务名称" min-width="160" />
      <el-table-column prop="projectName" label="所属项目" min-width="140" />
      <el-table-column prop="nickName" label="执行人" width="110" />
      <el-table-column prop="statusName" label="状态" width="100" />
      <el-table-column prop="priorityName" label="优先级" width="90" />
      <el-table-column label="截止时间" width="170">
        <template #default="{ row }">
          <span :class="{ 'is-overdue': isOverdue(row) }">{{ row.closeTime || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="createdTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="100">
        <template #default="{ row }">
          <el-button
            v-if="row.projectId"
            link
            type="primary"
            @click="goProjectTasks(row)"
          >进项目</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.pageNum"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @size-change="getList"
        @current-change="getList"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { queryMyTaskList } from '@/api/project/task'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const tableData = ref([])
const total = ref(0)

const VALID_TYPES = new Set(['0', '1', '3'])
const VALID_SCOPES = new Set(['all', 'today', 'overdue'])

const query = reactive({
  /** '0' 参与项目任务 / '1' 我执行 / '3' 我创建 */
  type: '1',
  /** all | today | overdue */
  scope: 'all',
  pageNum: 1,
  pageSize: 10,
})

function syncFromRoute() {
  const qType = route.query.type != null ? String(route.query.type) : ''
  const qScope = route.query.scope != null ? String(route.query.scope).toLowerCase() : ''
  query.type = VALID_TYPES.has(qType) ? qType : '1'
  query.scope = VALID_SCOPES.has(qScope) ? qScope : 'all'
  query.pageNum = 1
}

function isOverdue(row) {
  if (!row?.closeTime || row.status === 2) return false
  const ts = Date.parse(String(row.closeTime).replace(' ', 'T'))
  return !Number.isNaN(ts) && ts < Date.now()
}

function handleTypeChange() {
  query.pageNum = 1
  getList()
}

function handleScopeChange() {
  query.pageNum = 1
  getList()
}

function goProjectTasks(row) {
  router.push({ path: '/project/task', query: { projectId: row.projectId } })
}

/** queryMyTaskList({ type, scope, pageNum, pageSize }) */
async function getList() {
  loading.value = true
  try {
    const { data: res } = await queryMyTaskList({
      type: Number(query.type),
      scope: query.scope,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    })
    tableData.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

watch(
  () => [route.query.type, route.query.scope],
  () => {
    syncFromRoute()
    getList()
  },
)

onMounted(() => {
  syncFromRoute()
  getList()
})
</script>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.head .title {
  font-size: 18px;
  font-weight: 600;
}
.is-overdue {
  color: var(--el-color-danger);
  font-weight: 500;
}
.pager {
  display: flex;
  justify-content: flex-end;
}
</style>
