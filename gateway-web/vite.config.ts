import vue from '@vitejs/plugin-vue'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', 'GATEWAY_')
  const proxy = { '/admin': env.GATEWAY_API_TARGET || 'http://127.0.0.1:8080' }

  return {
    base: './',
    plugins: [vue()],
    server: { proxy },
    preview: { proxy },
  }
})
