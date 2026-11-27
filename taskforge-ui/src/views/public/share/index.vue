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
  background: var(--tf-bg-page);
}
.card {
  width: min(420px, 92vw);
  padding: 36px 28px;
  border-radius: var(--tf-radius-lg);
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  box-shadow: var(--tf-shadow-md);
  text-align: center;
}
h1 {
  margin: 0 0 8px;
  font-size: 22px;
  color: var(--tf-text-primary);
  letter-spacing: -0.02em;
}
.tip {
  color: var(--tf-text-secondary);
  margin: 0 0 20px;
}
.token {
  font-size: 12px;
  color: var(--tf-text-muted);
  word-break: break-all;
  margin-bottom: 16px;
}
.err {
  color: var(--tf-danger);
  margin-top: 14px;
}
</style>
