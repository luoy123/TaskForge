<template>
  <div v-loading="loading" class="tf-iframe" :style="{ height }">
    <iframe
      :src="src"
      class="tf-iframe__frame"
      frameborder="0"
      @load="loading = false"
    />
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from 'vue'

defineProps({
  src: {
    type: String,
    required: true,
  },
})

const loading = ref(true)
const height = ref(`${Math.max(window.innerHeight - 120, 480)}px`)

function onResize() {
  height.value = `${Math.max(window.innerHeight - 120, 480)}px`
}

onMounted(() => {
  window.addEventListener('resize', onResize)
  // 兜底：部分环境 iframe load 不触发
  setTimeout(() => {
    loading.value = false
  }, 1200)
})

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
})
</script>

<style scoped lang="scss">
.tf-iframe {
  width: 100%;
  min-height: 480px;
  background: var(--tf-bg-surface);
  border: 1px solid var(--tf-border);
  border-radius: var(--tf-radius-md);
  overflow: hidden;
}

.tf-iframe__frame {
  display: block;
  width: 100%;
  height: 100%;
  border: 0;
  background: #fff;
}
</style>
