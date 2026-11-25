import { useState } from 'react'
import { BookOpen } from 'lucide-react'

// 책 표지 (S11 목록 · S12 상세 공통). 표지가 없거나 못 불러오면 기본 표지 (SB S11 ⑤ 예외)
// width = 폭(px), 높이는 책 비율(약 1 : 1.45)로
export default function BookCover({ src, width = 56 }) {
  const [failedSrc, setFailedSrc] = useState(null)
  const height = Math.round(width * 1.45)

  if (!src || failedSrc === src) {
    return (
      <div
        className="flex shrink-0 items-center justify-center rounded-md bg-tint text-[#9E9E9E]"
        style={{ width, height }}
      >
        <BookOpen size={Math.round(width * 0.4)} strokeWidth={1.5} aria-hidden="true" />
      </div>
    )
  }
  return (
    <img
      src={src}
      alt="" // 옆에 제목이 있어서 비움
      onError={() => setFailedSrc(src)}
      className="shrink-0 rounded-md object-cover"
      style={{ width, height }}
    />
  )
}
