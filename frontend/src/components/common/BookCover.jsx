import { useState } from 'react'
import { BookOpen } from 'lucide-react'

// 책 표지 (S11 목록 · S12 상세 · 홈 책 칸 공통). 표지가 없거나 못 불러오면 기본 표지 (SB S11 ⑤ 예외)
// width = 폭(px), 높이는 책 비율(약 1 : 1.45)로
// width = 'fill'이면 칸 폭에 꽉 채움 (홈 3칸처럼 폭이 화면마다 다를 때, 11/25)
// framed = 갈색 액자를 씌움 (8.8, 12/1 승은 그림 266×364). 액자 안에선 모서리를 각지게 (둥글면 액자 안쪽에 틈이 보임)
const FRAME_SRC = '/home/home-frame.webp'
const IN_FRAME_STYLE = { width: '100%', aspectRatio: '100 / 145' } // 액자 구멍 폭에 꽉 채움

export default function BookCover({ src, width = 56, framed = false }) {
  const [failedSrc, setFailedSrc] = useState(null)
  const fill = width === 'fill'
  const sizeStyle = fill ? { width: '100%', aspectRatio: '100 / 145' } : { width, height: Math.round(width * 1.45) }
  const iconSize = fill ? 32 : Math.round(width * 0.4)
  const coverStyle = framed ? IN_FRAME_STYLE : sizeStyle
  const corner = framed ? '' : 'rounded-md'

  const cover =
    !src || failedSrc === src ? (
      <div
        className={`flex shrink-0 items-center justify-center bg-tint text-[#9E9E9E] ${corner}`}
        style={coverStyle}
      >
        <BookOpen size={iconSize} strokeWidth={1.5} aria-hidden="true" />
      </div>
    ) : (
      <img
        src={src}
        alt="" // 옆에 제목이 있어서 비움
        onError={() => setFailedSrc(src)}
        className={`shrink-0 object-cover ${corner}`}
        style={coverStyle}
      />
    )

  if (!framed) return cover

  // 액자: 칸 비율 = 액자 그림. 표지는 구멍 자리(가로 3.8% · 세로 2.8% 안쪽), 넘치는 아래쪽은 잘라 냄
  // 액자 그림은 위에 덮고, 꾸밈이라 alt 비움 + 누르기 안 막음
  const frameStyle = fill
    ? { width: '100%', aspectRatio: '266 / 364' }
    : { width, height: Math.round((width * 364) / 266) }
  return (
    <div className="relative shrink-0" style={frameStyle}>
      {/* 표지를 구멍보다 조금 크게 → 액자 테두리 밑으로 살짝 들어가서 손그림 테두리와의 틈이 안 보임 */}
      <div className="absolute inset-x-[2.5%] inset-y-[1.8%] overflow-hidden bg-white">{cover}</div>
      <img src={FRAME_SRC} alt="" className="pointer-events-none absolute inset-0 h-full w-full" />
    </div>
  )
}
