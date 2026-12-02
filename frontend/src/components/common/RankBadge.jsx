// 순위 배지 (8.8, 12/1 밤 승은: 액자 밑 '작품 설명표' 느낌)
// 1~3위(medal 목록) = 남색 네모 도장 (버튼 남색, 안쪽 옅은 선. 빨강은 칩이 많이 써서 12/1 밤 남색으로), 나머지 = 한지 바탕 + 갈색 테두리 네모
// (11/25 #67 A 리뷰 2번: 1~3위 강조 / 그전엔 금·은·동 동그라미)
// rank = 서버 ranking (공동 순위면 같은 숫자 → 1위가 2권이면 둘 다 도장, 퀴즈 1·2)
// medal = 강조를 쓸 목록인지 (이달의 인기만. 대출 급상승은 안 씀, 퀴즈 4)
// tied = 같은 순위 책이 또 있으면 앞에 작게 "공동" (11/25)
// 색만으로 구분하지 않게 안에 숫자, 화면 읽기는 "공동 1위" / "1위" (퀴즈 3)
export default function RankBadge({ rank, medal = false, size = 24, tied = false }) {
  const stamp = medal && rank <= 3

  const badge = (
    <span
      className={`inline-flex shrink-0 items-center justify-center rounded-[2px] font-['Gowun_Batang'] font-bold ${
        stamp
          ? 'bg-[#2C4A7E] text-[#FFF8EE] shadow-[inset_0_0_0_1px_#1F3660,inset_0_0_0_2px_#2C4A7E,inset_0_0_0_3px_rgba(255,248,238,0.5)]'
          : 'border border-[#B9A88F] bg-[#FFFDF8] text-[#4A3424]'
      }`}
      style={{ minWidth: size, height: size, fontSize: Math.round(size * 0.55) }}
    >
      {rank}
      <span className="sr-only">위</span>
    </span>
  )

  if (!tied) return badge

  return (
    <span className="inline-flex shrink-0 items-center gap-0.5">
      <span className="text-[10px] font-medium text-[#8B6B4A]">공동</span>
      {badge}
    </span>
  )
}
