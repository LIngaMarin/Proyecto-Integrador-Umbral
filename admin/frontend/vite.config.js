import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import { fileURLToPath } from 'node:url'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  resolve: { dedupe: ['react', 'react-dom', 'axios'] },
  server: { fs: { allow: [fileURLToPath(new URL('..', import.meta.url))] } },
})
