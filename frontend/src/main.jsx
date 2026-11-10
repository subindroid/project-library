import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router-dom'
import router from './router'
import './index.css'
import ToastProvider from './components/ToastProvider'
import './index.css'

createRoot(document.getElementById('root')).render(
  <StrictMode>
 <ToastProvider>
      <RouterProvider router={router} />
    </ToastProvider>  
    </StrictMode>,
)
