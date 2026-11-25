// 순위 배지: 1~3위는 금·은·동 동그라미, 나머지는 숫자만 (11/25 #67 A 리뷰 2번)
// rank = 서버 ranking (공동 순위면 같은 숫자 → 1위가 2권이면 둘 다 금, 퀴즈 1·2)
// medal = 메달을 쓸 목록인지 (이달의 인기만. 대출 급상승은 안 씀, 퀴즈 4)
// 색만으로 구분하지 않게 메달 안에도 숫자, 화면 읽기는 "1위" (퀴즈 3)
const MEDAL_COLORS = {
  1: '#D9A521', // 금
  2: '#9EA3A8', // 은
  3: '#B87A4B', // 동
}

export default function RankBadge({ rank, medal = false, size = 24 }) {
  const color = medal ? MEDAL_COLORS[rank] : undefined

  if (!color) {
    return (
      <span
        className="inline-flex shrink-0 items-center justify-center font-bold text-[#212121]"
        style={{ minWidth: size, height: size, fontSize: Math.round(size * 0.62) }}
      >
        {rank}
        <span className="sr-only">위</span>
      </span>
    )
  }

  return (
    <span
      className="inline-flex shrink-0 items-center justify-center rounded-full font-bold text-white"
      style={{ width: size, height: size, backgroundColor: color, fontSize: Math.round(size * 0.55) }}
    >
      {rank}
      <span className="sr-only">위</span>
    </span>
  )
}
