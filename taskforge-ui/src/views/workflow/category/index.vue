<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="名称">
        <el-input v-model="query.categoryName" clearable placeholder="模糊查询" />
      </el-form-item>
      <el-form-item label="编码">
        <el-input v-model="query.code" clearable placeholder="精确匹配" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-hasPermi="'workflow:category:add'" type="success" @click="openDialog()">新增</el-button>
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="categoryId" label="ID" min-width="160" show-overflow-tooltip />
      <el-table-column prop="categoryName" label="分类名称" min-width="140" />
      <el-table-column prop="code" label="编码" min-width="120" />
      <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
      <el-table-column prop="createTime" label="创建时间" width="170" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="{ row }">
          <el-button v-hasPermi="'workflow:category:edit'" link type="primary" @click="openDialog(row)">编辑</el-button>
          <el-button v-hasPermi="'workflow:category:remove'" link type="danger" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.categoryId ? '修改分类' : '新增分类'" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="名称" prop="categoryName">
          <el-input v-model="form.categoryName" maxlength="50" />
        </el-form-item>
        <el-form-item label="编码" prop="code">
          <el-input v-model="form.code" maxlength="50" :disabled="!!form.categoryId" placeholder="写入 Flowable category" />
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
import { addCategory, delCategory, listCategory, updateCategory } from '@/api/workflow/category'

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  categoryName: '',
  code: '',
})

const form = reactive({
  categoryId: undefined,
  categoryName: '',
  code: '',
  remark: '',
})

const rules = {
  categoryName: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  code: [{ required: true, message: '请输入编码', trigger: 'blur' }],
}

function resetForm() {
  Object.assign(form, {
    categoryId: undefined,
    categoryName: '',
    code: '',
    remark: '',
  })
}

function openDialog(row) {
  resetForm()
  if (row) {
    Object.assign(form, {
      categoryId: row.categoryId,
      categoryName: row.categoryName,
      code: row.code,
      remark: row.remark || '',
    })
  }
  dialogVisible.value = true
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.categoryName = ''
  query.code = ''
  handleQuery()
}

async function getList() {
  loading.value = true
  try {
    const params = { pageNum: query.pageNum, pageSize: query.pageSize }
    if (query.categoryName) params.categoryName = query.categoryName
    if (query.code) params.code = query.code
    const { data: res } = await listCategory(params)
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
    if (form.categoryId) {
      await updateCategory({ ...form })
      ElMessage.success('修改成功')
    } else {
      await addCategory({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await getList()
  } finally {
    submitLoading.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确认删除分类「${row.categoryName}」？有模型引用时会失败。`, '提示', {
    type: 'warning',
  })
  await delCategory(row.categoryId)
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
</style>
