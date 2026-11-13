import { Link } from 'react-router-dom'

// S1 홈 추천 카드 → 누구나 S9-0 추천 시작으로 (노출 정책: 홈 추천 카드도 S9-0으로)
// 비회원 안내는 S9-0이 [로그인하고 추천 받기]로 맡음 → 여기서 로그인 팝업 안 띄움 (리뷰 #6)
export default function RecommendCard() {
  return (
    <Link
      to="/recommend"
      className="flex flex-col gap-1 rounded-xl border border-[#d9d9d9] bg-white px-4 py-4 text-left"
    >
      <span className="text-base font-bold text-[#212121]">내 취향에 맞는 책, 갈 수 있는 도서관에서</span>
      <span className="text-sm text-[#616161]">질문 4개로 추천 받기 →</span>
    </Link>
  )
}
