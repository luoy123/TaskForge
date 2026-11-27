<template>
  <div class="building page">
    <div class="panel">
      <p class="eyebrow">Coming soon</p>
      <h2>{{ title }}</h2>
      <p>该菜单对应的前端页面尚未接入（component: {{ component }}）。</p>
      <p class="hint">Sprint 03：未知组件会落到本占位页，避免整站白屏。</p>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => route.meta?.title || '建设中')
const component = computed(() => route.meta?.component || '—')
</script>

<style scoped lang="scss">
.building {
  display: grid;
  place-items: center;
  min-height: calc(100vh - 120px);
}

.panel {
  width: min(560px, 100%);
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  border-radius: var(--tf-radius-lg);
  box-shadow: var(--tf-shadow-sm);
  padding: 28px 28px 24px;
  color: var(--tf-text-primary);

  .eyebrow {
    margin: 0 0 8px;
    font-size: 12px;
    font-weight: 600;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: var(--tf-text-muted);
  }

  h2 {
    margin: 0 0 12px;
    font-size: 26px;
    letter-spacing: -0.02em;
  }

  .hint {
    color: var(--tf-text-secondary);
    font-size: 13px;
    margin-bottom: 0;
  }
}
</style>
