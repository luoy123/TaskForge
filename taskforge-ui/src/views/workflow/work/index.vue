<template>
  <div class="page">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="业务审批请从「项目 / 任务」发起。本页用于按流程 key 直接启动（不写业务关联表），便于联调。"
    />

    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px" class="form">
      <el-form-item label="流程 Key" prop="processKey">
        <el-input v-model="form.processKey" placeholder="如 task_approve" style="width: 320px" />
      </el-form-item>
      <el-form-item label="业务主键" prop="businessKey">
        <el-input v-model="form.businessKey" placeholder="任意字符串" style="width: 320px" />
      </el-form-item>
      <el-form-item label="审批人" prop="approver">
        <el-select
          v-model="form.approver"
          filterable
          remote
          clearable
          placeholder="用户 id"
          :remote-method="searchUser"
          :loading="userLoading"
          style="width: 320px"
        >
          <el-option
            v-for="u in userOptions"
            :key="u.userId"
            :label="`${u.nickName || u.userName} (${u.userId})`"
            :value="String(u.userId)"
          />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button
          v-hasPermi="'workflow:process:start'"
          type="primary"
          :loading="loading"
          @click="handleStart"
        >启动</el-button>
        <el-button v-hasPermi="'workflow:process:deploy'" :loading="deployLoading" @click="handleDeploy">
          部署内置流程
        </el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listUser } from '@/api/system/user'
import { deployBuiltin, startProcess } from '@/api/workflow/process'

const loading = ref(false)
const deployLoading = ref(false)
const userLoading = ref(false)
const userOptions = ref([])
const formRef = ref()

const form = reactive({
  processKey: 'task_approve',
  businessKey: '',
  approver: '',
})

const rules = {
  processKey: [{ required: true, message: '请输入流程 key', trigger: 'blur' }],
  businessKey: [{ required: true, message: '请输入业务主键', trigger: 'blur' }],
  approver: [{ required: true, message: '请选择审批人', trigger: 'change' }],
}

async function searchUser(keyword) {
  userLoading.value = true
  try {
    const { data: res } = await listUser({
      pageNum: 1,
      pageSize: 20,
      userName: keyword || undefined,
    })
    userOptions.value = res.data?.records || []
  } finally {
    userLoading.value = false
  }
}

async function handleStart() {
  await formRef.value.validate()
  loading.value = true
  try {
    const { data: res } = await startProcess({
      processKey: form.processKey,
      businessKey: form.businessKey,
      variables: { approver: form.approver },
    })
    ElMessage.success(`已启动：${res.data || ''}`)
  } finally {
    loading.value = false
  }
}

async function handleDeploy() {
  await ElMessageBox.confirm('部署内置 task_approve？可重复调用（升版本）。', '提示', {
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

onMounted(() => {
  searchUser('')
})
</script>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-width: 720px;
}
.form {
  margin-top: 8px;
}
</style>
