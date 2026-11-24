<template>
  <div class="page">
    <div class="toolbar">
      <el-breadcrumb separator="/">
        <el-breadcrumb-item>
          <a href="javascript:;" @click="goRoot">根目录</a>
        </el-breadcrumb-item>
        <el-breadcrumb-item v-for="(c, i) in crumbs" :key="c.id">
          <a href="javascript:;" @click="goCrumb(i)">{{ c.fileName }}</a>
        </el-breadcrumb-item>
      </el-breadcrumb>
      <div class="actions">
        <el-button v-hasPermi="'public:file:mkdir'" type="success" @click="openMkdir">新建文件夹</el-button>
        <el-upload
          v-hasPermi="'public:file:upload'"
          :show-file-list="false"
          :http-request="handleUpload"
          style="display: inline-block; margin-left: 8px"
        >
          <el-button type="primary">上传</el-button>
        </el-upload>
        <el-button style="margin-left: 8px" @click="loadLinks">我的分享</el-button>
      </div>
    </div>

    <el-table v-loading="loading" :data="tableData" border @row-dblclick="onRowDblClick">
      <el-table-column prop="fileName" label="名称" min-width="220" show-overflow-tooltip>
        <template #default="{ row }">
          <el-button v-if="row.fileType === 1" link type="primary" @click="enterDir(row)">
            {{ row.fileName }}
          </el-button>
          <span v-else>{{ row.fileName }}</span>
        </template>
      </el-table-column>
      <el-table-column label="类型" width="100">
        <template #default="{ row }">{{ row.fileType === 1 ? '文件夹' : '文件' }}</template>
      </el-table-column>
      <el-table-column prop="fileSize" label="大小" width="110">
        <template #default="{ row }">
          {{ row.fileType === 1 ? '-' : formatSize(row.fileSize) }}
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="时间" width="170" />
      <el-table-column label="操作" width="300" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="row.fileType === 0"
            v-hasPermi="'public:file:download'"
            link
            type="primary"
            @click="handleDownload(row)"
          >下载</el-button>
          <el-button
            v-if="row.fileType === 0"
            v-hasPermi="'public:link:create'"
            link
            type="warning"
            @click="handleShare(row)"
          >分享</el-button>
          <el-button v-hasPermi="'public:file:rename'" link type="primary" @click="handleRename(row)">
            重命名
          </el-button>
          <el-button v-hasPermi="'public:file:remove'" link type="danger" @click="handleDelete(row)">
            删除
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="linkVisible" title="我的分享链接" width="720px" destroy-on-close>
      <el-table :data="linkRows" border v-loading="linkLoading">
        <el-table-column prop="fileName" label="文件" min-width="140" show-overflow-tooltip />
        <el-table-column prop="token" label="Token" min-width="180" show-overflow-tooltip />
        <el-table-column prop="expireTime" label="过期" width="170" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">{{ row.status === 1 ? '已停用' : '正常' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <el-button link type="primary" @click="copyLink(row)">复制链接</el-button>
            <el-button
              v-if="row.status !== 1"
              v-hasPermi="'public:link:disable'"
              link
              type="danger"
              @click="handleDisable(row)"
            >停用</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  deletePublicFile,
  downloadPublicFile,
  listPublicFile,
  mkdirPublicFile,
  renamePublicFile,
  uploadPublicFile,
} from '@/api/public/file'
import { createPublicLink, disablePublicLink, listPublicLink } from '@/api/public/link'
import { saveBlobResponse } from '@/utils/download'

const loading = ref(false)
const tableData = ref([])
const parentId = ref(undefined)
const crumbs = ref([])

const linkVisible = ref(false)
const linkLoading = ref(false)
const linkRows = ref([])

function formatSize(n) {
  if (n == null) return '-'
  if (n < 1024) return `${n} B`
  if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`
  return `${(n / 1024 / 1024).toFixed(1)} MB`
}

async function getList() {
  loading.value = true
  try {
    const { data: res } = await listPublicFile({ parentId: parentId.value || undefined })
    tableData.value = res.data || []
  } finally {
    loading.value = false
  }
}

function goRoot() {
  parentId.value = undefined
  crumbs.value = []
  getList()
}

function goCrumb(index) {
  crumbs.value = crumbs.value.slice(0, index + 1)
  parentId.value = crumbs.value[crumbs.value.length - 1]?.id
  getList()
}

function enterDir(row) {
  crumbs.value = [...crumbs.value, { id: row.id, fileName: row.fileName }]
  parentId.value = row.id
  getList()
}

function onRowDblClick(row) {
  if (row.fileType === 1) enterDir(row)
}

async function openMkdir() {
  const { value } = await ElMessageBox.prompt('文件夹名称', '新建文件夹', {
    inputPattern: /\S+/,
    inputErrorMessage: '名称不能为空',
  })
  await mkdirPublicFile({ parentId: parentId.value || undefined, folderName: value })
  ElMessage.success('已创建')
  getList()
}

async function handleUpload(option) {
  const formData = new FormData()
  formData.append('file', option.file)
  if (parentId.value) formData.append('parentId', parentId.value)
  try {
    await uploadPublicFile(formData)
    ElMessage.success('上传成功')
    option.onSuccess?.()
    getList()
  } catch (e) {
    option.onError?.(e)
  }
}

async function handleDownload(row) {
  try {
    const response = await downloadPublicFile(row.id)
    await saveBlobResponse(response, row.fileName || 'download')
  } catch (e) {
    ElMessage.error(e.message || '下载失败')
  }
}

async function handleRename(row) {
  const { value } = await ElMessageBox.prompt('新名称', '重命名', {
    inputValue: row.fileName,
    inputPattern: /\S+/,
    inputErrorMessage: '名称不能为空',
  })
  await renamePublicFile({ id: row.id, fileName: value })
  ElMessage.success('已重命名')
  getList()
}

async function handleDelete(row) {
  await ElMessageBox.confirm(`确定删除「${row.fileName}」？`, '提示', { type: 'warning' })
  await deletePublicFile({ id: row.id })
  ElMessage.success('已删除')
  getList()
}

async function handleShare(row) {
  const { data: res } = await createPublicLink({ fileId: row.id })
  const token = res.data?.token
  const url = `${window.location.origin}/share?token=${token}`
  try {
    await navigator.clipboard.writeText(url)
    ElMessage.success('分享链接已复制')
  } catch {
    await ElMessageBox.alert(url, '分享链接（请手动复制）')
  }
}

async function loadLinks() {
  linkVisible.value = true
  linkLoading.value = true
  try {
    const { data: res } = await listPublicLink()
    linkRows.value = res.data || []
  } finally {
    linkLoading.value = false
  }
}

async function copyLink(row) {
  const url = `${window.location.origin}/share?token=${row.token}`
  try {
    await navigator.clipboard.writeText(url)
    ElMessage.success('已复制')
  } catch {
    await ElMessageBox.alert(url, '分享链接')
  }
}

async function handleDisable(row) {
  await ElMessageBox.confirm('停用后链接立即失效，确定？', '提示', { type: 'warning' })
  await disablePublicLink({ id: row.id })
  ElMessage.success('已停用')
  loadLinks()
}

onMounted(getList)
</script>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.toolbar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.actions {
  display: flex;
  align-items: center;
}
</style>
