<template>
  <div class="page">
    <div class="head">
      <el-button link type="primary" @click="router.push('/pmhub-project/my-project')">← 返回项目</el-button>
      <span class="title">任务列表</span>
      <span v-if="projectId" class="pid">projectId: {{ projectId }}</span>
    </div>

    <el-alert
      v-if="!projectId"
      type="warning"
      show-icon
      :closable="false"
      title="缺少 projectId。请从「项目列表」点某行的「任务」进入。"
    />

    <template v-else>
      <el-form :inline="true" class="toolbar" @submit.prevent>
        <el-form-item>
          <el-button v-hasPermi="'project:task:add'" type="success" @click="openDialog()">新增任务</el-button>
          <el-button link type="primary" @click="router.push('/project/task-type')">任务类型</el-button>
          <el-button @click="getList">刷新</el-button>
          <el-button
            v-hasPermi="'project:task:list'"
            :disabled="!selectedIds.length"
            @click="handleExportSelected"
          >导出选中</el-button>
          <el-button v-hasPermi="'project:task:list'" @click="handleExportAll">导出全部</el-button>
          <TfFileButton
            permi="project:task:import"
            accept=".xlsx,.xls"
            label="导入 Excel"
            @file="(f) => handleImport({ file: f })"
          />
        </el-form-item>
      </el-form>

      <el-table
        v-loading="loading"
        :data="tableData"
        border
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="45" />
        <el-table-column prop="taskName" label="任务名称" min-width="160" />
        <el-table-column prop="statusName" label="状态" width="100" />
        <el-table-column label="审批" width="90">
          <template #default="{ row }">
            <ApprovalTag :approved="row.approved" />
          </template>
        </el-table-column>
        <el-table-column prop="stageName" label="阶段" width="110" />
        <el-table-column prop="priorityName" label="优先级" width="100" />
        <el-table-column prop="nickName" label="执行人" width="120" />
        <el-table-column prop="createdTime" label="创建时间" width="180" />
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <div class="ops-row">
              <el-button link type="primary" @click="openDetail(row)">详情</el-button>
              <el-button
                v-if="row.status === 4"
                v-hasPermi="['project:task:claim', 'project:task:edit']"
                link
                type="warning"
                @click="handleClaim(row)"
              >认领</el-button>
              <el-button
                v-hasPermi="'project:task:edit'"
                link
                type="primary"
                @click="openDialog(row)"
              >编辑</el-button>
              <el-dropdown
                trigger="click"
                teleported
                @visible-change="(v) => setMoreOpen(row.taskId, v)"
              >
                <el-button link type="primary">更多</el-button>
                <template #dropdown>
                  <el-dropdown-menu v-if="moreOpen[row.taskId]">
                    <el-dropdown-item
                      v-if="authHasPermi('project:task:approve')"
                      :disabled="isApproving(row)"
                      @click="openApprove(row)"
                    >发起审批</el-dropdown-item>
                    <el-dropdown-item
                      v-if="authHasPermi('project:file:queryFileList')"
                      @click="openFiles(row)"
                    >附件</el-dropdown-item>
                    <el-dropdown-item
                      v-if="authHasPermi('project:task:delete')"
                      @click="handleDelete(row)"
                    >删除</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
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
    </template>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="任务名称" prop="taskName">
          <el-input v-model="form.taskName" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" rows="3" />
        </el-form-item>
        <el-form-item v-if="!form.taskId" label="任务类型">
          <el-select
            v-model="form.taskTypeId"
            clearable
            filterable
            placeholder="可选"
            style="width: 100%"
          >
            <el-option
              v-for="t in taskTypeOptions"
              :key="t.id"
              :label="t.typeName"
              :value="t.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.taskId" label="状态">
          <el-select
            v-model="form.status"
            clearable
            placeholder="不改则留空"
            :disabled="form.approving"
            style="width: 100%"
          >
            <el-option label="未开始" :value="0" />
            <el-option label="进行中" :value="1" />
            <el-option label="已完成" :value="2" />
            <el-option label="已逾期" :value="3" disabled />
            <el-option label="待认领" :value="4" disabled />
          </el-select>
          <div v-if="form.approving" class="field-tip">审批中不可修改状态，名称和描述仍可修改。</div>
        </el-form-item>
        <el-form-item v-if="form.taskId" label="优先级">
          <el-select v-model="form.taskPriority" clearable placeholder="不改则留空" style="width: 100%">
            <el-option
              v-for="p in PRIORITY_OPTIONS"
              :key="p.value"
              :label="p.label"
              :value="p.value"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <FilePanel v-model="fileVisible" :biz-id="activeTaskId" file-type="task" />
    <TaskDetailDrawer
      v-model="detailVisible"
      :task-id="detailTaskId"
      :project-id="projectId"
      :task-name="detailTaskName"
      @changed="getList"
    />
    <ApproveStartDialog
      v-model="approveVisible"
      kind="task"
      :biz-id="approveBizId"
      :biz-label="approveBizLabel"
      @success="getList"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addTask,
  claimTask,
  delTask,
  editTask,
  exportAllTasks,
  exportTasks,
  importTasks,
  listTask,
} from '@/api/project/task'
import { listAllTaskType } from '@/api/project/taskType'
import FilePanel from '@/components/project/FilePanel.vue'
import TaskDetailDrawer from '@/components/project/TaskDetailDrawer.vue'
import ApprovalTag from '@/components/workflow/ApprovalTag.vue'
import ApproveStartDialog from '@/components/workflow/ApproveStartDialog.vue'
import { saveBlobResponse } from '@/utils/download'
import { authHasPermi } from '@/utils/auth'
import TfFileButton from '@/components/TfFileButton.vue'

const route = useRoute()
const router = useRouter()

const projectId = computed(() => route.query.projectId)

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const dialogTitle = ref('新增任务')
const formRef = ref()
const selectedIds = ref([])
const fileVisible = ref(false)
const activeTaskId = ref('')
const detailVisible = ref(false)
const detailTaskId = ref('')
const detailTaskName = ref('')
const approveVisible = ref(false)
const approveBizId = ref('')
const approveBizLabel = ref('')
const moreOpen = ref({})

function setMoreOpen(id, open) {
  moreOpen.value = { ...moreOpen.value, [id]: open }
}

const query = reactive({
  pageNum: 1,
  pageSize: 10,
})

/** 对齐后端 ProjectTaskPriorityEnum */
const PRIORITY_OPTIONS = [
  { value: 0, label: '最高' },
  { value: 1, label: '较高' },
  { value: 2, label: '普通' },
  { value: 3, label: '较低' },
  { value: 4, label: '最低' },
]

const taskTypeOptions = ref([])

const form = reactive({
  taskId: undefined,
  taskName: '',
  description: '',
  taskTypeId: undefined,
  status: undefined,
  /** 打开编辑框时的原状态，用来判断用户有没有改 */
  originStatus: undefined,
  taskPriority: undefined,
  originPriority: undefined,
  approving: false,
})

const rules = {
  taskName: [{ required: true, message: '请输入任务名称', trigger: 'blur' }],
}

function isApproving(row) {
  return String(row?.approved) === '0'
}

function resetForm() {
  form.taskId = undefined
  form.taskName = ''
  form.description = ''
  form.taskTypeId = undefined
  form.status = undefined
  form.originStatus = undefined
  form.taskPriority = undefined
  form.originPriority = undefined
  form.approving = false
}

async function loadTaskTypes() {
  try {
    const { data: res } = await listAllTaskType()
    taskTypeOptions.value = res.data || []
  } catch {
    taskTypeOptions.value = []
  }
}

function isChanged(value, origin) {
  return value !== undefined && value !== null && value !== '' && value !== origin
}

function openDialog(row) {
  resetForm()
  if (row) {
    dialogTitle.value = '编辑任务'
    form.taskId = row.taskId
    form.taskName = row.taskName
    form.description = row.description || ''
    form.status = row.status
    form.originStatus = row.status
    form.taskPriority = row.taskPriority
    form.originPriority = row.taskPriority
    form.approving = isApproving(row)
  } else {
    dialogTitle.value = '新增任务'
    loadTaskTypes()
  }
  dialogVisible.value = true
}

function openFiles(row) {
  activeTaskId.value = row.taskId
  fileVisible.value = true
}

function openDetail(row) {
  detailTaskId.value = row.taskId
  detailTaskName.value = row.taskName || ''
  detailVisible.value = true
}

function openApprove(row) {
  approveBizId.value = row.taskId
  approveBizLabel.value = row.taskName || row.taskId
  approveVisible.value = true
}

function onSelectionChange(rows) {
  selectedIds.value = (rows || []).map((r) => r.taskId)
}

async function getList() {
  if (!projectId.value) {
    tableData.value = []
    total.value = 0
    return
  }
  loading.value = true
  try {
    const { data: res } = await listTask({
      projectId: projectId.value,
      pageNum: query.pageNum,
      pageSize: query.pageSize,
    })
    tableData.value = res.data.records || []
    total.value = res.data.total || 0
  } finally {
    loading.value = false
  }
}

async function submitForm() {
  await formRef.value.validate()
  submitLoading.value = true
  try {
    if (form.taskId) {
      const payload = {
        taskId: form.taskId,
        taskName: form.taskName,
        description: form.description,
      }
      // 后端只要 body 带了 status 且在审批中就会拒绝，所以没改就不传
      if (isChanged(form.status, form.originStatus)) {
        payload.status = form.status
      }
      if (isChanged(form.taskPriority, form.originPriority)) {
        payload.taskPriority = form.taskPriority
      }
      await editTask(payload)
      ElMessage.success('修改成功')
    } else {
      const payload = {
        projectId: projectId.value,
        taskName: form.taskName,
        description: form.description,
      }
      if (form.taskTypeId) {
        payload.taskTypeId = form.taskTypeId
      }
      await addTask(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    getList()
  } catch {
    // request 拦截器已弹出后端 message，这里保持弹框不关即可
  } finally {
    submitLoading.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确认删除任务「${row.taskName}」？`, '提示', { type: 'warning' })
  await delTask({ taskId: row.taskId })
  ElMessage.success('删除成功')
  getList()
}

async function handleClaim(row) {
  await ElMessageBox.confirm(`确认认领任务「${row.taskName}」？`, '提示', { type: 'info' })
  await claimTask({ taskId: row.taskId })
  ElMessage.success('认领成功')
  getList()
}

/** exportTasks({ taskIds }) → saveBlobResponse */
async function handleExportSelected() {
  if (!selectedIds.value.length) {
    ElMessage.warning('请先勾选任务')
    return
  }
  try {
    const response = await exportTasks({ taskIds: selectedIds.value })
    await saveBlobResponse(response, '任务导出.xlsx')
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error(e.message || '导出失败')
  }
}

/** exportAllTasks() */
async function handleExportAll() {
  try {
    const response = await exportAllTasks()
    await saveBlobResponse(response, '我的任务.xlsx')
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error(e.message || '导出失败')
  }
}

/** FormData + importTasks；成功后刷新列表 */
async function handleImport(option) {
  const formData = new FormData()
  formData.append('file', option.file)
  try {
    const { data: res } = await importTasks(formData)
    ElMessage.success(res.data || '导入成功')
    option.onSuccess?.()
    getList()
  } catch (e) {
    option.onError?.(e)
  }
}

watch(projectId, () => {
  query.pageNum = 1
  getList()
})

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
.pid {
  color: var(--tf-text-muted);
  font-size: 13px;
}
.toolbar {
  margin-bottom: 0;
}
.pager {
  display: flex;
  justify-content: flex-end;
}
.field-tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--tf-text-muted);
  line-height: 1.4;
}
</style>
