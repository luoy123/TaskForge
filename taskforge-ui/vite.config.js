import { fileURLToPath, URL } from 'node:url'

import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    AutoImport({
      resolvers: [ElementPlusResolver()],
      dts: false,
    }),
    Components({
      resolvers: [ElementPlusResolver()],
      dts: false,
    }),
  ],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    proxy: {
      // 前端请求 /dev-api/** → 后端 http://localhost:1234/**
      '/dev-api': {
        target: 'http://localhost:1234',
        changeOrigin: true,
        ws: true,
        rewrite: (path) => path.replace(/^\/dev-api/, ''),
      },
      // Knife4j / OpenAPI 偶发打绝对路径（不在 /dev-api 下）
      '/v3/api-docs': {
        target: 'http://localhost:1234',
        changeOrigin: true,
      },
      '/webjars': {
        target: 'http://localhost:1234',
        changeOrigin: true,
      },
      '/swagger-ui': {
        target: 'http://localhost:1234',
        changeOrigin: true,
      },
      '/doc.html': {
        target: 'http://localhost:1234',
        changeOrigin: true,
      },
    },
  },
  build: {
    // element-plus 整包约 1MB；已拆到独立 chunk，告警阈值放宽避免误报业务包
    chunkSizeWarningLimit: 1200,
    rollupOptions: {
      output: {
        // Vite 8 / rolldown：manualChunks 需为函数
        manualChunks(id) {
          if (id.includes('node_modules/element-plus')) return 'element-plus'
          if (
            id.includes('node_modules/vue/') ||
            id.includes('node_modules/vue-router') ||
            id.includes('node_modules/pinia')
          ) {
            return 'vue-vendor'
          }
        },
      },
    },
  },
})
