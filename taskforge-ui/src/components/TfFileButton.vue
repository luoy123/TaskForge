<template>
  <span v-if="allowed" class="tf-file-btn">
    <input
      ref="inputRef"
      type="file"
      class="tf-file-btn__input"
      :accept="accept"
      :multiple="multiple"
      @change="onChange"
    />
    <el-button
      :type="type"
      :plain="plain"
      :disabled="disabled"
      :link="link"
      @click="inputRef?.click()"
    >
      <slot>{{ label }}</slot>
    </el-button>
  </span>
</template>

<script setup>
import { computed, ref } from 'vue'
import { authHasPermi } from '@/utils/auth'

/**
 * 单按钮选文件，避免 el-upload 默认槽造成无障碍树重复 button。
 * 对齐原 http-request：change 后把 File 交给调用方。
 */
const props = defineProps({
  /** 权限字；空则始终显示 */
  permi: { type: [String, Array], default: '' },
  accept: { type: String, default: '' },
  multiple: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
  type: { type: String, default: 'warning' },
  plain: { type: Boolean, default: false },
  link: { type: Boolean, default: false },
  label: { type: String, default: '选择文件' },
})

const emit = defineEmits(['file', 'files'])

const inputRef = ref()
const allowed = computed(() => !props.permi || authHasPermi(props.permi))

function onChange(ev) {
  const files = [...(ev.target.files || [])]
  ev.target.value = ''
  if (!files.length) return
  emit('file', files[0])
  emit('files', files)
}
</script>

<style scoped>
.tf-file-btn {
  display: inline-flex;
  vertical-align: middle;
}
.tf-file-btn__input {
  display: none;
}
</style>
