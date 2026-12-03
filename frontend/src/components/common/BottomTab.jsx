import { useState } from 'react'
import { NavLink } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext'
import LoginRequiredPopup from '../auth/LoginRequiredPopup'

// 하단 탭 4개 (화면 목록 '모든 화면 공통' 확정). 11/20 글자 위에 선 아이콘
// 12/3 승은 그림 (3차): 나무 액자 띠(896×112) 안에 책장 칸(224×112) 4개, 칸 사이는 진갈색. 고른 칸은 살짝 올라옴
//   (이어 붙인 책장·붉은 띠 위 감실도 해 봤음, 12/3)
const tabs = [
  // icon = 12/3 승은 그림 (128×128): 기와집 · 별 · 행사 포스터 · 갓
  // shelf = 칸 그림 (12/3 승은): 홈 책·호롱 병 / 추천 펼친 책·두루마리 / 행사 매화 꽃병·책 / 마이 붓통·벼루
  { to: '/', label: '홈', end: true, icon: '/brand/tab-home.webp', shelf: '/brand/tab-shelf-home.webp' },
  { to: '/recommend', label: '추천', icon: '/brand/tab-recommend.webp', shelf: '/brand/tab-shelf-recommend.webp' },
  { to: '/events', label: '행사', icon: '/brand/tab-event.webp', shelf: '/brand/tab-shelf-event.webp' },
  { to: '/me', label: '내 정보', needsLogin: true, icon: '/brand/tab-my.webp', shelf: '/brand/tab-shelf-my.webp' },
]

export default function BottomTab() {
  const { me } = useAuth()
  const [popupOpen, setPopupOpen] = useState(false)

  return (
    <>
      <nav className="fixed bottom-0 left-1/2 z-30 h-14 w-full max-w-md -translate-x-1/2 bg-[#3A2416] bg-[url('/brand/tab-frame.webp')] bg-[length:100%_100%]">
        {/* 액자 두께(위 7·아래 8 / 112)만큼 안쪽에, 칸 4개가 액자 안쪽을 빈틈없이 채움 (12/3 승은: 더 넓게) */}
        <ul className="flex h-full items-stretch gap-0 px-[3px] pt-[2px] pb-[2px]">
          {tabs.map((tab) => (
            <li key={tab.to} className="flex-1">
              <NavLink
                to={tab.to}
                end={tab.end}
                onClick={(e) => {
                  // 비회원이면 이동하지 않고 팝업만 (문구표). 확인 중(undefined)이면 일단 보냄
                  if (tab.needsLogin && me === null) {
                    e.preventDefault()
                    setPopupOpen(true)
                  }
                }}
                className={({ isActive }) =>
                  `flex h-full w-full flex-col items-center justify-center bg-[length:100%_100%] font-['Gowun_Batang'] text-[11px] font-bold leading-tight transition-transform duration-200 motion-reduce:transition-none ${
                    isActive ? '-translate-y-1 drop-shadow-[0_2px_2px_rgba(0,0,0,0.6)]' : ''
                  }`
                }
                style={{ backgroundImage: `url(${tab.shelf})` }}
              >
                {/* children을 함수로 주면 isActive를 받아서 아이콘 굵기도 바꿀 수 있음 */}
                {({ isActive }) => (
                  <>
                    <img
                      src={tab.icon}
                      alt=""
                      // 갓은 검정이라 남색 칸에서 묻힘 → 밝은 테두리 빛을 살짝. 안 고른 탭은 조금 흐리게
                      className={`h-[28px] w-[28px] object-contain drop-shadow-[0_0_1.5px_rgba(255,248,238,0.9)] ${isActive ? '' : 'opacity-70'}`}
                    />
                    {/* 12/3 가독성: 그림 위 글씨가 묻혀서 작은 먹색 명패 위에 (고른 탭은 붉은 도장색) */}
                    <span
                      className={`mt-0.5 rounded-[2px] px-1.5 py-px ${
                        isActive ? 'bg-[#A8352A] text-[#FFF8EE]' : 'bg-[#1C1712]/75 text-[#FFF8EE]/90'
                      }`}
                    >
                      {tab.label}
                    </span>
                  </>
                )}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
      <LoginRequiredPopup open={popupOpen} subject="내 정보는" onClose={() => setPopupOpen(false)} />
    </>
  )
}
