// 켜짐/꺼짐 칩 (S2 ③ 빠른 필터, S4 ①②③ 행사 칩 공통)
export default function Chip({ on, onClick, disabled = false, children }) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      aria-pressed={on}
      className={`h-9 rounded-full px-3 text-sm disabled:opacity-60 ${
        on ? 'bg-[#212121] text-white' : 'border border-[#D9D9D9] bg-white text-[#212121]'
      }`}
    >
      {children}
    </button>
  )
}
