import { useNavigate } from 'react-router-dom'
import { ChevronLeft } from 'lucide-react'
import Signboard from './Signboard'
import GiwaStrip from './GiwaStrip'

// 공통 상단: ← 뒤로 + 가운데 제목 (SB 각 화면 ①)
// onBack(선택): ←를 눌렀을 때 할 일 (예: S13-1 "나갈까요?" 팝업). 없으면 그냥 뒤로
// 휴대폰·브라우저 자체 뒤로 가기는 웹에서 막기 어려워서 이 ←에만 붙음
// signboard = 제목을 현판으로 (8.8, 큰 구역만: S2 도서관 찾기)
export default function PageHeader({ title, onBack, signboard = false }) {
  const navigate = useNavigate()

  return (
    <header className="relative flex h-14 items-center justify-center border-b border-[#EEEEEE]">
      {signboard && <GiwaStrip size={56} className="absolute inset-x-0 top-1/2 -translate-y-1/2" />}
      <button
        type="button"
        onClick={onBack ?? (() => navigate(-1))}
        aria-label="뒤로"
        className={`absolute left-2 flex h-11 w-11 items-center justify-center ${signboard ? 'text-[#FFF8EE] drop-shadow-[0_1px_1px_rgba(0,0,0,0.5)]' : 'text-[#212121]'}`}
      >
        <ChevronLeft size={24} aria-hidden="true" />
      </button>
      {signboard ? <Signboard>{title}</Signboard> : <h1 className="font-['Gowun_Batang'] text-base font-bold text-[#4A3424]">{title}</h1>}
    </header>
  )
}
