import { Star } from 'lucide-react'
import ProfileAvatar from '../common/ProfileAvatar'

const pad = (n) => String(n).padStart(2, '0')

// "2026-11-12T20:11:00+09:00" → "2026.11.12"
function formatDate(iso) {
  const d = new Date(iso)
  return `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())}`
}

// 별 5개 중 rating개 채움
function Stars({ rating }) {
  return (
    <span className="flex" aria-label={`별점 ${rating}점`}>
      {[1, 2, 3, 4, 5].map((n) => (
        <Star
          key={n}
          size={12}
          aria-hidden="true"
          className={n <= rating ? 'fill-[#C9A43A] text-[#C9A43A]' : 'text-[#D9CBB5]'}
        />
      ))}
    </span>
  )
}

// 리뷰 한 줄 (S12 · S12-3 공통) — 홈 '서로의 책 이야기'와 같은 말풍선 (8.8, 12/3)
// 왼쪽 프사 · 위에 이름 · 말풍선 안 리뷰(주인공) + 아래 작게 별·날짜. 내 리뷰는 옅은 붉은 말풍선 + [수정] [삭제]
// 탈퇴 회원은 서버가 이름을 "탈퇴한 회원"으로 바꿔서 줌
// authorProfile = { type, color, imageUrl } (ME-01 profile과 같은 모양, 수빈께 요청 중 11/23)
export default function ReviewItem({ review, mine, onEdit, onDelete, deleting }) {
  return (
    <li className="flex items-start gap-2 py-2">
      {/* authorProfile 없으면(탈퇴 회원 등) 호롱이 기본 */}
      <span className="mt-0.5 ml-1 shrink-0">
        <ProfileAvatar profile={review.authorProfile} size={32} />
      </span>
      <div className="flex min-w-0 flex-1 flex-col gap-1">
        <p className="truncate pl-1 text-xs text-[#8B6B4A]">{mine ? '내 리뷰' : review.authorName}</p>
        <div
          className={`flex min-w-0 flex-col gap-1 rounded-2xl rounded-tl-[4px] px-3.5 py-2.5 ${
            mine ? 'bg-[#F7E6DE]' : 'bg-[#F2EADC]'
          }`}
        >
          <p className="whitespace-pre-line text-[15px] leading-6 text-[#2A1E16]">{review.review}</p>
          <div className="flex items-center gap-2 text-xs text-[#8B6B4A]">
            <Stars rating={review.rating} />
            <span>{formatDate(review.createdAt)}</span>
            {mine && (
              <span className="ml-auto flex gap-3">
                <button type="button" onClick={onEdit} className="text-[#8B6B4A] underline">
                  수정
                </button>
                <button
                  type="button"
                  onClick={onDelete}
                  disabled={deleting}
                  className="text-[#8B6B4A] underline disabled:opacity-40"
                >
                  삭제
                </button>
              </span>
            )}
          </div>
        </div>
      </div>
    </li>
  )
}
