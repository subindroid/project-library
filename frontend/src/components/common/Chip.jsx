// 켜짐/꺼짐 칩 (S2 ③ 빠른 필터, S4 ①②③ 행사 칩, S11·S14·S9·홈 책 탭 공통)
// 모양 (8.8, 12/1 승은 1번 '낙관'): 고르면 붉은 도장(현판 테두리와 같은 색, 안쪽에 옅은 선 한 줄)
// 안 고르면 한지 바탕 + 얇은 갈색 테두리. 켜짐에도 테두리 1px을 둬서 눌러도 폭이 안 변함 (12/3: 눌렀더니 칩 줄이 들썩임). 모서리는 현판·액자처럼 거의 각지게
// className = 자리 맞춤용 (예: 행사 칩 격자에서 칸 꽉 채우기 w-full)
export default function Chip({ on, onClick, disabled = false, className = '', children }) {
  return (
    <button
      type="button"
      onClick={onClick}
      disabled={disabled}
      aria-pressed={on}
      className={`h-9 shrink-0 whitespace-nowrap rounded-[3px] px-3 font-['Gowun_Batang'] text-sm transition-colors disabled:opacity-60 ${className} ${
        on
          ? 'border border-[#8C2A20] bg-[#A8352A] text-[#FFF8EE] shadow-[inset_0_0_0_1px_#8C2A20,inset_0_0_0_3px_#A8352A,inset_0_0_0_4px_rgba(255,248,238,0.5)]'
          : 'border border-[#B9A88F] bg-[#FFFDF8] text-[#4A3424]'
      }`}
    >
      {children}
    </button>
  )
}
