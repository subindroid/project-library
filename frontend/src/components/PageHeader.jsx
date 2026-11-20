import { useNavigate } from 'react-router-dom'
import { ChevronLeft } from 'lucide-react'

// 공통 상단: ← 뒤로 + 가운데 제목 (SB 각 화면 ①)
export default function PageHeader({ title }) {
  const navigate = useNavigate()

  return (
    <header className="relative flex h-14 items-center justify-center border-b border-[#EEEEEE]">
      <button
        type="button"
        onClick={() => navigate(-1)}
        aria-label="뒤로"
        className="absolute left-2 flex h-11 w-11 items-center justify-center text-[#212121]"
      >
        <ChevronLeft size={24} aria-hidden="true" />
      </button>
      <h1 className="text-base font-bold text-[#212121]">{title}</h1>
    </header>
  )
}
