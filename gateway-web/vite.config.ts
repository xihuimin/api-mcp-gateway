import vue from '@vitejs/plugin-vue'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '.', ['GATEWAY_', 'VITE_'])
  const target = env.GATEWAY_API_TARGET || 'http://127.0.0.1:8080'
  const prefix = (env.VITE_GATEWAY_MCP_PATH || '/mcp').replace(/\/+$/, '')
  const proxy = {
    '/admin': target,
    ...(prefix.startsWith('/') && { [prefix + '/']: {
      target,
      rewrite: (path: string) => '/mcp' + path.slice(prefix.length),
    } }),
  }

  return {
    base: './',
    plugins: [vue()],
    server: { proxy },
    preview: { proxy },
  }
})
