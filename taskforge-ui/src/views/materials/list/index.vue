<template>
  <div class="page">
    <el-form :inline="true" :model="query" class="toolbar" @submit.prevent>
      <el-form-item label="名称">
        <el-input v-model="query.materialsName" clearable placeholder="模糊查询" />
      </el-form-item>
      <el-form-item label="编码">
        <el-input v-model.number="query.code" clearable placeholder="精确编码" style="width: 140px" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">搜索</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button v-hasPermi="'materials:materials:add'" type="success" @click="openDialog()">新增</el-button>
        <el-button v-hasPermi="'materials:materials:export'" @click="handleExport">导出</el-button>
        <TfFileButton
          permi="materials:materials:import"
          accept=".xlsx,.xls"
          label="导入"
          @file="(f) => handleImport({ file: f })"
        />
      </el-form-item>
    </el-form>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="code" label="编码" width="90" />
      <el-table-column prop="materialsName" label="名称" min-width="140" show-overflow-tooltip />
      <el-table-column prop="materialsTypeId" label="类别ID" min-width="140" show-overflow-tooltip />
      <el-table-column prop="norms" label="规格" width="100" show-overflow-tooltip />
      <el-table-column prop="model" label="型号" width="100" show-overflow-tooltip />
      <el-table-column prop="unit" label="单位" width="70" />
      <el-table-column prop="unitPrice" label="单价" width="90" />
      <el-table-column prop="baseStorehouseCount" label="库存" width="100" />
      <el-table-column prop="partCode" label="零件编码" width="110" show-overflow-tooltip />
      <el-table-column label="操作" width="280">
        <template #default="{ row }">
          <el-button
            v-hasPermi="'materials:approvalSet:edit'"
            link
            type="primary"
            @click="openApproval(row)"
          >配置流程</el-button>
          <el-button
            v-hasPermi="'materials:scrap:start'"
            link
            type="warning"
            :disabled="Number(row.baseStorehouseCount) <= 0"
            @click="openScrap(row)"
          >报废</el-button>
          <el-button
            v-hasPermi="'materials:materials:edit'"
            link
            type="primary"
            @click="openDialog(row)"
          >编辑</el-button>
          <el-button
            v-hasPermi="'materials:materials:remove'"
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑物料' : '新增物料'" width="560px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="编码" prop="code">
          <el-input-number v-model="form.code" :min="1" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="名称" prop="materialsName">
          <el-input v-model="form.materialsName" />
        </el-form-item>
        <el-form-item label="类别ID" prop="materialsTypeId">
          <el-input v-model="form.materialsTypeId" placeholder="必填，同类别下编码唯一" />
        </el-form-item>
        <el-form-item label="规格">
          <el-input v-model="form.norms" />
        </el-form-item>
        <el-form-item label="型号">
          <el-input v-model="form.model" />
        </el-form-item>
        <el-form-item label="单位">
          <el-input v-model="form.unit" />
        </el-form-item>
        <el-form-item label="单价" prop="unitPrice">
          <el-input-number v-model="form.unitPrice" :min="0" :precision="3" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="库存" prop="baseStorehouseCount">
          <el-input-number
            v-model="form.baseStorehouseCount"
            :min="0"
            :precision="3"
            controls-position="right"
            style="width: 100%"
          />
          <div class="field-tip">有进行中的报废审批时，后端会拒绝改库存。</div>
        </el-form-item>
        <el-form-item label="零件编码">
          <el-input v-model="form.partCode" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remarks" type="textarea" rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="approvalVisible" title="配置报废审批流程" width="420px" destroy-on-close>
      <el-form ref="approvalFormRef" :model="approvalForm" :rules="approvalRules" label-width="100px">
        <el-form-item label="物料">
          <el-input :model-value="approvalForm.materialsName" disabled />
        </el-form-item>
        <el-form-item label="流程 Key" prop="processDefinitionKey">
          <el-input
            v-model="approvalForm.processDefinitionKey"
            placeholder="如 task_approve（需已部署）"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="approvalVisible = false">取消</el-button>
        <el-button type="primary" :loading="approvalLoading" @click="submitApproval">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="scrapVisible" title="发起报废审批" width="420px" destroy-on-close>
      <el-form ref="scrapFormRef" :model="scrapForm" :rules="scrapRules" label-width="90px">
        <el-form-item label="物料">
          <el-input :model-value="scrapForm.materialsName" disabled />
        </el-form-item>
        <el-form-item label="当前库存">
          <el-input :model-value="String(scrapForm.stock ?? '')" disabled />
        </el-form-item>
        <el-form-item label="报废数量" prop="quantity">
          <el-input-number
            v-model="scrapForm.quantity"
            :min="0.001"
            :max="Math.max(Number(scrapForm.stock) || 0, 0.001)"
            :precision="3"
            controls-position="right"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="原因" prop="reason">
          <el-input v-model="scrapForm.reason" type="textarea" rows="2" />
        </el-form-item>
        <el-form-item label="审批人ID">
          <el-input v-model="scrapForm.approver" placeholder="默认当前用户；需与待办 assignee 一致" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="scrapVisible = false">取消</el-button>
        <el-button type="primary" :loading="scrapLoading" @click="submitScrap">发起</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  addMaterials,
  delMaterials,
  exportMaterials,
  getApprovalSet,
  importMaterials,
  listMaterials,
  saveApprovalSet,
  startScrap,
  updateMaterials,
} from '@/api/materials/materials'
import { useUserStore } from '@/stores/user'
import { saveBlobResponse } from '@/utils/download'
import TfFileButton from '@/components/TfFileButton.vue'

const userStore = useUserStore()

const loading = ref(false)
const submitLoading = ref(false)
const tableData = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  materialsName: '',
  code: undefined,
})

const form = reactive({
  id: undefined,
  code: undefined,
  materialsName: '',
  materialsTypeId: '',
  norms: '',
  model: '',
  unit: '',
  unitPrice: 0,
  baseStorehouseCount: 0,
  partCode: '',
  remarks: '',
})

const rules = {
  code: [{ required: true, message: '请输入编码', trigger: 'blur' }],
  materialsName: [{ required: true, message: '请输入名称', trigger: 'blur' }],
  materialsTypeId: [{ required: true, message: '请输入类别ID', trigger: 'blur' }],
}

function resetForm() {
  form.id = undefined
  form.code = undefined
  form.materialsName = ''
  form.materialsTypeId = ''
  form.norms = ''
  form.model = ''
  form.unit = ''
  form.unitPrice = 0
  form.baseStorehouseCount = 0
  form.partCode = ''
  form.remarks = ''
}

function openDialog(row) {
  resetForm()
  if (row) {
    Object.assign(form, {
      id: row.id,
      code: row.code,
      materialsName: row.materialsName,
      materialsTypeId: row.materialsTypeId,
      norms: row.norms || '',
      model: row.model || '',
      unit: row.unit || '',
      unitPrice: row.unitPrice ?? 0,
      baseStorehouseCount: row.baseStorehouseCount ?? 0,
      partCode: row.partCode || '',
      remarks: row.remarks || '',
    })
  }
  dialogVisible.value = true
}

function handleQuery() {
  query.pageNum = 1
  getList()
}

function resetQuery() {
  query.materialsName = ''
  query.code = undefined
  handleQuery()
}

async function getList() {
  loading.value = true
  try {
    const body = {
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      materialsName: query.materialsName || undefined,
      code: query.code || undefined,
    }
    const { data: res } = await listMaterials(body)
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
      await updateMaterials({ ...form })
      ElMessage.success('修改成功')
    } else {
      await addMaterials({ ...form })
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    getList()
  } catch {
    // 拦截器已提示（含审批中禁改库存）
  } finally {
    submitLoading.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除物料「${row.materialsName}」？`, '提示', { type: 'warning' })
  await delMaterials(row.id)
  ElMessage.success('已删除')
  getList()
}

async function handleExport() {
  try {
    const response = await exportMaterials({
      materialsName: query.materialsName || undefined,
      code: query.code || undefined,
    })
    await saveBlobResponse(response, '物料数据.xlsx')
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error(e.message || '导出失败')
  }
}

async function handleImport(option) {
  const formData = new FormData()
  formData.append('file', option.file)
  try {
    const { data: res } = await importMaterials(formData)
    ElMessage.success(res.data || res.message || '导入成功')
    option.onSuccess?.()
    getList()
  } catch (e) {
    option.onError?.(e)
  }
}

const approvalVisible = ref(false)
const approvalLoading = ref(false)
const approvalFormRef = ref()
const approvalForm = reactive({
  materialsId: '',
  materialsName: '',
  processDefinitionKey: 'task_approve',
})
const approvalRules = {
  processDefinitionKey: [{ required: true, message: '请输入流程 Key', trigger: 'blur' }],
}

async function openApproval(row) {
  approvalForm.materialsId = row.id
  approvalForm.materialsName = row.materialsName
  approvalForm.processDefinitionKey = 'task_approve'
  try {
    const { data: res } = await getApprovalSet(row.id)
    if (res.data?.processDefinitionKey) {
      approvalForm.processDefinitionKey = res.data.processDefinitionKey
    }
  } catch {
    // 无配置时忽略
  }
  approvalVisible.value = true
}

async function submitApproval() {
  await approvalFormRef.value.validate()
  approvalLoading.value = true
  try {
    await saveApprovalSet({
      materialsId: approvalForm.materialsId,
      processDefinitionKey: approvalForm.processDefinitionKey,
    })
    ElMessage.success('配置已保存')
    approvalVisible.value = false
  } catch {
    // 流程不存在等由拦截器提示
  } finally {
    approvalLoading.value = false
  }
}

const scrapVisible = ref(false)
const scrapLoading = ref(false)
const scrapFormRef = ref()
const scrapForm = reactive({
  materialsId: '',
  materialsName: '',
  stock: 0,
  quantity: undefined,
  reason: '',
  approver: '',
})
const scrapRules = {
  quantity: [{ required: true, message: '请输入报废数量', trigger: 'blur' }],
  reason: [{ required: true, message: '请填写原因', trigger: 'blur' }],
}

function openScrap(row) {
  scrapForm.materialsId = row.id
  scrapForm.materialsName = row.materialsName
  scrapForm.stock = row.baseStorehouseCount
  scrapForm.quantity = undefined
  scrapForm.reason = ''
  scrapForm.approver = userStore.userId != null ? String(userStore.userId) : ''
  scrapVisible.value = true
}

async function submitScrap() {
  await scrapFormRef.value.validate()
  const stockNum = Number(scrapForm.stock) || 0
  if (stockNum <= 0 || Number(scrapForm.quantity) > stockNum) {
    ElMessage.warning('当前库存不足，无法发起报废')
    return
  }
  scrapLoading.value = true
  try {
    const { data: res } = await startScrap({
      materialsId: scrapForm.materialsId,
      quantity: scrapForm.quantity,
      reason: scrapForm.reason,
      approver: scrapForm.approver || undefined,
    })
    ElMessage.success(`已发起，实例 ${res.data || ''}`)
    scrapVisible.value = false
    getList()
  } catch {
    // 「未配置审批流程」等
  } finally {
    scrapLoading.value = false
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
