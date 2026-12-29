import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  // Local dev calls /api through this proxy, so the browser sees the same origin
  // and no backend CORS change is needed. Set VITE_PROXY_TARGET in .env.local
  // to point the local app at the deployed backend.
  const proxyTarget = env.VITE_PROXY_TARGET || 'http://localhost:8080'
  // The deployed backend only allows its live site origin via CORS. The browser
  // sends Origin: http://localhost:5173, so the proxy rewrites Origin to the
  // allowed origin.
  const proxyOrigin = env.VITE_PROXY_ORIGIN || 'https://jatinrajput2409-maker.github.io'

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
          configure(proxy) {
            proxy.on('proxyReq', (proxyReq) => {
              if (proxyReq.getHeader('origin')) {
                proxyReq.setHeader('origin', proxyOrigin)
              }
            })
          },
        },
      },
    },
  }
})
