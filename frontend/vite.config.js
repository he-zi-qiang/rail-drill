import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// 前端只经 /api 访问后端（见规划文档 10.1 节）；开发时代理到本机 Spring Boot（8080）。
export default defineConfig({
  base: './',
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  },
  preview: {
    port: 4173,
    strictPort: true
  },
  build: {
    outDir: 'dist',
    // Element Plus 全量引入后单包较大，原型阶段放宽告警阈值；W13 起再按需引入。
    chunkSizeWarningLimit: 1500
  }
})
