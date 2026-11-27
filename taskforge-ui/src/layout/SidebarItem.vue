<template>
  <template v-if="!item.hidden">
    <el-sub-menu v-if="hasChildren" :index="resolvePath(item.path)">
      <template #title>
        <el-icon><Menu /></el-icon>
        <span>{{ item.meta?.title || item.name }}</span>
      </template>
      <SidebarItem
        v-for="child in visibleChildren"
        :key="child.name || child.path"
        :item="child"
        :base-path="resolvePath(item.path)"
      />
    </el-sub-menu>
    <el-menu-item v-else :index="resolvePath(item.path)">
      <el-icon><Document /></el-icon>
      <span>{{ item.meta?.title || item.name }}</span>
    </el-menu-item>
  </template>
</template>

<script setup>
import { computed } from 'vue'
import SidebarItem from './SidebarItem.vue'

const props = defineProps({
  item: { type: Object, required: true },
  /** 父级已拼好的绝对 path，如 /system */
  basePath: { type: String, default: '' },
})

const visibleChildren = computed(() => (props.item.children || []).filter((c) => !c.hidden))
const hasChildren = computed(() => visibleChildren.value.length > 0)

/** 拼接 el-menu 所需的完整路由 path */
function resolvePath(routePath) {
  if (routePath.startsWith('/')) return routePath
  const base = props.basePath.replace(/\/$/, '')
  const seg = String(routePath || '').replace(/^\//, '')
  return seg ? `${base}/${seg}` : base || '/'
}
</script>
