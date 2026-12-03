import { useState } from 'react'

// 프로필 동그라미 (S8 ②, 나중에 S8-1 · 상단 작은 프로필에서도 씀, #56 리뷰 2)
// profile = /api/me 의 profile { type, color, imageUrl }
//   HORONGI: 배경색 + 기본 호롱이 그림 (12/3 승은 그림) / NONE: 배경색만
//   PHOTO · KAKAO: 사진. 못 불러오면 호롱이 기본 (SB S8 ② 예외, 퀴즈 7)
// size = 지름(px). 숫자가 바뀌는 크기라 Tailwind 대신 style로
const DEFAULT_COLOR = '#F1ECE2' // 색을 안 고른 사람 (index.css tint와 같은 색)

export default function ProfileAvatar({ profile, size = 56 }) {
  // 실패한 사진 주소를 기억 → 사진을 바꾸면(주소가 달라지면) 다시 시도
  const [failedUrl, setFailedUrl] = useState(null)
  const type = profile?.type ?? 'HORONGI'
  const imageUrl = profile?.imageUrl
  const showImage = (type === 'PHOTO' || type === 'KAKAO') && imageUrl && failedUrl !== imageUrl
  const background = profile?.color ?? DEFAULT_COLOR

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
        // 동그라미 안에서 조금 작게 (12/3 승은) → 배경색이 둘레로 보임
        <img src="/horongi/default.webp" alt="" aria-hidden="true" className="h-[78%] w-[78%] object-contain" />
      )}
    </div>
  )
}
