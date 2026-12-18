import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      // 8080이 다른 프로세스에 잡혀 있으면 API_TARGET=http://localhost:8081 npm run dev
      '/api': process.env.API_TARGET ?? 'http://localhost:8080',
    },
  },
})
