import { useState } from 'react'
import { BookOpen } from 'lucide-react'

// 책 표지 (S11 목록 · S12 상세 · 홈 책 칸 공통). 표지가 없거나 못 불러오면 기본 표지 (SB S11 ⑤ 예외)
// width = 폭(px), 높이는 책 비율(약 1 : 1.45)로
// width = 'fill'이면 칸 폭에 꽉 채움 (홈 3칸처럼 폭이 화면마다 다를 때, 11/25)
export default function BookCover({ src, width = 56 }) {
  const [failedSrc, setFailedSrc] = useState(null)
  const fill = width === 'fill'
  const sizeStyle = fill ? { width: '100%', aspectRatio: '100 / 145' } : { width, height: Math.round(width * 1.45) }
  const iconSize = fill ? 32 : Math.round(width * 0.4)

  if (!src || failedSrc === src) {
    return (
      <div
        className="flex shrink-0 items-center justify-center rounded-md bg-tint text-[#9E9E9E]"
        style={sizeStyle}
      >
        <BookOpen size={iconSize} strokeWidth={1.5} aria-hidden="true" />
      </div>
    )
  }
  return (
    <img
      src={src}
      alt="" // 옆에 제목이 있어서 비움
      onError={() => setFailedSrc(src)}
      className="shrink-0 rounded-md object-cover"
      style={sizeStyle}
    />
  )
}
