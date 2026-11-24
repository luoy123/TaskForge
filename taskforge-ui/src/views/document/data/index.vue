<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="项目">
        <el-select v-model="query.projectId" clearable filterable placeholder="全部" style="width: 200px">
          <el-option
            v-for="p in projectOptions"
            :key="p.projectId || p.id"
            :label="p.projectName"
            :value="p.projectId || p.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="类型">
        <el-tree-select
          v-model="query.documentTypeId"
          :data="typeOptions"
          check-strictly
          clearable
          :props="{ label: 'typeName', value: 'id', children: 'children' }"
          placeholder="全部"
          style="width: 180px"
        />
      </el-form-item>
      <el-form-item label="标题">
        <el-input v-model="query.documentName" clearable placeholder="模糊查询" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-hasPermi="'document:data:add'" type="success" @click="openDialog()">新增</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="documentName" label="标题" min-width="160" show-overflow-tooltip />
      <el-table-column prop="documentTypeName" label="类型" width="120" show-overflow-tooltip />
      <el-table-column prop="projectName" label="项目" min-width="140" show-overflow-tooltip />
      <el-table-column prop="fileName" label="附件" width="140" show-overflow-tooltip />
      <el-table-column prop="createdTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button v-hasPermi="'document:data:edit'" link type="primary" @click="openDialog(row)">
            编辑
          </el-button>
          <el-button v-hasPermi="'document:data:remove'" link type="danger" @click="handleDelete(row)">
            删除
          </el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑文档' : '新增文档'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="标题" prop="documentName">
          <el-input v-model="form.documentName" />
        </el-form-item>
        <el-form-item label="类型" prop="documentTypeId">
          <el-tree-select
            v-model="form.documentTypeId"
            :data="typeOptions"
            check-strictly
            :props="{ label: 'typeName', value: 'id', children: 'children' }"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="项目" prop="projectId">
          <el-select
            v-model="form.projectId"
            filterable
            style="width: 100%"
            @change="onProjectChange"
          >
            <el-option
              v-for="p in projectOptions"
              :key="p.projectId || p.id"
              :label="p.projectName"
              :value="p.projectId || p.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="正文">
          <el-input v-model="form.content" type="textarea" :rows="4" maxlength="4000" show-word-limit />
        </el-form-item>
        <el-form-item label="附件">
          <el-select
            v-model="form.fileId"
            clearable
            filterable
            placeholder="可选，本项目已有附件"
            style="width: 100%"
            :disabled="!form.projectId"
          >
            <el-option
              v-for="f in fileOptions"
              :key="f.fileId || f.id"
              :label="f.fileName"
              :value="f.fileId || f.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="文档详情" size="420px">
      <template v-if="detail">
        <p><b>标题：</b>{{ detail.documentName }}</p>
        <p><b>类型：</b>{{ detail.documentTypeName || '-' }}</p>
        <p><b>项目：</b>{{ detail.projectName || '-' }}</p>
        <p><b>正文：</b></p>
        <pre class="content">{{ detail.content || '（无）' }}</pre>
        <p>
          <b>附件：</b>
          <template v-if="detail.fileId">
            {{ detail.fileName || detail.fileId }}
            <el-button link type="primary" @click="handleDownload">下载</el-button>
          </template>
          <span v-else>无</span>
        </p>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addDocumentData,
  delDocumentData,
  getDocumentData,
  listDocumentData,
  updateDocumentData,
} from '@/api/document/data'
import { listDocumentType } from '@/api/document/type'
import { projectSelect } from '@/api/project/project'
import { downloadFile, listFile } from '@/api/project/file'
import { saveBlobResponse } from '@/utils/download'

const route = useRoute()
const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref([])
const total = ref(0)
const projectOptions = ref([])
const typeOptions = ref([])
const fileOptions = ref([])
const dialogVisible = ref(false)
const detailVisible = ref(false)
const detail = ref(null)
const formRef = ref()

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  projectId: undefined,
  documentTypeId: undefined,
  documentName: '',
})

const form = reactive({
  id: undefined,
  documentName: '',
  documentTypeId: undefined,
  projectId: undefined,
  content: '',
  fileId: undefined,
})

const rules = {
  documentName: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  documentTypeId: [{ required: true, message: '请选择类型', trigger: 'change' }],
  projectId: [{ required: true, message: '请选择项目', trigger: 'change' }],
}

function resetForm() {
  form.id = undefined
  form.documentName = ''
  form.documentTypeId = undefined
  form.projectId = query.projectId
  form.content = ''
  form.fileId = undefined
  fileOptions.value = []
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.projectId = undefined
  query.documentTypeId = undefined
  query.documentName = ''
  handleQuery()
}

async function loadMeta() {
  const [projRes, typeRes] = await Promise.all([
    projectSelect(),
    listDocumentType(),
  ])
  projectOptions.value = projRes.data?.data || []
  typeOptions.value = typeRes.data?.data || []
}

async function loadFiles(projectId) {
  fileOptions.value = []
  if (!projectId) return
  const { data: res } = await listFile({
    id: projectId,
    type: 'project',
    pageNum: 1,
    pageSize: 100,
  })
  fileOptions.value = res.data?.records || []
}

async function onProjectChange(projectId) {
  form.fileId = undefined
  await loadFiles(projectId)
}

async function getList() {
  loading.value = true
  try {
    const { data: res } = await listDocumentData({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      projectId: query.projectId || undefined,
      documentTypeId: query.documentTypeId || undefined,
      documentName: query.documentName || undefined,
    })
    tableData.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

async function openDialog(row) {
  resetForm()
  if (row) {
    form.id = row.id
    form.documentName = row.documentName
    form.documentTypeId = row.documentTypeId
    form.projectId = row.projectId
    form.content = row.content || ''
    form.fileId = row.fileId || undefined
    await loadFiles(form.projectId)
  } else if (form.projectId) {
    await loadFiles(form.projectId)
  }
  dialogVisible.value = true
}

async function openDetail(row) {
  const { data: res } = await getDocumentData(row.id)
  detail.value = res.data
  detailVisible.value = true
}

async function submitForm() {
  await formRef.value.validate()
  submitLoading.value = true
  try {
    const payload = {
      id: form.id,
      documentName: form.documentName,
      documentTypeId: form.documentTypeId,
      projectId: form.projectId,
      content: form.content,
      fileId: form.fileId || null,
    }
    if (form.id) {
      await updateDocumentData(payload)
      ElMessage.success('修改成功')
    } else {
      await addDocumentData(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    getList()
  } catch {
    // 拦截器
  } finally {
    submitLoading.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除文档「${row.documentName}」？`, '提示', { type: 'warning' })
  await delDocumentData(row.id)
  ElMessage.success('已删除')
  getList()
}

async function handleDownload() {
  if (!detail.value?.fileId) return
  try {
    const response = await downloadFile(detail.value.fileId)
    await saveBlobResponse(response, detail.value.fileName || 'download')
  } catch (e) {
    ElMessage.error(e.message || '下载失败')
  }
}

onMounted(async () => {
  if (route.query.projectId) {
    query.projectId = String(route.query.projectId)
  }
  await loadMeta()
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
.content {
  white-space: pre-wrap;
  word-break: break-word;
  background: #f8fafc;
  padding: 8px 10px;
  border-radius: 6px;
  font-family: inherit;
  font-size: 13px;
}
</style>
