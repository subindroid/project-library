import { useState } from 'react'
import { Link } from 'react-router-dom'
import { Lock } from 'lucide-react'
import ProfileAvatar from '../common/ProfileAvatar'
import LoginRequiredPopup from '../auth/LoginRequiredPopup'

// 별점 숫자 → 별 글자 (4 → ★★★★☆)
function toStars(rating) {
  return '★'.repeat(rating) + '☆'.repeat(5 - rating)
}

// 비회원 카드의 작성자 자리: 회색 동그라미 (누군지 모르게)
const GUEST_PROFILE = { type: 'NONE', color: '#E0E0E0', imageUrl: null }
// 말풍선 리뷰 (8.8, 12/1 밤): 왼쪽 프사 + 오른쪽 채운 말풍선 (메신저처럼 프사 쪽 위 모서리만 뾰족)
// 12/2: 회원·비회원 말풍선 폭·높이 똑같이 (이름·별 / 『제목』 / 리뷰 한 줄 ↔ 로그인 안내)
// (쪽지 모양도 해 봤는데 '서로의 책 이야기'라 말풍선이 테마에 더 맞아서 되돌림, 12/2 승은)
const ROW_CLASS = 'flex w-full items-start gap-2 text-left'
// 12/2 배치: 이름은 말풍선 밖 위(메신저처럼), 말풍선 안은 '한 말'(리뷰)이 주인공, 아래 작게 『제목』·별
const BUBBLE_CLASS = 'flex min-w-0 flex-col gap-1 rounded-2xl rounded-tl-[4px] bg-[#F2EADC] px-3.5 py-2.5'

// S1 홈 방금 올라온 리뷰 (API-BOOK-07 칸 이름 그대로: isbn13·title·authorName·authorProfile·rating·review)
// 누구에게나 칸을 보여 줌. 서버가 전체 리뷰 3개 미만이면 [] → 칸 숨김 (BOOK-05 ⑥)
// 비회원: 서버가 review·authorName·authorProfile을 null로 줌 → 그 카드는 가림 (11/25 결정 로그, #67 A 리뷰)
//   가릴지는 로그인 상태가 아니라 받은 데이터(review === null)로 정함
// key = id (reading_log 번호, #71 리뷰: 6.6에서 BOOK-07에 넣기로)
export default function RecentReviews({ reviews }) {
  const [popupOpen, setPopupOpen] = useState(false)
  if (reviews.length === 0) return null

  return (
    <section className="flex flex-col gap-3">
      <h2 className="font-['Gowun_Batang'] text-base font-bold text-[#4A3424]">서로의 책 이야기</h2>
      {reviews.map((item) => {
        const guest = item.review == null // 비회원이면 서버가 review·authorName·authorProfile을 null로 줌
        const body = (
          <>
            {/* 프사는 이름 줄과 위를 맞춤 (메신저처럼) */}
            <span className="mt-0.5 ml-1 shrink-0">
              <ProfileAvatar profile={guest ? GUEST_PROFILE : item.authorProfile} size={32} />
            </span>
            <div className="flex min-w-0 flex-1 flex-col gap-1">
              {/* 이름: 말풍선 밖 위 */}
              <p className="truncate pl-1 text-xs text-[#8B6B4A]">{guest ? '서로 회원' : item.authorName}</p>
              <div className={BUBBLE_CLASS}>
                {/* 한 말 = 리뷰 (비회원은 로그인 안내). 한 줄 → 회원·비회원 말풍선 높이 같음 */}
                {guest ? (
                  <p className="flex h-6 items-center gap-1 text-sm text-[#8B6B4A]">
                    <Lock size={13} aria-hidden="true" />
                    로그인하면 리뷰를 볼 수 있어요
                  </p>
                ) : (
                  <p className="truncate text-[15px] leading-6 text-[#2A1E16]">{item.review}</p>
                )}
                {/* 어떤 책에 대한 말인지: 작게 『제목』 + 별 */}
                <p className="flex items-center gap-2 text-xs text-[#8B6B4A]">
                  <span className="min-w-0 truncate font-['Gowun_Batang']">『{item.title}』</span>
                  <span className="shrink-0 text-[#C9A43A]">{toStars(item.rating)}</span>
                </p>
              </div>
            </div>
          </>
        )

        // 비회원: 누르면 로그인 필요 팝업 (S12-3은 회원 전용 주소라 보내면 홈으로 튕김) / 회원: S12-3
        return guest ? (
          <button
            key={item.id}
            type="button"
            onClick={() => setPopupOpen(true)}
            aria-label={`『${item.title}』 별점 ${item.rating}점 리뷰. 로그인하면 리뷰를 볼 수 있어요`}
            className={ROW_CLASS}
          >
            {body}
          </button>
        ) : (
          <Link key={item.id} to={`/books/${item.isbn13}/reviews`} className={ROW_CLASS}>
            {body}
          </Link>
        )
      })}

      {/* 로그인하면 지금 주소(홈)로 돌아옴 → 같은 칸에 진짜 리뷰가 보임 (#71 리뷰: '쓸' → '볼') */}
      <LoginRequiredPopup
        open={popupOpen}
        subject="책 리뷰는"
        action="볼"
        onClose={() => setPopupOpen(false)}
      />
    </section>
  )
}
