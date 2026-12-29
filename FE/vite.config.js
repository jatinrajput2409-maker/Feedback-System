import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  // Local dev calls /api through this proxy, so the browser sees the same origin
  // and no backend CORS change is needed. Set VITE_PROXY_TARGET in .env.local
  // to point the local app at the deployed backend.
  const proxyTarget = env.VITE_PROXY_TARGET || 'http://localhost:8080'

  return {
    // GitHub Pages serves the app from /Feedback-System/; local dev uses '/'.
    base: env.VITE_BASE || '/',
    plugins: [react()],
    server: {
      port: 5173,
      proxy: {
        '/api': {
          target: proxyTarget,
          changeOrigin: true,
          secure: true,
        },
      },
    },
  }
})
