<template>
  <div class="share-page">
    <div class="card">
      <h1>文件分享</h1>
      <p class="tip">凭链接下载，无需登录</p>
      <p v-if="token" class="token">token: {{ token }}</p>
      <p v-else class="err">缺少 token 参数</p>
      <el-button type="primary" size="large" :loading="loading" :disabled="!token" @click="handleDownload">
        下载
      </el-button>
      <p v-if="error" class="err">{{ error }}</p>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { openPublicLink } from '@/api/public/link'
import { saveBlobResponse } from '@/utils/download'

const route = useRoute()
const loading = ref(false)
const error = ref('')
const token = computed(() => (route.query.token ? String(route.query.token) : ''))

async function handleDownload() {
  if (!token.value) return
  loading.value = true
  error.value = ''
  try {
    const response = await openPublicLink(token.value)
    let filename = 'download'
    const cd = response.headers['content-disposition'] || ''
    const m = /filename\*?=(?:UTF-8''|")?([^";]+)/i.exec(cd)
    if (m) {
      filename = decodeURIComponent(m[1].replace(/"/g, ''))
    }
    await saveBlobResponse(response, filename)
    ElMessage.success('开始下载')
  } catch (e) {
    error.value = e.message || '链接无效'
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.share-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(160deg, #f1f5f9, #e2e8f0);
}
.card {
  width: min(420px, 92vw);
  padding: 36px 28px;
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.08);
  text-align: center;
}
h1 {
  margin: 0 0 8px;
  font-size: 22px;
}
.tip {
  color: #64748b;
  margin: 0 0 20px;
}
.token {
  font-size: 12px;
  color: #94a3b8;
  word-break: break-all;
  margin-bottom: 16px;
}
.err {
  color: #dc2626;
  margin-top: 14px;
}
</style>
