import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    proxy: {
      // 개발 중 /api 요청을 A의 Spring Boot(8080)로 전달 → CORS 에러 방지
      '/api': 'http://localhost:8080',
      // [6.7] 프로필 사진 주소(/uploads/profile/…jpg)도 Spring이 내보내서 같이 전달 (수빈 ME-04)
      '/uploads': 'http://localhost:8080',
    },
  },
  // npm run preview (빌드한 화면 확인)도 같은 연결. PWA는 빌드 화면에서만 켜져서 필요
  preview: {
    proxy: {
      '/api': 'http://localhost:8080',
      '/uploads': 'http://localhost:8080',
    },
  },
})
