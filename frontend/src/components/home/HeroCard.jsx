import './HeroCard.css'
import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { getTimeSlot } from '../../utils/timeSlot'

const CANVAS_W = 832 // 그림판 폭 (승은 그림 832×480)
// 그림판 px → 카드 폭 비율 (cqw). 예: 416px → 50cqw
const u = (px) => `${(px * 100) / CANVAS_W}cqw`
const WINDOW_RIGHT = 470 // 창 오른쪽 끝 (그림판 기준). 구름이 여기서 들어와서 왼쪽으로 나감

// 구름 5조각: 그림판 위치·폭, 한 바퀴 기본 시간(초). 조각마다 따로 흘러감
const CLOUDS = [
  { left: 33, top: 148, width: 29, duration: 70 },
  { left: 252, top: 42, width: 56, duration: 55 },
  { left: 113, top: 162, width: 78, duration: 80 },
  { left: 21, top: 19, width: 193, duration: 120 },
  { left: 244, top: 81, width: 214, duration: 100 },
]

// 잎 5장: 위치·폭, 떨어지는 기본 시간(초), 도는 시간(초), 옆으로(dx)·아래로(dy) 가는 거리(그림판 px)
const LEAVES = [
  { left: 307, top: 5, width: 21, duration: 11, spin: 3.1, dx: -60, dy: 300 },
  { left: 22, top: 44, width: 13, duration: 9, spin: 2.6, dx: 40, dy: 260 },
  { left: 105, top: 144, width: 37, duration: 13, spin: 3.6, dx: -80, dy: 240 },
  { left: 362, top: 265, width: 34, duration: 10, spin: 2.9, dx: -50, dy: 160 },
  { left: 76, top: 285, width: 22, duration: 12, spin: 3.3, dx: 30, dy: 140 },
]

const SLOTS = ['dawn', 'morning', 'day', 'dusk', 'night']
// 호롱이 자리: 왼쪽 위(반전) · 오른쪽 위 · 오른쪽 아래 중 하나 (11/24 승은: 왼쪽 아래는 글자와 겹쳐서 뺌)
const CORNERS = ['TL', 'TR', 'BR']
const BUBBLE_MS = 5000 // 말풍선은 5초 뒤 저절로 닫힘 (SB S1)

// 범위 안 아무 숫자 (min 이상 max 미만)
const rand = (min, max) => min + Math.random() * (max - min)

// 홈을 열 때마다 움직임을 조금씩 다르게 (한 번 정하면 그 화면에선 그대로)
// 구름: 속도만 ±20%. 시작 자리는 그림에 그린 자리 그대로라 처음 화면은 늘 승은 그림과 같음
// 잎: 떨어지는 속도·시작 시각·도는 속도·옆으로 가는 거리를 섞음. 가끔 반대쪽으로도 날림
function makeMotion() {
  return {
    clouds: CLOUDS.map((c) => ({ ...c, duration: c.duration * rand(0.8, 1.2) })),
    leaves: LEAVES.map((leaf) => ({
      ...leaf,
      duration: leaf.duration * rand(0.8, 1.25),
      delay: -rand(0, 12),
      spin: leaf.spin * rand(0.8, 1.2),
      dx: leaf.dx * rand(0.6, 1.4) * (Math.random() < 0.3 ? -1 : 1),
    })),
  }
}

// 지금 시간대. 개발 중엔 주소에 ?slot=night 처럼 붙이면 그 시간대로 확인 가능
function pickSlot() {
  const forced = new URLSearchParams(window.location.search).get('slot')
  if (import.meta.env.DEV && SLOTS.includes(forced)) return forced
  return getTimeSlot(new Date().getHours())
}

const pickCorner = () => CORNERS[Math.floor(Math.random() * CORNERS.length)]

// 창밖 그림: 하늘 → 구름 → 산 → 덤불 → 나뭇가지 → 잎 → 방(창틀·책장). 방 그림이 창 밖을 가려 줌
// 구름·산·덤불·가지·잎은 시간대마다 색을 맞춘 그림 (스플래시와 같은 값), 방은 하나로 같이 씀
function HeroArt({ slot }) {
  // Math.random은 그릴 때마다 부르면 안 돼서(lint purity) 처음 한 번만 useState로 정함
  const [motion] = useState(makeMotion)
  const img = (name) => `/hero/${slot}/${name}.webp`

  return (
    <div className="hero-art" aria-hidden="true">
      <img src={img('sky')} alt="" style={{ left: 0, top: 0, width: '100cqw' }} />

      {motion.clouds.map((c, i) => {
        const from = WINDOW_RIGHT - c.left // 창 오른쪽 끝에서 시작
        const to = -(c.left + c.width) // 왼쪽 밖으로 완전히 나갈 때까지
        // 처음 화면에선 그림에 그린 자리에서 시작하도록, 한 바퀴 중 그만큼 앞당김
        const delay = -(from / (from - to)) * c.duration
        return (
          <img
            key={i}
            src={img(`cloud${i}`)}
            alt=""
            className="hero-cloud"
            style={{
              left: u(c.left),
              top: u(c.top),
              width: u(c.width),
              '--s': u(from),
              '--e': u(to),
              animationDuration: `${c.duration}s`,
              animationDelay: `${delay}s`,
            }}
          />
        )
      })}

      <img src={img('mountains')} alt="" style={{ left: 0, top: u(233), width: u(488) }} />
      <img src={img('bushes')} alt="" style={{ left: 0, top: u(230), width: u(484) }} />
      <img src={img('branch')} alt="" className="hero-branch" style={{ left: 0, top: 0, width: u(331) }} />

      {motion.leaves.map((leaf, i) => (
        <div
          key={i}
          className="hero-leaf"
          style={{
            left: u(leaf.left),
            top: u(leaf.top),
            '--dx': u(leaf.dx),
            '--dy': u(leaf.dy),
            animationDuration: `${leaf.duration}s`,
            animationDelay: `${leaf.delay}s`,
          }}
        >
          <img src={img(`leaf${i}`)} alt="" style={{ width: u(leaf.width), animationDuration: `${leaf.spin}s` }} />
        </div>
      ))}

      <img src="/hero/common/room.webp" alt="" style={{ left: 0, top: 0, width: '100cqw' }} />
    </div>
  )
}

// 호롱이: 탭 → 말풍선 "오늘은 『○○』 어때요? ›" → 말풍선 탭 → S12 (SB S1)
// 닫힘: 호롱이 다시 탭 · 다른 곳 탭 · 5초
// book = { isbn13, title } (홈이 넘겨줌). 아직 없으면(받는 중) 말풍선이 안 열림
function Horongi({ corner, book }) {
  const [open, setOpen] = useState(false)
  const boxRef = useRef(null)

  // 열려 있는 동안만: 5초 타이머 + 바깥을 누르면 닫기
  useEffect(() => {
    if (!open) return
    const timer = setTimeout(() => setOpen(false), BUBBLE_MS)
    const onDown = (e) => {
      if (!boxRef.current?.contains(e.target)) setOpen(false)
    }
    document.addEventListener('pointerdown', onDown)
    return () => {
      clearTimeout(timer)
      document.removeEventListener('pointerdown', onDown)
    }
  }, [open])

  return (
    <div ref={boxRef}>
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-label="호롱이: 오늘의 책 보기"
        aria-expanded={open}
        className={`horongi ${corner}`}
      >
        <span className="glow" />
        <span className="body">
          <img src="/hero/horongi/out.webp" alt="" className="flame-out" />
          <img src="/hero/horongi/inn.webp" alt="" className="flame-in" />
          <img src="/hero/horongi/face.webp" alt="" />
          <img src="/hero/horongi/eye.webp" alt="" className="eye" />
        </span>
      </button>
      {open && book && (
        <Link to={`/books/${book.isbn13}`} className={`horongi-bubble ${corner}`}>
          오늘은 『{book.title}』 어때요? ›
        </Link>
      )}
    </div>
  )
}

// S1 홈 큰 상자: 창밖 그림(시간대별) + 호롱이 + 지금 열려 있는 도서관 수 (11/24 승은)
// - 아래 띠(카드 아래 약 1/3) 전체가 S2로 (11/25 #67 A 리뷰 → A안)
//   위쪽 그림은 안 눌림: 카드가 커서 화면 내리다 실수로 눌리거나, 호롱이를 빗나가 누르는 걸 막으려고
// - 띠는 그림 상자 안에 둬서 아래 모서리도 카드처럼 둥글게 잘림
// - 호롱이(z-index 20)는 띠보다 위라 BR 자리에서 겹쳐도 호롱이가 먼저 받음
// - [도서관 찾기] 버튼을 빼고 '책으로 가는 길'을 그림 안으로 (둘 다 S2로 가서 겹쳐서)
// - 호롱이는 카드 밖으로 살짝 빠져나와서, 위 공지·아래 행사 칸 모서리를 조금 걸침
// openScope = 센 범위 이름 ('내 주변 2km' / '마포구' / '서울 공공도서관', 받는 중이면 null)
export default function HeroCard({ openCount, openScope, openParams, todayBook }) {
  // S2로 갈 때 홈이 센 범위를 같이 넘김 → S2가 [지금 운영 중] + 그 범위로 바로 검색 (12/7 QA BUG-15). 아직 못 셌으면 그냥 S2
  const libraryLink = { pathname: '/libraries' }
  const libraryState = openParams ? { homeScope: openParams } : undefined
  const [slot] = useState(pickSlot) // 처음 뜰 때 한 번만 정함
  const [corner] = useState(pickCorner) // 홈을 열 때마다 세 자리 중 하나

      {/* -mx-4: 홈 양옆 여백 밖으로 → 앱 양끝까지 (12/1 승은: 띠들과 맞춤). 끝까지 차서 둥근 모서리는 뺌 */}
  return (
    <div className={`hero-card relative z-20 -mx-4 ${slot === 'night' ? 'night' : ''}`}>
      <div className="relative overflow-hidden">
        <HeroArt slot={slot} />
        {/* 그림 어디를 눌러도 도서관 찾기 (12/2 피드백). Tab·화면 읽기는 아래 띠 링크 하나로 */}
        <Link to={libraryLink} state={libraryState} tabIndex={-1} aria-hidden="true" className="absolute inset-0 z-[1]" />
        <Link to={libraryLink} state={libraryState} className="hero-strip">
          {/* 바깥 띠가 Link라 글자는 span (a 안에 a 금지) */}
          <span className="hero-line">
            {/* 범위는 작은 줄에 (큰 줄이 길어지지 않게, 11/25) */}
            <small>책으로 가는 길{openScope && ` · ${openScope}`}</small>
            {/* 0곳이면 문구표 "지금은 열린 도서관이 없어요 ›" */}
            {openCount === 0 ? (
              <>
                지금은 열린 도서관이 없어요
                <span className="hero-chevron" aria-hidden="true">›</span>
              </>
            ) : (
              <>
                지금 열린 도서관 <em>{openCount ?? '-'}곳</em>
                <span className="hero-chevron" aria-hidden="true">›</span>
              </>
            )}
          </span>
        </Link>
      </div>
      <Horongi corner={corner} book={todayBook} />
    </div>
  )
}
