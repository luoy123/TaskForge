<template>
  <div class="not-found page">
    <div class="panel">
      <p class="code">404</p>
      <el-result icon="warning" title="页面不存在或没有访问权限" :sub-title="route.fullPath">
        <template #extra>
          <el-button type="primary" @click="router.replace('/home')">返回首页</el-button>
        </template>
      </el-result>
    </div>
  </div>
</template>

<script setup>
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
</script>

<style scoped lang="scss">
.not-found {
  display: grid;
  place-items: center;
  min-height: calc(100vh - 120px);
}

.panel {
  width: min(520px, 100%);
  text-align: center;
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  border-radius: var(--tf-radius-lg);
  box-shadow: var(--tf-shadow-sm);
  padding: 28px 20px 12px;
}

.code {
  margin: 0;
  font-size: 56px;
  font-weight: 700;
  letter-spacing: -0.04em;
  color: var(--tf-text-muted);
  font-variant-numeric: tabular-nums;
}
</style>
