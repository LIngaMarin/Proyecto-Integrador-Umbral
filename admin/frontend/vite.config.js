import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import { fileURLToPath } from 'node:url'

// https://vite.dev/config/
export default defineConfig({
  preview: { proxy: { '/api': { target: 'http://127.0.0.1:8000', changeOrigin: true } } },
  plugins: [react()],
  resolve: { dedupe: ['react', 'react-dom', 'axios'] },
  server: { fs: { allow: [fileURLToPath(new URL('..', import.meta.url))] } },
})
