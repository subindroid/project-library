import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Lock } from 'lucide-react'
import ProfileAvatar from '../ProfileAvatar'
import LoginRequiredPopup from '../LoginRequiredPopup'

// 별점 숫자 → 별 글자 (4 → ★★★★☆)
function toStars(rating) {
  return '★'.repeat(rating) + '☆'.repeat(5 - rating)
}

// 비회원 카드의 작성자 자리: 회색 동그라미 (누군지 모르게, 퀴즈 4)
const GUEST_PROFILE = { type: 'NONE', color: '#E0E0E0', imageUrl: null }
const CARD_CLASS = 'flex flex-col gap-1 rounded-xl border border-[#d9d9d9] bg-white px-4 py-3 text-left'

// S1 홈 방금 올라온 리뷰. 누구에게나 칸을 보여 줌, 리뷰가 없으면 칸을 숨김
// 비회원: 서버(BOOK-07)가 리뷰 글·작성자를 null로 줌 → 그 카드는 가림 (11/25 결정 로그, #67 A 리뷰)
//   가릴지는 로그인 상태가 아니라 받은 데이터(content === null)로 정함 (퀴즈 1)
export default function RecentReviews({ reviews }) {
  const [popupOpen, setPopupOpen] = useState(false)
  if (reviews.length === 0) return null

  return (
    <section className="flex flex-col gap-2">
      <h2 className="text-base font-bold text-[#212121]">방금 올라온 리뷰</h2>
      {reviews.map((review) =>
        review.content == null ? (
          // 비회원 카드: 별점·책 제목만 + 회색 가짜 줄 + 안내. 누르면 로그인 필요 팝업 (퀴즈 3)
          // (S12-3은 회원 전용 주소라 보내면 홈으로 튕김)
          <button
            key={review.id}
            type="button"
            onClick={() => setPopupOpen(true)}
            aria-label={`『${review.bookTitle}』 별점 ${review.rating}점 리뷰. 로그인하면 리뷰를 볼 수 있어요`}
            className={CARD_CLASS}
          >
            <div className="flex items-center gap-2">
              <ProfileAvatar profile={GUEST_PROFILE} size={24} />
              <p className="text-sm font-bold text-[#212121]">서로 회원 {toStars(review.rating)}</p>
            </div>
            <p className="truncate text-sm text-[#616161]">『{review.bookTitle}』</p>
            {/* 글이 있던 자리 모양만 (꾸밈이라 화면 읽기 프로그램은 안 읽음, 퀴즈 2) */}
            <div className="mt-1 flex flex-col gap-1.5" aria-hidden="true">
              <span className="h-2.5 w-full rounded-full bg-[#EEEEEE]" />
              <span className="h-2.5 w-2/3 rounded-full bg-[#EEEEEE]" />
            </div>
            <p className="mt-1 flex items-center gap-1 text-xs text-[#616161]">
              <Lock size={12} aria-hidden="true" />
              로그인하면 리뷰를 볼 수 있어요
            </p>
          </button>
        ) : (
          // 회원 카드: 지금과 같음 → 누르면 S12-3
          <Link key={review.id} to={`/books/${review.isbn}/reviews`} className={CARD_CLASS}>
            {/* TODO(디자인): 날짜 넣을지 */}
            {/* 쓴 사람 프사 (authorProfile, 없으면 호롱이 기본. 수빈께 BOOK-07에도 요청 중 11/23) */}
            <div className="flex items-center gap-2">
              <ProfileAvatar profile={review.authorProfile} size={24} />
              <p className="text-sm font-bold text-[#212121]">
                {review.nickname} {toStars(review.rating)}
              </p>
            </div>
            <p className="truncate text-sm text-[#616161]">
              『{review.bookTitle}』 · {review.content}
            </p>
          </Link>
        ),
      )}

      {/* 로그인하면 지금 주소(홈)로 돌아옴 → 같은 칸에 진짜 리뷰가 보임 */}
      <LoginRequiredPopup open={popupOpen} subject="리뷰 보기는" onClose={() => setPopupOpen(false)} />
    </section>
  )
}
