import './Splash.css'
import { useState } from 'react'
import { getTimeSlot } from '../../utils/timeSlot'

// 시간대별 화면 바탕색
const BG_COLORS = {
  dawn: '#F6EEEA',
  morning: '#F7F8F2',
  day: '#FAF6EE',
  dusk: '#FAF0E8',
  night: '#1F2238',
}

// 구름 5조각: 위치·크기, 흘러가는 시작·끝(px), 한 바퀴 시간·시작 지점(초)
const CLOUDS = [
  { left: 521, top: 384, width: 81, from: 529, to: -362, duration: 99, delay: -58.8 },
  { left: 223, top: 371, width: 91, from: 827, to: -74, duration: 41, delay: -37.6 },
  { left: 360, top: 395, width: 129, from: 690, to: -249, duration: 58.7, delay: -43.1 },
  { left: 649, top: 306, width: 402, from: 401, to: -811, duration: 101, delay: -33.4 },
  { left: 268, top: 167, width: 373, from: 782, to: -401, duration: 84.5, delay: -55.9 },
]

// 잎 3장: 위치·크기, 떨어지는 시간·시작 지점, 도는 시간(초)
const LEAVES = [
  { left: 522, top: 300, width: 15, duration: 8, delay: 0, spin: 2.7 },
  { left: 477, top: 428, width: 37, duration: 10, delay: -3, spin: 3.3 },
  { left: 724, top: 298, width: 31, duration: 9, delay: -6, spin: 3 },
]

// S00 스플래시: 앱 켤 때 화면 전체를 덮는 덮개. 로딩이 끝났으면 탭하면 바로 걷힘
// leaving = 걷히는 중 → 0.5초 동안 서서히 투명해짐 (App이 끝나면 뺌, 수빈 제안: 밤에 확 밝아지지 않게)
export default function Splash({ slow, onClose, leaving = false }) {
    // 시간대·창 크기는 처음 뜰 때 한 번만 계산해서 기억 (다시 그려도 안 바뀜)
  const [slot] = useState(() => getTimeSlot(new Date().getHours()))
  const [size] = useState(() => {
    // 창 지름 = min(앱 폭의 78%, 화면 높이의 52%, 400px)
    const appWidth = Math.min(window.innerWidth, 448)
    return Math.round(Math.min(appWidth * 0.78, window.innerHeight * 0.52, 400))
  })
  const isNight = slot === 'night'
  const scale = size / 814 // 그림판 814px 창을 그 크기로 줄임

  const img = (name) => `/splash/${slot}/${name}.webp`

  return (
    <button
      type="button"
      onClick={onClose}
      className={`fixed inset-0 z-50 flex flex-col items-center justify-center gap-3 transition-opacity duration-500 ${
        leaving ? 'pointer-events-none opacity-0' : 'opacity-100'
      }`}
      style={{ backgroundColor: BG_COLORS[slot] }}
      aria-hidden={leaving}
    >
      <div className="relative" style={{ width: size, height: size }}>
        <div className="splash-canvas" style={{ transform: `scale(${scale}) translate(-237px, -100px)` }}>
          <img src={img('sky')} alt="" style={{ left: 256, top: 125, width: 776, height: 770 }} />

          <div className="splash-clip">
            {CLOUDS.map((c, i) => (
              <img
                key={i}
                src={img(`cloud${i}`)}
                alt=""
                className="splash-cloud"
                style={{
                  left: c.left,
                  top: c.top,
                  width: c.width,
                  '--s': `${c.from}px`,
                  '--e': `${c.to}px`,
                  animationDuration: `${c.duration}s`,
                  animationDelay: `${c.delay}s`,
                }}
              />
            ))}
          </div>

          <img src={img('scenery')} alt="" style={{ left: 370, top: 154, width: 675, height: 757 }} />

          <div className="splash-clip">
            {LEAVES.map((leaf, i) => (
              <div
                key={i}
                className="splash-leaf"
                style={{
                  left: leaf.left,
                  top: leaf.top,
                  animationDuration: `${leaf.duration}s`,
                  animationDelay: `${leaf.delay}s`,
                }}
              >
                <img
                  src={`/splash/common/leaf${i + 1}.png`}
                  alt=""
                  style={{ width: leaf.width, animationDuration: `${leaf.spin}s` }}
                />
              </div>
            ))}
          </div>

          <img src="/splash/common/frame.webp" alt="" style={{ left: 237, top: 100, width: 814, height: 814 }} />
        </div>
      </div>
      
      {/* 캘리 로고 (12/1, 팀원 친구분 글씨 서1+로8). 밤엔 흰색, 나머지는 먹색. 앱 이름이라 alt는 '서로' */}
      <img
        src={isNight ? '/brand/logo-light.webp' : '/brand/logo-ink.webp'}
        alt="서로"
        className="mt-4 h-16 w-auto"
      />
      <p className="font-['Gowun_Batang'] text-sm tracking-wide" style={{ color: isNight ? '#B9B2C8' : '#5A5047' }}>
        책으로 가는 길
      </p>

      {/* 자리는 항상 잡아 두고 보이기만 바꿈 → 문구가 나타나도 그림이 안 움직임 */}
      <p
        className={`mt-6 text-xs ${slow ? 'visible' : 'invisible'}`}
        style={{ color: isNight ? '#B9B2C8' : '#5A5047' }}
      >
        잠시만 기다려 주세요…
      </p>
    </button>
  )
}
