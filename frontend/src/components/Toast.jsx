import { useEffect } from 'react'

// 공통 토스트 (피그마 O-fav · O-finding 등 같은 모양)
export default function Toast({ open, message, onClose, duration = 2500 }) {
  useEffect(() => {
    if (!open) return
    const timer = setTimeout(onClose, duration)
    return () => clearTimeout(timer)
  }, [open, duration, onClose])

  if (!open) return null

  return (
    <div className="fixed bottom-20 left-1/2 z-50 -translate-x-1/2 rounded-[10px] bg-[#212121] px-[18px] py-3 text-[13px] text-white">
      {message}
    </div>
  )
}