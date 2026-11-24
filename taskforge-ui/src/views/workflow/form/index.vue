<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="名称">
        <el-input v-model="query.formName" clearable placeholder="模糊查询" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-hasPermi="'workflow:form:add'" type="success" @click="openDialog()">新增</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="formId" label="ID" min-width="160" show-overflow-tooltip />
      <el-table-column prop="formName" label="表单名称" min-width="160" />
      <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'workflow:form:edit'" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-hasPermi="'workflow:form:remove'" link type="danger" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.formId ? '修改表单' : '新增表单'" width="720px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="名称" prop="formName">
          <el-input v-model="form.formName" maxlength="100" />
        </el-form-item>
        <el-form-item label="JSON" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="12"
            placeholder='例如 {"fields":[{"label":"说明","type":"input"}]}'
            class="mono"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { addForm, delForm, getForm, listForm, updateForm } from '@/api/workflow/form'

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  formName: '',
})

const form = reactive({
  formId: undefined,
  formName: '',
  content: '',
  remark: '',
})

const rules = {
  formName: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  content: [{ required: true, message: '请输入 JSON', trigger: 'blur' }],
}

function resetForm() {
  Object.assign(form, {
    formId: undefined,
    formName: '',
    content: '{\n  "fields": []\n}',
    remark: '',
  })
}

async function openDialog(row) {
  resetForm()
  if (row?.formId) {
    const { data: res } = await getForm(row.formId)
    const detail = res.data || row
    Object.assign(form, {
      formId: detail.formId,
      formName: detail.formName,
      content: detail.content || '',
      remark: detail.remark || '',
    })
  }
  dialogVisible.value = true
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.formName = ''
  handleQuery()
}

async function getList() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.formName) params.formName = query.formName
    const { data: res } = await listForm(params)
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function submitForm() {
  await formRef.value.validate()
  try {
    JSON.parse(form.content)
  } catch {
    ElMessage.error('JSON 格式不正确')
    return
  }
  submitLoading.value = true
  try {
    if (form.formId) {
      await updateForm({ ...form })
      ElMessage.success('修改成功')
    } else {
      await addForm({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await getList()
  } finally {
    submitLoading.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确认删除表单「${row.formName}」？`, '提示', { type: 'warning' })
  await delForm(row.formId)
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
  font-size: 13px;
}
</style>
