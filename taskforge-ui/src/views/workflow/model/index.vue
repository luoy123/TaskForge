<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="名称">
        <el-input v-model="query.modelName" clearable placeholder="模糊查询" />
      </el-form-item>
      <el-form-item label="分类">
        <el-select v-model="query.category" clearable placeholder="全部" style="width: 160px">
          <el-option v-for="c in categories" :key="c.code" :label="c.categoryName" :value="c.code" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-hasPermi="'workflow:model:save'" type="success" @click="openDialog()">新建</el-button>
        <el-upload
          v-hasPermi="'workflow:model:import'"
          :show-file-list="false"
          :before-upload="beforeImport"
          accept=".xml,.bpmn"
        >
          <el-button type="warning" plain>导入 XML</el-button>
        </el-upload>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="modelName" label="模型名称" min-width="140" />
      <el-table-column prop="modelKey" label="流程标识" min-width="140" show-overflow-tooltip />
      <el-table-column prop="category" label="分类编码" width="120" />
      <el-table-column prop="version" label="版本" width="80" />
      <el-table-column label="已部署" width="90">
        <template #default="{ row }">
          <el-tag :type="row.deployed ? 'success' : 'info'" size="small">
            {{ row.deployed ? '是' : '否' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="lastUpdateTime" label="更新时间" width="170" />
      <el-table-column label="操作" width="280" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'workflow:model:query'" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-hasPermi="'workflow:model:deploy'" link type="success" @click="handleDeploy(row)">部署</el-button>
          <el-button v-hasPermi="'workflow:model:export'" link @click="handleExport(row)">导出</el-button>
          <el-button v-hasPermi="'workflow:model:remove'" link type="danger" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.modelId ? '编辑模型' : '新建模型'" width="860px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="名称" prop="modelName">
          <el-input v-model="form.modelName" maxlength="100" placeholder="也可写在 BPMN process 的 name 上" />
        </el-form-item>
        <el-form-item label="分类" prop="category">
          <el-select v-model="form.category" placeholder="选择分类编码" style="width: 100%">
            <el-option v-for="c in categories" :key="c.code" :label="`${c.categoryName} (${c.code})`" :value="c.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="说明">
          <el-input v-model="form.description" />
        </el-form-item>
        <el-form-item label="BPMN XML" prop="bpmnXml">
          <el-input v-model="form.bpmnXml" type="textarea" :rows="16" class="mono" placeholder="粘贴 bpmn20.xml 内容" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="importVisible" title="导入 BPMN" width="480px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="分类" required>
          <el-select v-model="importForm.category" placeholder="选择分类" style="width: 100%">
            <el-option v-for="c in categories" :key="c.code" :label="c.categoryName" :value="c.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="模型名称">
          <el-input v-model="importForm.modelName" placeholder="可选，默认用 XML 里的 process name" />
        </el-form-item>
        <el-form-item label="文件">
          <span>{{ importForm.fileName || '未选择' }}</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="importVisible = false">取消</el-button>
        <el-button type="primary" :loading="importLoading" @click="submitImport">导入</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { listCategoryAll } from '@/api/workflow/category'
import {
  delModel,
  deployModel,
  exportModel,
  getModel,
  importModel,
  listModel,
  saveModel,
} from '@/api/workflow/model'
import { saveBlobResponse } from '@/utils/download'

const loading = ref(false)
const submitLoading = ref(false)
const importLoading = ref(false)
const tableData = ref([])
const total = ref(0)
const categories = ref([])
const dialogVisible = ref(false)
const importVisible = ref(false)
const formRef = ref()
const pendingFile = ref(null)

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  modelName: '',
  category: '',
})

const form = reactive({
  modelId: undefined,
  modelName: '',
  category: '',
  description: '',
  bpmnXml: '',
})

const importForm = reactive({
  category: '',
  modelName: '',
  fileName: '',
})

const rules = {
  category: [{ required: true, message: '请选择分类', trigger: 'change' }],
  bpmnXml: [{ required: true, message: '请粘贴 BPMN XML', trigger: 'blur' }],
}

async function loadCategories() {
  const { data: res } = await listCategoryAll()
  categories.value = res.data || []
}

function resetForm() {
  Object.assign(form, {
    modelId: undefined,
    modelName: '',
    category: '',
    description: '',
    bpmnXml: '',
  })
}

async function openDialog(row) {
  resetForm()
  if (row?.modelId) {
    const { data: res } = await getModel(row.modelId)
    const detail = res.data || {}
    Object.assign(form, {
      modelId: detail.modelId,
      modelName: detail.modelName || '',
      category: detail.category || '',
      description: detail.description || '',
      bpmnXml: detail.bpmnxml || detail.bpmnXml || '',
    })
  } else if (categories.value.length) {
    form.category = categories.value[0].code
  }
  dialogVisible.value = true
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.modelName = ''
  query.category = ''
  handleQuery()
}

async function getList() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.modelName) params.modelName = query.modelName
    if (query.category) params.category = query.category
    const { data: res } = await listModel(params)
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function submitForm() {
  await formRef.value.validate()
  submitLoading.value = true
  try {
    const { data: res } = await saveModel({ ...form })
    ElMessage.success(form.modelId ? '保存成功' : `新建成功：${res.data || ''}`)
    dialogVisible.value = false
    await getList()
  } finally {
    submitLoading.value = false
  }
}

async function handleDeploy(row) {
  await ElMessageBox.confirm(`部署模型「${row.modelName}」？`, '提示', { type: 'warning' })
  const { data: res } = await deployModel(row.modelId)
  ElMessage.success(`部署成功：${res.data || ''}`)
  await getList()
}

async function handleExport(row) {
  const response = await exportModel(row.modelId)
  await saveBlobResponse(response, `${row.modelKey || 'model'}.bpmn20.xml`)
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确认删除模型「${row.modelName}」？`, '提示', { type: 'warning' })
  await delModel(row.modelId)
  ElMessage.success('已删除')
  await getList()
}

function beforeImport(file) {
  pendingFile.value = file
  importForm.fileName = file.name
  importForm.modelName = ''
  importForm.category = categories.value[0]?.code || ''
  importVisible.value = true
  return false
}

async function submitImport() {
  if (!pendingFile.value) {
    ElMessage.warning('请选择文件')
    return
  }
  if (!importForm.category) {
    ElMessage.warning('请选择分类')
    return
  }
  importLoading.value = true
  try {
    const fd = new FormData()
    fd.append('file', pendingFile.value)
    fd.append('category', importForm.category)
    if (importForm.modelName) fd.append('modelName', importForm.modelName)
    const { data: res } = await importModel(fd)
    ElMessage.success(`导入成功：${res.data || ''}`)
    importVisible.value = false
    pendingFile.value = null
    await getList()
  } finally {
    importLoading.value = false
  }
}

onMounted(async () => {
  await loadCategories()
  await getList()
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
