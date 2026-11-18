import { useState } from 'react'
import { NavLink } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import LoginRequiredPopup from './LoginRequiredPopup'

// 하단 탭 4개 (화면 목록 '모든 화면 공통' 확정)
const tabs = [
  { to: '/', label: '홈', end: true },
  { to: '/recommend', label: '추천' },
  { to: '/events', label: '행사' },
  { to: '/me', label: '마이페이지', needsLogin: true },
]

export default function BottomTab() {
  const { me } = useAuth()
  const [popupOpen, setPopupOpen] = useState(false)

  return (
    <>
      <nav className="fixed bottom-0 left-1/2 w-full max-w-md -translate-x-1/2 border-t bg-white">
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
                  `flex h-14 items-center justify-center text-sm ${isActive ? 'font-bold text-black' : 'text-gray-400'}`
                }
              >
                {tab.label}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>
      <LoginRequiredPopup open={popupOpen} subject="마이페이지는" onClose={() => setPopupOpen(false)} />
    </>
  )
}
