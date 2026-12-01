import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router-dom'
import router from './router'
import './index.css'
import ToastProvider from './components/common/ToastProvider'
import AuthProvider from './components/auth/AuthProvider'
import { initInstallPrompt } from './utils/installPrompt'

// PWA 설치 신호는 화면 그리기 전에 받을 준비 (놓치면 다시 안 옴)
initInstallPrompt()
createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ToastProvider>
      <AuthProvider>
        <RouterProvider router={router} />
      </AuthProvider>
    </ToastProvider>
  </StrictMode>,
)

// S1-1 PWA · 7.9 푸시: 개발 중에도 등록 (localhost는 https 없어도 푸시 시험 가능, 퀴즈 4)
// sw.js는 캐시를 안 해서 옛날 화면이 남지 않음
if ('serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => {})
  })
}
