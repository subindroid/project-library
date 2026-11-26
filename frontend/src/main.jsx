import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router-dom'
import router from './router'
import './index.css'
import ToastProvider from './components/common/ToastProvider'
import AuthProvider from './components/auth/AuthProvider'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ToastProvider>
      <AuthProvider>
        <RouterProvider router={router} />
      </AuthProvider>
    </ToastProvider>
  </StrictMode>,
)

// S1-1 PWA: 빌드한 화면에서만 서비스 워커 등록 (개발 중엔 옛날 파일이 남아 헷갈릴 수 있어서, 퀴즈 2)
if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => {})
  })
}
