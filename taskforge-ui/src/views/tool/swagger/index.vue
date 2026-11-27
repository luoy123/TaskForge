<template>
  <div class="page swagger-page">
    <div class="head">
      <span class="title">系统接口</span>
      <el-button link type="primary" @click="openExternal">新窗口打开</el-button>
    </div>
    <i-frame :src="url" />
  </div>
</template>

<script setup>
import { computed } from 'vue'
import IFrame from '@/components/iFrame/index.vue'

/** Knife4j：走前端代理，相对资源落在 /dev-api/webjars 下可被 rewrite */
const url = computed(() => `${import.meta.env.VITE_APP_BASE_API}/doc.html`)

function openExternal() {
  window.open(url.value, '_blank', 'noopener')
}
</script>

<style scoped lang="scss">
.swagger-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding-bottom: 0;
}

.head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.title {
  font-size: 18px;
  font-weight: 650;
  letter-spacing: -0.02em;
  color: var(--tf-text-primary);
}
</style>
