import { Link } from 'react-router-dom'
import { CalendarDays } from 'lucide-react'

// S1 홈 책 행사 요약. 0개여도 칸은 보여 줌. 누르면 S4
// 숫자 = 지금 진행 중인 행사(kind=EVENT, status=ONGOING)의 totalCount (11/25 결정 로그)
// count가 null이면(받는 중·실패) '-' (퀴즈 3: 홈에선 토스트 안 띄움, 0으로도 안 보여 줌)
export default function EventSummaryCard({ count }) {
  return (
    <Link
      to="/events"
      className="flex items-center justify-between rounded-xl border border-[#d9d9d9] bg-white px-4 py-4"
    >
      {/* TODO(디자인): 행사 카드 배너는 버튼형식이아니라 한줄크게 화면 좌우로는 다차도록 */}
      <span className="flex items-center gap-1.5 text-base font-bold text-[#212121]">
        <CalendarDays size={18} className="text-[#616161]" aria-hidden="true" />
        지금 진행 중인 책 행사 {count ?? '-'}개
      </span>
      <span className="text-sm text-[#616161]">보러 가기 ›</span>
    </Link>
  )
}
