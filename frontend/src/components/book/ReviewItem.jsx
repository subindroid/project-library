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
          size={14}
          aria-hidden="true"
          className={n <= rating ? 'fill-[#212121] text-[#212121]' : 'text-[#D9D9D9]'}
        />
      ))}
    </span>
  )
}

// 리뷰 한 줄 (S12 · S12-3 공통). 내 리뷰는 배경 + [삭제]
// 탈퇴 회원은 서버가 이름을 "탈퇴한 회원"으로 바꿔서 줌
// authorProfile = { type, color, imageUrl } (ME-01 profile과 같은 모양, 수빈께 요청 중 11/23)
export default function ReviewItem({ review, mine, onEdit, onDelete, deleting }) {
  return (
    <li className={`py-3 ${mine ? 'rounded-lg bg-tint px-3' : 'border-b border-[#EEEEEE] last:border-b-0'}`}>
      <div className="flex items-center justify-between gap-2">
        <div className="flex min-w-0 items-center gap-2">
          {/* authorProfile 없으면(탈퇴 회원 등) 호롱이 기본 */}
          <ProfileAvatar profile={review.authorProfile} size={28} />
          <span className="truncate text-sm font-medium text-[#212121]">{mine ? '내 리뷰' : review.authorName}</span>
          <Stars rating={review.rating} />
        </div>
        <span className="shrink-0 text-xs text-[#9E9E9E]">{formatDate(review.createdAt)}</span>
      </div>
      <p className="mt-1 whitespace-pre-line text-sm text-[#616161]">{review.review}</p>
      {mine && (
        <div className="mt-1 flex gap-3">
          <button type="button" onClick={onEdit} className="text-xs text-[#9E9E9E] underline">
            수정
          </button>
          <button
            type="button"
            onClick={onDelete}
            disabled={deleting}
            className="text-xs text-[#9E9E9E] underline disabled:opacity-40"
          >
            삭제
          </button>
        </div>
      )}
    </li>
  )
}
