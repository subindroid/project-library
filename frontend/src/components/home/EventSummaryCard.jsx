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
  { kind: 'EVENT', title: '책 행사', image: '/home/home-event.webp', to: '/events', mark: '#C9443E', bg: '#FA7C60' },
  { kind: 'PROGRAM', title: '책 프로그램', image: '/home/home-program.webp', to: '/events?kind=PROGRAM', mark: '#3D5E9C', bg: '#4F87C6' },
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
 <div className="relative">
      {/* z-10: 책갈피보다 앞 → 책갈피 아랫부분을 가려서 꽂힌 것처럼. 바탕색: 그림 위아래 얇은 투명 줄 메우기 */}
      <Link
        to={slide.to}
        className="relative z-10 block aspect-[896/176] overflow-hidden rounded-xl transition-colors duration-700"
        style={{ background: slide.bg }}
      >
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
        {/* 글자: 히어로 카드와 같은 모양 (위 작은 줄 + 아래 큰 줄, 숫자만 굵게, 12/1 승은) */}
        {/* 그림이 오른쪽에 모여 있어서 왼쪽에. 옅은 그림자로 빨강 바탕에서도 잘 보이게 */}
        <div className="absolute top-1/2 left-12 -translate-y-1/2 font-['Gowun_Dodum'] leading-tight whitespace-nowrap text-[#FFF8EE] [text-shadow:0_1px_3px_rgba(20,8,0,0.45)]">
          <p className="mb-px text-xs opacity-85">지금 진행 중인</p>
          <p className="text-[15px]">
            {slide.title}{' '}
            <span className="ml-0.5 text-xl font-bold">{counts[slide.kind] ?? '-'}</span>개
            <span className="ml-1.5 inline-block align-[-2px] text-2xl leading-none font-bold" aria-hidden="true">
              ›
            </span>
          </p>
        </div>
      </Link>

      {/* 책갈피 두 개: 카드 뒤에 꽂혀서 윗부분만 보임, 색만으로 구분 (12/1 승은 그림) */}
      {/* bottom-[calc(100%-8px)]: 아래 8px은 카드 뒤로 들어가 가려짐. 왼쪽 위 = 히어로 호롱이와 안 겹침 */}
      <div className="absolute bottom-[calc(100%-8px)] left-6 z-0 flex items-end gap-1.5" role="tablist" aria-label="행사 종류">
        {SLIDES.map((s, i) => (
          <button
            key={s.kind}
            type="button"
            role="tab"
            aria-selected={i === index}
            aria-label={s.title}
            onClick={() => choose(i)}
            className="flex w-6 items-end"
          >
            <span
              className="block w-full transition-all duration-300"
              // 위쪽 끝을 V자로 파냄 (12/1 승은: 책갈피 리본 모양). 파인 만큼 조금 길게
              style={{
                background: s.mark,
                height: i === index ? 24 : 18,
                clipPath: 'polygon(0 0, 50% 6px, 100% 0, 100% 100%, 0 100%)',
              }}
            />
          </button>
        ))}
      </div>
    </div>
  )
}
