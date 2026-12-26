import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import legacy from '@vitejs/plugin-legacy'
import path from 'path'

export default defineConfig({
  // TV browsers are often years behind: they get their own transpiled copy with polyfills.
  plugins: [react(), legacy({ targets: ['chrome >= 49', 'safari >= 10', 'firefox >= 52'] })],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8090',
        changeOrigin: true,
      },
      '/hls': {
        target: 'http://localhost:8090',
        changeOrigin: true,
      },
      '/posters': {
        target: 'http://localhost:8090',
        changeOrigin: true,
      },
    },
  },
  build: {
    outDir: 'dist',
    cssTarget: 'chrome61',
    emptyOutDir: true,
  },
})
