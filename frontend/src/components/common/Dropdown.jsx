import { ChevronDown } from 'lucide-react'

// 드롭다운 (S2 ④ 요일·시간·구, S11 ③④ 연령대·성별, S9, 관리자 공통). options = [{ value, label }]
// 브라우저 기본 화살표는 칸 끝에 딱 붙어서 끄고(appearance-none), 선 아이콘을 조금 띄워서 그림 (11/23)
// 모양 (8.8, 12/1 승은 A+B): 한지 바탕 + 갈색 테두리(안 고른 칩과 같음) + 왼쪽 붉은 띠(단청 포인트), 글자 고운바탕
// className = 폭 바꾸기용 (기본: 남는 폭을 나눠 가짐). 높이는 칩과 같은 h-9 (12/2 피드백: 칩과 크기 통일)
export default function Dropdown({ label, value, options, onChange, className = 'min-w-0 flex-1' }) {
  return (
    <div className={`relative ${className}`}>
      <select
        aria-label={label}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="h-9 w-full appearance-none rounded-[2px] border border-l-[3px] border-[#B9A88F] border-l-[#A8352A] bg-[#FFFDF8] pr-8 pl-3 font-['Gowun_Batang'] text-sm text-[#4A3424]"
      >
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      {/* 아이콘이 클릭을 가로채지 않게 pointer-events-none → 아이콘을 눌러도 드롭다운이 열림 */}
      <ChevronDown
        size={16}
        className="pointer-events-none absolute top-1/2 right-2.5 -translate-y-1/2 text-[#8B6B4A]"
        aria-hidden="true"
      />
    </div>
  )
}
