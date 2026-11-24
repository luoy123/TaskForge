<template>
  <div class="page">
    <div class="head">
      <span class="title">待签任务</span>
      <el-button @click="getList">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="taskName" label="节点" min-width="120" />
      <el-table-column prop="procDefName" label="流程" min-width="140" />
      <el-table-column prop="businessKey" label="业务主键" min-width="160" show-overflow-tooltip />
      <el-table-column prop="procInsId" label="实例 ID" min-width="160" show-overflow-tooltip />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="100" fixed="right">
        <template #default="{ row }">
          <el-button
            v-hasPermi="'workflow:process:claim'"
            link
            type="primary"
            @click="handleClaim(row)"
          >签收</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无待签任务" />
      </template>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { claimList, claimTask } from '@/api/workflow/task'

const loading = ref(false)
const tableData = ref([])

async function getList() {
  loading.value = true
  try {
    const { data: res } = await claimList()
    tableData.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function handleClaim(row) {
  await ElMessageBox.confirm(`签收任务「${row.taskName}」？签收后会出现在待办。`, '提示', {
    type: 'warning',
  })
  await claimTask({ taskId: row.taskId })
  ElMessage.success('已签收，请到待办办理')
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
.head {
  display: flex;
  align-items: center;
  gap: 12px;
}
.title {
  font-size: 18px;
  font-weight: 600;
}
</style>
