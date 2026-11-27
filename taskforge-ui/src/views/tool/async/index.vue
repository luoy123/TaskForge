<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="状态">
        <el-select v-model="query.status" clearable placeholder="全部" style="width: 140px">
          <el-option label="PENDING" :value="0" />
          <el-option label="SENT" :value="1" />
          <el-option label="DONE" :value="2" />
          <el-option label="FAILED" :value="3" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="id" label="ID" min-width="220" show-overflow-tooltip />
      <el-table-column label="Topic" min-width="140" show-overflow-tooltip>
        <template #default="{ row }">
          {{ topicLabel(row.topic) }}
        </template>
      </el-table-column>
      <el-table-column label="Tag" width="130">
        <template #default="{ row }">
          {{ tagLabel(row.tag) }}
        </template>
      </el-table-column>
      <el-table-column label="Body" min-width="180">
        <template #default="{ row }">
          <el-button link type="primary" @click="openBody(row)">{{ bodyPreview(row.body) }}</el-button>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">
            {{ statusLabel(row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="retryCount" label="重试" width="70" />
      <el-table-column prop="errorMsg" label="错误信息" min-width="160" show-overflow-tooltip />
      <el-table-column prop="mqMsgId" label="MQ MsgId" min-width="160" show-overflow-tooltip />
      <el-table-column prop="createdTime" label="创建时间" width="170" />
      <el-table-column prop="updatedTime" label="更新时间" width="170" />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="row.status === 3"
            v-hasPermi="'tool:async:retry'"
            link
            type="warning"
            @click="handleRetry(row)"
          >重放</el-button>
          <span v-else class="muted">—</span>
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

    <el-dialog v-model="bodyVisible" title="消息 Body" width="640px" destroy-on-close>
      <pre class="pre">{{ bodyFull }}</pre>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listAsync, retryAsync } from '@/api/tool/async'

const STATUS_MAP = {
  0: 'PENDING',
  1: 'SENT',
  2: 'DONE',
  3: 'FAILED',
}

const TOPIC_MAP = {
  TF_SITE_MESSAGE: '站内消息 Topic',
}

const TAG_MAP = {
  site_message: '站内消息',
}

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const bodyVisible = ref(false)
const bodyFull = ref('')

/** 默认筛 FAILED，运维优先看失败 */
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  status: 3,
})

function statusLabel(s) {
  return STATUS_MAP[s] ?? s
}

function statusTagType(s) {
  if (s === 2) return 'success'
  if (s === 3) return 'danger'
  if (s === 1) return 'warning'
  return 'info'
}

function topicLabel(topic) {
  return TOPIC_MAP[topic] || topic || '—'
}

function tagLabel(tag) {
  return TAG_MAP[tag] || tag || '—'
}

function bodyPreview(body) {
  if (!body) return '—'
  const text = String(body).replace(/\s+/g, ' ')
  return text.length > 40 ? `${text.slice(0, 40)}…` : text
}

function openBody(row) {
  const raw = row.body || ''
  try {
    bodyFull.value = JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    bodyFull.value = raw || '—'
  }
  bodyVisible.value = true
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.status = 3
  handleQuery()
}

async function getList() {
  loading.value = true
  try {
    const params = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    }
    if (query.status !== '' && query.status != null) {
      params.status = query.status
    }
    const { data: res } = await listAsync(params)
    tableData.value = res.data?.records || []
    total.value = Number(res.data?.total) || 0
  } finally {
    loading.value = false
  }
}

async function handleRetry(row) {
  await ElMessageBox.confirm(
    '确认将该失败消息重新入队并触发投递？成功后不会立刻进收件箱，需等 MQ 消费。',
    '重放确认',
    { type: 'warning' },
  )
  await retryAsync(row.id)
  ElMessage.success('已重新入队并触发投递')
  await getList()
}

onMounted(() => {
  getList()
})
</script>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.pager {
  display: flex;
  justify-content: flex-end;
}
.pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
  font-size: 12px;
  max-height: 420px;
  overflow: auto;
}
.muted {
  color: var(--el-text-color-placeholder);
}
</style>
