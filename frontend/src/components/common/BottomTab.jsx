import { useState } from 'react'
import { NavLink } from 'react-router-dom'
import { CalendarDays, House, Sparkles, User } from 'lucide-react'
import { useAuth } from '../../context/AuthContext'
import LoginRequiredPopup from '../auth/LoginRequiredPopup'

// 하단 탭 4개 (화면 목록 '모든 화면 공통' 확정). 11/20 글자 위에 선 아이콘
const tabs = [
  { to: '/', label: '홈', end: true, Icon: House },
  { to: '/recommend', label: '추천', Icon: Sparkles },
  { to: '/events', label: '행사', Icon: CalendarDays },
  { to: '/me', label: '마이페이지', needsLogin: true, Icon: User },
]

export default function BottomTab() {
  const { me } = useAuth()
  const [popupOpen, setPopupOpen] = useState(false)

  return (
    <>
      <nav className="fixed bottom-0 left-1/2 z-30 w-full max-w-md -translate-x-1/2 border-t border-[#EEE9DF] bg-paper">
        <ul className="flex">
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
                  `flex h-14 flex-col items-center justify-center gap-0.5 text-[11px] ${
                    isActive ? 'font-bold text-[#212121]' : 'text-[#9E9E9E]'
                  }`
                }
              >
                {/* children을 함수로 주면 isActive를 받아서 아이콘 굵기도 바꿀 수 있음 */}
                {({ isActive }) => (
                  <>
                    <tab.Icon size={22} strokeWidth={isActive ? 2.2 : 1.8} aria-hidden="true" />
                    {tab.label}
                  </>
                )}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
      <LoginRequiredPopup open={popupOpen} subject="마이페이지는" onClose={() => setPopupOpen(false)} />
    </>
  )
}
