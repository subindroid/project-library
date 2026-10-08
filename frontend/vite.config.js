import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      // 개발 중 /api 요청을 A의 Spring Boot(8080)로 전달 → CORS 에러 방지
      '/api': 'http://localhost:8080',
    },
  },
})
