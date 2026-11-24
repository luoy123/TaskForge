<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="类型名称">
        <el-input v-model="query.typeName" clearable placeholder="模糊查询" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-hasPermi="['project:taskType:add', 'project:task:edit']" type="success" @click="openDialog()">
          新增
        </el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="id" label="ID" min-width="180" show-overflow-tooltip />
      <el-table-column prop="typeName" label="类型名称" min-width="160" />
      <el-table-column prop="sort" label="排序" width="90" />
      <el-table-column prop="createdTime" label="创建时间" width="180" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button
            v-hasPermi="['project:taskType:edit', 'project:task:edit']"
            link
            type="primary"
            @click="openDialog(row)"
          >编辑</el-button>
          <el-button
            v-hasPermi="['project:taskType:remove', 'project:task:edit']"
            link
            type="danger"
            @click="handleDelete(row)"
          >删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="420px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="类型名称" prop="typeName">
          <el-input v-model="form.typeName" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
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
  addTaskType,
  delTaskType,
  listTaskType,
  updateTaskType,
} from '@/api/project/taskType'

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const dialogTitle = ref('新增任务类型')
const formRef = ref()

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  typeName: '',
})

const form = reactive({
  id: undefined,
  typeName: '',
  sort: 0,
})

const rules = {
  typeName: [{ required: true, message: '请输入类型名称', trigger: 'blur' }],
}

function resetForm() {
  form.id = undefined
  form.typeName = ''
  form.sort = 0
}

function openDialog(row) {
  resetForm()
  if (row) {
    dialogTitle.value = '编辑任务类型'
    form.id = row.id
    form.typeName = row.typeName
    form.sort = row.sort ?? 0
  } else {
    dialogTitle.value = '新增任务类型'
  }
  dialogVisible.value = true
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.typeName = ''
  handleQuery()
}

async function getList() {
  loading.value = true
  try {
    const { data: res } = await listTaskType(query)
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
    if (form.id) {
      await updateTaskType({ id: form.id, typeName: form.typeName, sort: form.sort })
      ElMessage.success('修改成功')
    } else {
      await addTaskType({ typeName: form.typeName, sort: form.sort })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    getList()
  } finally {
    submitLoading.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除类型「${row.typeName}」？被任务引用时会失败。`, '提示', {
    type: 'warning',
  })
  await delTaskType(row.id)
  ElMessage.success('删除成功')
  getList()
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
.toolbar {
  margin-bottom: 0;
}
.pager {
  display: flex;
  justify-content: flex-end;
}
</style>
