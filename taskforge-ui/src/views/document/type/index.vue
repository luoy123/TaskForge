<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="类型名称">
        <el-input v-model="query.typeName" clearable placeholder="模糊查询" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="getList">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-hasPermi="'document:type:add'" type="success" @click="openDialog()">新增</el-button>
      </el-form-item>
    </el-form>

    <el-table
      v-loading="loading"
      :data="tableData"
      row-key="id"
      border
      default-expand-all
      :tree-props="{ children: 'children' }"
    >
      <el-table-column prop="typeName" label="类型名称" min-width="200" />
      <el-table-column prop="sort" label="排序" width="90" />
      <el-table-column prop="createdTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="220" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'document:type:add'" link type="primary" @click="openDialog(null, row)">
            新增子级
          </el-button>
          <el-button v-hasPermi="'document:type:edit'" link type="primary" @click="openDialog(row)">
            编辑
          </el-button>
          <el-button v-hasPermi="'document:type:remove'" link type="danger" @click="handleDelete(row)">
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级类型">
          <el-tree-select
            v-model="form.pid"
            :data="typeOptions"
            check-strictly
            clearable
            :props="{ label: 'typeName', value: 'id', children: 'children' }"
            placeholder="空为根节点"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="类型名称" prop="typeName">
          <el-input v-model="form.typeName" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sort" :min="0" controls-position="right" />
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
import {
  addDocumentType,
  delDocumentType,
  listDocumentType,
  updateDocumentType,
} from '@/api/document/type'

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref([])
const typeOptions = ref([])
const dialogVisible = ref(false)
const dialogTitle = ref('新增类型')
const formRef = ref()

const query = reactive({ typeName: '' })
const form = reactive({
  id: undefined,
  pid: undefined,
  typeName: '',
  sort: 0,
})

const rules = {
  typeName: [{ required: true, message: '请输入类型名称', trigger: 'blur' }],
}

function resetForm() {
  form.id = undefined
  form.pid = undefined
  form.typeName = ''
  form.sort = 0
}

function openDialog(row, parent) {
  resetForm()
  if (row) {
    dialogTitle.value = '编辑类型'
    form.id = row.id
    form.pid = row.pid || undefined
    form.typeName = row.typeName
    form.sort = row.sort ?? 0
  } else {
    dialogTitle.value = parent ? '新增子类型' : '新增类型'
    form.pid = parent?.id
  }
  dialogVisible.value = true
}

function resetQuery() {
  query.typeName = ''
  getList()
}

async function getList() {
  loading.value = true
  try {
    const { data: res } = await listDocumentType({
      typeName: query.typeName || undefined,
    })
    tableData.value = res.data || []
    typeOptions.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function submitForm() {
  await formRef.value.validate()
  submitLoading.value = true
  try {
    const payload = {
      id: form.id,
      typeName: form.typeName,
      pid: form.pid || null,
      sort: form.sort,
    }
    if (form.id) {
      await updateDocumentType(payload)
      ElMessage.success('修改成功')
    } else {
      await addDocumentType(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    getList()
  } catch {
    // 拦截器已提示
  } finally {
    submitLoading.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除类型「${row.typeName}」？`, '提示', { type: 'warning' })
  try {
    await delDocumentType(row.id)
    ElMessage.success('已删除')
    getList()
  } catch {
    // 有子节点/被引用时后端文案
  }
}

onMounted(getList)
</script>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
</style>
