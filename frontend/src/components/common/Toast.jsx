import { useEffect, useRef } from 'react'

// 공통 토스트 (피그마 O-fav · O-finding 등 같은 모양)
// onClose는 ref에 담아 두고 불러서, 부모가 다시 그려져도 타이머가 처음부터 다시 시작하지 않음
export default function Toast({ open, message, onClose, duration = 2500 }) {
  const onCloseRef = useRef(onClose)

  useEffect(() => {
    onCloseRef.current = onClose
  }, [onClose])

  useEffect(() => {
    if (!open) return
    const timer = setTimeout(() => onCloseRef.current?.(), duration)
    return () => clearTimeout(timer)
  }, [open, duration])

  if (!open) return null

  return (
    <div className="fixed bottom-20 left-1/2 z-50 -translate-x-1/2 rounded-[10px] bg-[#212121] px-[18px] py-3 text-[13px] text-white">
      {message}
    </div>
  )
}
