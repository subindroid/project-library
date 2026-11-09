import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router-dom'
import router from './router'
import './index.css'
import ToastProvider from './components/ToastProvider'
import {getHealth} from './api/healthApi'
import './index.css'

// 앱 켤 때 GET 한 번 → 서버가 CSRF 출입증 쿠키(XSRF-TOKEN)를 줌
// 어느 페이지로 처음 들어와도 첫 POST가 막히지 않게 하려고. 5.5 끝나면 /api/me로 바꿀 예정
getHealth().catch(() => {})

createRoot(document.getElementById('root')).render(
  <StrictMode>
 <ToastProvider>
      <RouterProvider router={router} />
    </ToastProvider>  
    </StrictMode>,
)
