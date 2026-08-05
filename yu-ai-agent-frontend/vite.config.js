import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 后端接口前缀：http://localhost:8123/api
// 通过 Vite 开发服务器代理 /api -> http://localhost:8123，避免跨域问题；
// SSE 流式响应同样会经过该代理透传。
export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: {
      '/api': {
        target: 'http://localhost:8123',
        changeOrigin: true,
      },
    },
  },
})
