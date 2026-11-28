<template>
  <div class="page">
    <div class="head">
      <span class="title">我的申请</span>
      <el-button @click="getList">刷新</el-button>
    </div>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="procDefName" label="流程" min-width="140" />
      <el-table-column prop="businessKey" label="业务主键" min-width="160" show-overflow-tooltip />
      <el-table-column prop="currentNodeName" label="当前节点" min-width="120" />
      <el-table-column label="办理人" width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ row.currentAssigneeName || row.currentAssignee || '-' }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" size="small">{{ row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="startTime" label="开始时间" width="170" />
      <el-table-column prop="endTime" label="结束时间" width="170" />
      <el-table-column label="操作" width="140">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button
            v-if="row.status === '进行中'"
            v-hasPermi="'workflow:process:cancel'"
            link
            type="danger"
            @click="openCancel(row)"
          >取消</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无发起记录" />
      </template>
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

    <el-dialog v-model="detailVisible" title="流程详情" width="560px" destroy-on-close>
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="流程">{{ detail.procDefName }}</el-descriptions-item>
        <el-descriptions-item label="实例 ID">{{ detail.procInsId }}</el-descriptions-item>
        <el-descriptions-item label="业务主键">{{ detail.businessKey }}</el-descriptions-item>
        <el-descriptions-item label="状态">{{ detail.status }}</el-descriptions-item>
        <el-descriptions-item label="当前节点">{{ detail.currentNodeName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="办理人">{{ detail.currentAssigneeName || detail.currentAssignee || '-' }}</el-descriptions-item>
        <el-descriptions-item label="删除原因">{{ detail.deleteReason || '-' }}</el-descriptions-item>
        <el-descriptions-item label="开始">{{ detail.startTime }}</el-descriptions-item>
        <el-descriptions-item label="结束">{{ detail.endTime || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <el-dialog v-model="cancelVisible" title="取消申请" width="440px" destroy-on-close>
      <el-form label-width="70px">
        <el-form-item label="流程">{{ current?.procDefName }}</el-form-item>
        <el-form-item label="原因">
          <el-input v-model="cancelComment" type="textarea" :rows="3" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="cancelVisible = false">关闭</el-button>
        <el-button type="danger" :loading="cancelLoading" @click="submitCancel">确认取消</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { cancelInstance, getInstanceDetail, myInstanceList } from '@/api/workflow/instance'

const loading = ref(false)
const cancelLoading = ref(false)
const tableData = ref([])
const total = ref(0)
const detailVisible = ref(false)
const cancelVisible = ref(false)
const detail = ref(null)
const current = ref(null)
const cancelComment = ref('')

const query = reactive({
  pageNum: 1,
  pageSize: 10,
})

function statusType(status) {
  if (status === '进行中') return 'primary'
  if (status === '已完成') return 'success'
  if (status === '已驳回' || status === '已取消') return 'info'
  return ''
}

async function getList() {
  loading.value = true
  try {
    const { data: res } = await myInstanceList({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    })
    const page = res.data || {}
    tableData.value = page.records || []
    total.value = page.total || 0
  } finally {
    loading.value = false
  }
}

async function openDetail(row) {
  const { data: res } = await getInstanceDetail(row.procInsId)
  detail.value = res.data || row
  detailVisible.value = true
}

function openCancel(row) {
  current.value = row
  cancelComment.value = ''
  cancelVisible.value = true
}

async function submitCancel() {
  if (!current.value?.procInsId) return
  cancelLoading.value = true
  try {
    await cancelInstance({
      procInsId: current.value.procInsId,
      comment: cancelComment.value || undefined,
    })
    ElMessage.success('已取消')
    cancelVisible.value = false
    await getList()
  } finally {
    cancelLoading.value = false
  }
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
.pager {
  display: flex;
  justify-content: flex-end;
}
</style>
