import { NavLink } from 'react-router-dom'

// 하단 탭 4개 (화면 목록 '모든 화면 공통' 확정)
const tabs = [
  { to: '/', label: '홈', end: true },
  { to: '/recommend', label: '추천' },
  { to: '/events', label: '행사' },
  { to: '/me', label: '마이페이지' },
]

export default function BottomTab() {
  return (
    <nav className="fixed bottom-0 left-1/2 w-full max-w-md -translate-x-1/2 border-t bg-white">
      <ul className="flex">
        {tabs.map((tab) => (
          <li key={tab.to} className="flex-1">
            <NavLink
              to={tab.to}
              end={tab.end}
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
  )
}