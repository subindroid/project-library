import { ChevronDown } from 'lucide-react'

// 드롭다운 (S2 ④ 요일·시간·구, S11 ③④ 연령대·성별 공통). options = [{ value, label }]
// 브라우저 기본 화살표는 칸 끝에 딱 붙어서 끄고(appearance-none), 선 아이콘을 조금 띄워서 그림 (11/23)
export default function Dropdown({ label, value, options, onChange }) {
  return (
    <div className="relative min-w-0 flex-1">
      <select
        aria-label={label}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="h-10 w-full appearance-none rounded-lg border border-[#D9D9D9] bg-white pr-8 pl-3 text-sm text-[#212121]"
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
        className="pointer-events-none absolute top-1/2 right-2.5 -translate-y-1/2 text-[#616161]"
        aria-hidden="true"
      />
    </div>
  )
}
