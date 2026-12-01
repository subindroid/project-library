import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'

// S1 홈 행사·프로그램 띠 (8.8, 12/1 승은 그림): 빨강 = 책 행사, 파랑 = 책 프로그램
// 6초마다 스르륵 바뀜 (두 장 겹쳐 두고 투명도만, 퀴즈 2)
// 띠 아래 탭 대신 그림 오른쪽 아래 작은 점 두 개 (12/1 승은: 띠만 깔끔하게). 점을 누르면 그 띠로
// 점은 링크 밖에 겹쳐 둠 (링크 안 버튼이면 점을 눌러도 S4로 가 버림, 퀴즈 4)
// 동작 줄이기 설정이면 저절로 안 넘김 → 점으로만 (퀴즈 6)
// 숫자 = 지금 진행 중(ONGOING) totalCount. null이면(받는 중·실패) '-' (홈에선 토스트 안 띄움)
const SLIDE_MS = 6000

const SLIDES = [
  { kind: 'EVENT', title: '책 행사', image: '/home/home-event.webp', to: '/events' },
  { kind: 'PROGRAM', title: '책 프로그램', image: '/home/home-program.webp', to: '/events?kind=PROGRAM' }, // S4는 kind를 읽음 (퀴즈 5)
]

const reduceMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches

export default function EventSummaryCard({ eventCount, programCount }) {
  const [index, setIndex] = useState(0) // 지금 보이는 띠
  const [auto] = useState(() => !reduceMotion()) // 저절로 넘길지 (홈 열 때 한 번만 봄)
  const [round, setRound] = useState(0) // 점을 누르면 +1 → 6초를 처음부터 다시 셈

  useEffect(() => {
    if (!auto) return
    const timer = setInterval(() => setIndex((i) => (i + 1) % SLIDES.length), SLIDE_MS)
    return () => clearInterval(timer) // 홈을 떠나거나 다시 셀 때 옛 타이머 끄기 (퀴즈 3)
  }, [auto, round])

  const choose = (i) => {
    setIndex(i)
    setRound((r) => r + 1)
  }

  const counts = { EVENT: eventCount, PROGRAM: programCount }
  const slide = SLIDES[index]

  return (
    // -mx-4: 홈 양옆 여백 밖으로 → 앱 양끝까지 / relative: 점 위치의 기준
    <div className="relative -mx-4">
      <Link to={slide.to} className="relative block aspect-[896/176] overflow-hidden">
        {/* 두 장을 늘 겹쳐 두고 지금 것만 보이게 → 겹치며 바뀌고 깜빡임 없음. 꾸밈 그림이라 alt 비움 */}
        {SLIDES.map((s, i) => (
          <img
            key={s.kind}
            src={s.image}
            alt=""
            className={`absolute inset-0 h-full w-full transition-opacity duration-700 ${
              i === index ? 'opacity-100' : 'opacity-0'
            }`}
          />
        ))}
        {/* 글자: 그림이 오른쪽에 모여 있어서 왼쪽에 */}
        <div className="absolute top-1/2 left-16 -translate-y-1/2 text-white">
          <p className="font-['Gowun_Dodum'] text-xl leading-tight">{slide.title}</p>
          <p className="mt-1 text-[11px] font-medium">지금 진행 중 {counts[slide.kind] ?? '-'}개 ›</p>
        </div>
      </Link>

      {/* 점 두 개: 그림 가운데 밑. 보이는 점은 6px, 누르는 자리는 손가락 크기(24px) */}
      <div className="absolute bottom-0.5 left-1/2 flex -translate-x-1/2" role="tablist" aria-label="행사 종류">
        {SLIDES.map((s, i) => (
          <button
            key={s.kind}
            type="button"
            role="tab"
            aria-selected={i === index}
            aria-label={s.title}
            onClick={() => choose(i)}
            className="flex h-6 w-6 items-center justify-center"
          >
            <span
              className={`h-1.5 w-1.5 rounded-full bg-white transition-opacity ${
                i === index ? 'opacity-100' : 'opacity-50'
              }`}
            />
          </button>
        ))}
      </div>
    </div>
  )
}
