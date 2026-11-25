import { useEffect, useState } from 'react'
import { X } from 'lucide-react'

// 그림 크게 보기 (화면 가득 어두운 바탕 + 그림). S5 행사 포스터 · S12 책 표지 공통 (11/25)
// 닫기: ✕ · 바탕 누르기 · Esc. 열려 있는 동안 뒤 화면 스크롤 막음
// src = 크게 볼 그림, fallbackSrc = 그게 안 열리면 대신 쓸 그림(작은 표지 등)
export default function ImageZoom({ src, fallbackSrc, alt, onClose }) {
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    const onKey = (e) => {
      if (e.key === 'Escape') onClose()
    }
    document.addEventListener('keydown', onKey)
    const prevOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = prevOverflow // 닫으면 원래대로
    }
  }, [onClose])

  const shown = failed && fallbackSrc ? fallbackSrc : src

  return (
    // 어두운 바탕 아무 데나 누르면 닫힘
    <div
      role="dialog"
      aria-modal="true"
      aria-label={alt}
      onClick={onClose}
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/85 p-4"
    >
      <img
        src={shown}
        alt={alt}
        onError={() => setFailed(true)}
        className="max-h-full max-w-full object-contain"
      />
      <button
        type="button"
        aria-label="닫기"
        onClick={onClose}
        className="absolute right-3 top-3 flex h-11 w-11 items-center justify-center rounded-full bg-black/50 text-white"
      >
        <X size={22} aria-hidden="true" />
      </button>
    </div>
  )
}
