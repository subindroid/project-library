import { useState } from 'react'
import { Lamp } from 'lucide-react'

// 프로필 동그라미 (S8 ②, 나중에 S8-1 · 상단 작은 프로필에서도 씀, #56 리뷰 2)
// profile = /api/me 의 profile { type, color, imageUrl }
//   HORONGI: 배경색 + 호롱이 (그림 전이라 등불 아이콘) / NONE: 배경색만
//   PHOTO · KAKAO: 사진. 못 불러오면 호롱이 기본 (SB S8 ② 예외, 퀴즈 7)
// size = 지름(px). 숫자가 바뀌는 크기라 Tailwind 대신 style로
const DEFAULT_COLOR = '#F1ECE2' // 색을 안 고른 사람 (index.css tint와 같은 색)
const DARK_COLORS = ['#4A4A4A'] // 9색 중 '검' → 아이콘을 흰색으로

export default function ProfileAvatar({ profile, size = 56 }) {
  // 실패한 사진 주소를 기억 → 사진을 바꾸면(주소가 달라지면) 다시 시도
  const [failedUrl, setFailedUrl] = useState(null)
  const type = profile?.type ?? 'HORONGI'
  const imageUrl = profile?.imageUrl
  const showImage = (type === 'PHOTO' || type === 'KAKAO') && imageUrl && failedUrl !== imageUrl
  const background = profile?.color ?? DEFAULT_COLOR
  const iconColor = DARK_COLORS.includes(background.toUpperCase()) ? '#FFFFFF' : '#616161'

  return (
    <div
      className="flex shrink-0 items-center justify-center overflow-hidden rounded-full"
      style={{ width: size, height: size, backgroundColor: showImage ? '#EEEEEE' : background }}
    >
      {showImage && (
        // 옆에 닉네임이 있어서 그림 설명은 비움 (alt="")
        <img src={imageUrl} alt="" onError={() => setFailedUrl(imageUrl)} className="h-full w-full object-cover" />
      )}
      {!showImage && type !== 'NONE' && (
        // TODO(디자인): 호롱이 그림이 생기면 등불 아이콘 자리에
        <Lamp size={Math.round(size * 0.5)} strokeWidth={1.6} color={iconColor} aria-hidden="true" />
      )}
    </div>
  )
}
