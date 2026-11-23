import './HeroCard.css'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { MapPin } from 'lucide-react'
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

// 범위 안 아무 숫자 (min 이상 max 미만)
const rand = (min, max) => min + Math.random() * (max - min)

// 홈을 열 때마다 움직임을 조금씩 다르게 (한 번 정하면 그 화면에선 그대로)
// 구름: 속도만 ±20%. 시작 자리는 그림에 그린 자리 그대로라 처음 화면은 늘 승은 그림과 같음
// 잎: 떨어지는 속도·시작 시각·도는 속도·옆으로 가는 거리를 섞음. 가끔 반대쪽으로도 날림
function makeMotion() {
  return {
    clouds: CLOUDS.map((c) => ({ ...c, duration: c.duration * rand(0.8, 1.2), startAt: Math.random() })),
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

// 창밖 그림: 하늘 → 구름 → 산 → 덤불 → 나뭇가지 → 잎 → 방(창틀·책장). 방 그림이 창 밖을 가려 줌
// 구름·산·덤불·가지·잎은 시간대마다 색을 맞춘 그림 (스플래시와 같은 값), 방은 하나로 같이 씀
function HeroArt() {
  const [slot] = useState(pickSlot) // 처음 뜰 때 한 번만 정함
  // Math.random은 그릴 때마다 부르면 안 돼서(lint purity) 처음 한 번만 useState로 정함
  const [motion] = useState(makeMotion)
  const img = (name) => `/hero/${slot}/${name}.webp`

  return (
    <div className="hero-art" aria-hidden="true">
      <img src={img('sky')} alt="" style={{ left: 0, top: 0, width: '100cqw' }} />

      {motion.clouds.map((c, i) => {
        const from = WINDOW_RIGHT - c.left // 창 오른쪽 끝에서 시작
        const to = -(c.left + c.width) // 왼쪽 밖으로 완전히 나갈 때까지
        // 한 바퀴 중 아무 지점에서 시작 → 새로고침할 때마다 구름 자리가 다름
        const delay = -c.startAt * c.duration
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

// S1 홈 큰 상자: 창밖 그림(시간대별) + 지금 열려 있는 도서관 수. 누르면 S2
// TODO(디자인): 글자 자리(그림 위 / 아래), 호롱이 + '오늘의 책' 말풍선은 호롱이 그림 나오면
export default function HeroCard({ openCount, baseDate }) {
  return (
    <Link to="/libraries" className="block overflow-hidden rounded-2xl bg-tint">
      <HeroArt />
      <div className="flex flex-col items-center gap-1 px-4 py-3 text-center">
        <p className="flex items-center gap-1 text-lg font-bold text-[#212121]">
          <MapPin size={18} aria-hidden="true" />내 주변 지금 열려 있는 도서관 {openCount ?? '-'}곳 ›
        </p>
        <p className="text-xs text-[#9e9e9e]">내 위치 기준 (거부하면 서울 전체) · 운영시간 {baseDate} 기준</p>
      </div>
    </Link>
  )
}
