<template>
  <div class="page">
    <div class="head">
      <span class="title">待办任务</span>
      <el-button @click="getList">刷新</el-button>
      <el-button
        v-hasPermi="'workflow:process:deploy'"
        type="warning"
        plain
        :loading="deployLoading"
        @click="handleDeploy"
      >部署内置流程</el-button>
    </div>

    <el-alert
      type="info"
      :closable="false"
      show-icon
      class="hint"
      title="办理人须与发起时选的 approver（用户 id）一致；超级管理员也要选自己的 userId 才能在待办看到。"
    />

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="taskName" label="节点" min-width="120" />
      <el-table-column prop="businessKey" label="业务主键" min-width="160" show-overflow-tooltip />
      <el-table-column prop="procInsId" label="流程实例" min-width="160" show-overflow-tooltip />
      <el-table-column label="办理人" width="120" show-overflow-tooltip>
        <template #default="{ row }">{{ row.assigneeName || row.assignee || '-' }}</template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="180" />
      <el-table-column label="操作" width="280">
        <template #default="{ row }">
          <el-button
            v-hasPermi="'workflow:task:complete'"
            link
            type="success"
            @click="openHandle(row, 'complete')"
          >同意</el-button>
          <el-button
            v-hasPermi="'workflow:task:reject'"
            link
            type="danger"
            @click="openHandle(row, 'reject')"
          >驳回</el-button>
          <el-button
            v-hasPermi="'workflow:process:approval'"
            link
            type="primary"
            @click="openAction(row, 'transfer')"
          >转办</el-button>
          <el-button
            v-hasPermi="'workflow:process:approval'"
            link
            @click="openAction(row, 'delegate')"
          >委派</el-button>
          <el-button
            v-hasPermi="'workflow:process:approval'"
            link
            @click="openAction(row, 'copy')"
          >抄送</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无待办。可从项目/任务列表发起审批后刷新。" />
      </template>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="440px" destroy-on-close>
      <el-form label-width="70px">
        <el-form-item label="节点">{{ current?.taskName }}</el-form-item>
        <el-form-item label="业务">{{ current?.businessKey }}</el-form-item>
        <el-form-item label="意见">
          <el-input
            v-model="comment"
            type="textarea"
            :rows="3"
            maxlength="200"
            show-word-limit
            placeholder="可选"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button
          :type="action === 'reject' ? 'danger' : 'primary'"
          :loading="submitLoading"
          @click="submitHandle"
        >确定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="actionVisible" :title="actionTitle" width="480px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="节点">{{ current?.taskName }}</el-form-item>
        <el-form-item v-if="actionType !== 'copy'" label="目标用户" required>
          <el-select
            v-model="targetUserId"
            filterable
            remote
            clearable
            placeholder="搜索用户"
            :remote-method="searchUser"
            :loading="userLoading"
            style="width: 100%"
          >
            <el-option
              v-for="u in userOptions"
              :key="u.userId"
              :label="`${u.nickName || u.userName} (${u.userId})`"
              :value="String(u.userId)"
            />
          </el-select>
        </el-form-item>
        <el-form-item :label="actionType === 'copy' ? '抄送人' : '顺带抄送'">
          <el-select
            v-model="copyUserIds"
            multiple
            filterable
            remote
            clearable
            :placeholder="actionType === 'copy' ? '必选' : '可选'"
            :remote-method="searchUser"
            :loading="userLoading"
            style="width: 100%"
          >
            <el-option
              v-for="u in userOptions"
              :key="u.userId"
              :label="`${u.nickName || u.userName} (${u.userId})`"
              :value="u.userId"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="actionVisible = false">取消</el-button>
        <el-button type="primary" :loading="actionLoading" @click="submitAction">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listUser } from '@/api/system/user'
import { deployBuiltin, todoList } from '@/api/workflow/process'
import {
  completeTask,
  copyTask,
  delegateTask,
  rejectTask,
  transferTask,
} from '@/api/workflow/task'

const loading = ref(false)
const deployLoading = ref(false)
const tableData = ref([])
const dialogVisible = ref(false)
const dialogTitle = ref('')
const submitLoading = ref(false)
const comment = ref('')
const action = ref('complete')
const current = ref(null)

const actionVisible = ref(false)
const actionType = ref('transfer')
const actionLoading = ref(false)
const targetUserId = ref('')
const copyUserIds = ref([])
const userLoading = ref(false)
const userOptions = ref([])

const actionTitle = computed(() => {
  if (actionType.value === 'delegate') return '委派'
  if (actionType.value === 'copy') return '抄送'
  return '转办'
})

async function getList() {
  loading.value = true
  try {
    const { data: res } = await todoList()
    tableData.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function handleDeploy() {
  await ElMessageBox.confirm('部署内置 task_approve BPMN？可重复调用（会升版本）。', '提示', {
    type: 'warning',
  })
  deployLoading.value = true
  try {
    const { data: res } = await deployBuiltin()
    ElMessage.success(`部署成功：${res.data || ''}`)
  } finally {
    deployLoading.value = false
  }
}

function openHandle(row, act) {
  current.value = row
  action.value = act
  comment.value = ''
  dialogTitle.value = act === 'reject' ? '驳回' : '同意办理'
  dialogVisible.value = true
}

async function submitHandle() {
  if (!current.value?.taskId) return
  submitLoading.value = true
  try {
    const body = { taskId: current.value.taskId, comment: comment.value || undefined }
    if (action.value === 'reject') {
      await rejectTask(body)
      ElMessage.success('已驳回，回到项目/任务列表可看到最新状态')
    } else {
      await completeTask(body)
      ElMessage.success('已同意，回到项目/任务列表可看到最新状态')
    }
    dialogVisible.value = false
    getList()
  } catch {
    // 错误已由 request 拦截器提示
  } finally {
    submitLoading.value = false
  }
}

async function searchUser(keyword) {
  userLoading.value = true
  try {
    const { data: res } = await listUser({
      pageNum: 1,
      pageSize: 20,
      userName: keyword || undefined,
      nickName: keyword || undefined,
    })
    userOptions.value = res.data?.records || []
  } finally {
    userLoading.value = false
  }
}

function openAction(row, type) {
  current.value = row
  actionType.value = type
  targetUserId.value = ''
  copyUserIds.value = []
  searchUser('')
  actionVisible.value = true
}

async function submitAction() {
  if (!current.value?.taskId) return
  if (actionType.value !== 'copy' && !targetUserId.value) {
    ElMessage.warning('请选择目标用户')
    return
  }
  if (actionType.value === 'copy' && (!copyUserIds.value || !copyUserIds.value.length)) {
    ElMessage.warning('请选择抄送人')
    return
  }
  actionLoading.value = true
  try {
    const body = {
      taskId: current.value.taskId,
      userId: targetUserId.value || undefined,
      copyUserIds: copyUserIds.value?.length ? copyUserIds.value : undefined,
    }
    if (actionType.value === 'transfer') {
      await transferTask(body)
      ElMessage.success('已转办')
    } else if (actionType.value === 'delegate') {
      await delegateTask(body)
      ElMessage.success('已委派')
    } else {
      await copyTask(body)
      ElMessage.success('已抄送')
    }
    actionVisible.value = false
    await getList()
  } finally {
    actionLoading.value = false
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
.hint {
  margin-bottom: 0;
}
</style>
