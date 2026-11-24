<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="流程名">
        <el-input v-model="query.processName" clearable placeholder="模糊查询" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="processName" label="流程名称" min-width="140" />
      <el-table-column prop="processKey" label="标识" min-width="140" show-overflow-tooltip />
      <el-table-column prop="version" label="版本" width="80" />
      <el-table-column prop="category" label="分类" width="100" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.suspended ? 'warning' : 'success'" size="small">
            {{ row.suspended ? '已挂起' : '激活' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="runningCount" label="运行中" width="90" />
      <el-table-column prop="formNames" label="表单快照" min-width="120" show-overflow-tooltip />
      <el-table-column prop="deploymentTime" label="部署时间" width="170" />
      <el-table-column label="操作" width="260" fixed="right">
        <template #default="{ row }">
          <el-button
            v-hasPermi="'workflow:deploy:state'"
            link
            :type="row.suspended ? 'success' : 'warning'"
            @click="handleState(row)"
          >{{ row.suspended ? '激活' : '挂起' }}</el-button>
          <el-button v-hasPermi="'workflow:deploy:query'" link @click="viewXml(row)">XML</el-button>
          <el-button v-hasPermi="'workflow:deploy:remove'" link type="danger" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="xmlVisible" title="BPMN XML" width="860px" destroy-on-close>
      <el-input :model-value="xmlContent" type="textarea" :rows="20" readonly class="mono" />
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { changeDeployState, delDeploy, getDeployBpmnXml, listDeploy } from '@/api/workflow/deploy'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const xmlVisible = ref(false)
const xmlContent = ref('')

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  processName: '',
})

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.processName = ''
  handleQuery()
}

async function getList() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.processName) params.processName = query.processName
    const { data: res } = await listDeploy(params)
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function handleState(row) {
  const next = row.suspended ? 'active' : 'suspended'
  const tip = row.suspended ? '激活后可再次发起该定义' : '挂起后业务侧不能再启该定义'
  await ElMessageBox.confirm(`${tip}，确认继续？`, '提示', { type: 'warning' })
  await changeDeployState(row.definitionId, next)
  ElMessage.success(row.suspended ? '已激活' : '已挂起')
  await getList()
}

async function viewXml(row) {
  const { data: res } = await getDeployBpmnXml(row.definitionId)
  xmlContent.value = res.data || ''
  xmlVisible.value = true
}

async function handleDelete(row) {
  await ElMessageBox.confirm(
    `确认删除部署「${row.processName}」v${row.version}？有运行实例时会失败。`,
    '提示',
    { type: 'warning' },
  )
  await delDeploy(row.deploymentId)
  ElMessage.success('已删除')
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
.mono :deep(textarea) {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
}
</style>
