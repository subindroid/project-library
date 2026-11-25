import { useCallback, useState } from 'react'
import Toast from './Toast'
import { ToastContext } from '../../context/ToastContext'

// 앱 맨 위에서 감싸 두면, 어느 화면에서든 showToast('문구') 한 줄로 토스트를 띄움
export default function ToastProvider({ children }) {
  const [toast, setToast] = useState(null) // { id, message } 또는 null

  const showToast = useCallback((message) => {
    setToast({ id: Date.now(), message })
  }, [])

  const closeToast = useCallback(() => setToast(null), [])

  return (
    <ToastContext.Provider value={showToast}>
      {children}
      {toast && <Toast key={toast.id} open message={toast.message} onClose={closeToast} />}
    </ToastContext.Provider>
  )
}
