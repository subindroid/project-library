import { createContext, useContext } from 'react'

// 앱 전체가 같이 쓰는 토스트 서랍
export const ToastContext = createContext(null)

// 화면에서 const showToast = useToast() 로 꺼내 쓰는 손잡이
export function useToast() {
  return useContext(ToastContext)
}
