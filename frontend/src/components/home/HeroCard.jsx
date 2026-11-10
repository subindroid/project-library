import { Link } from 'react-router-dom'

// S1 홈 큰 상자: 창밖 하늘(시간대별) + 호롱이 + 지금 열려 있는 도서관 수. 누르면 S2
export default function HeroCard({ openCount, baseDate }) {
  return (
    <Link
      to="/libraries"
      className="flex h-60 flex-col items-center justify-end gap-2 rounded-2xl bg-[#eeeeee] px-4 pb-5 text-center"
    >
      {/* TODO(디자인): 배경을 시간대별 창밖 하늘 그림으로, 동그라미를 호롱이 그림으로 */}
      <div className="flex h-14 w-14 items-center justify-center rounded-full bg-[#dddddd] text-2xl">🕯️</div>
      <p className="text-lg font-bold text-[#212121]">
        📍 내 주변 지금 열려 있는 도서관 {openCount ?? '-'}곳 ›
      </p>
      <p className="text-xs text-[#9e9e9e]">내 위치 기준 (거부하면 서울 전체) · 운영시간 {baseDate} 기준</p>
    </Link>
  )
}
