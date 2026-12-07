import { useState } from 'react'
import { PanelLeftClose, PanelLeftOpen } from 'lucide-react'
import { Navigate, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext'
import { logout } from '../../api/authApi'

// 관리자 화면 공통 틀 (SB A1~A6): 왼쪽 어두운 사이드바 + 오른쪽 화면
// 문지기도 같이 함: 관리자가 아니면 홈으로 (진짜 문은 서버가 지킴. 여기는 길 안내)
const MENUS = [
  { to: '/admin', label: '수집 기록', end: true }, // A1
  { to: '/admin/libraries', label: '도서관 관리' }, // A2
  { to: '/admin/events', label: '행사 관리' }, // A3
  { to: '/admin/members', label: '회원 · 리뷰' }, // A4
  { to: '/admin/contents', label: '장르 · 공지 · 알림 · 금칙어' }, // A5
  // A6 작업 기록(선택)은 서버 기능이 없어 빈 화면이라 메뉴에서 뺌. 라우트(/admin/action-logs)는 그대로 둠 (12/7 QA BUG-05)
]

// 사이드바 열림 여부는 기기에 기억 (다음에 들어와도 그대로)
const SIDEBAR_KEY = 'adminSidebarOpen'
function loadSidebarOpen() {
  try {
    return localStorage.getItem(SIDEBAR_KEY) !== 'false'
  } catch {
    return true
  }
}

export default function AdminLayout() {
  const { me, setMe } = useAuth()
  const navigate = useNavigate()
  const [sidebarOpen, setSidebarOpen] = useState(loadSidebarOpen)

  if (me === undefined) return null // 로그인 확인 중
  if (me === null || me.role !== 'ADMIN') return <Navigate to="/" replace />

  const handleLogout = () => {
    logout()
      .catch(() => { }) // 실패해도 화면은 비회원으로
      .finally(() => {
        setMe(null)
        navigate('/', { replace: true })
      })
  }

  const toggleSidebar = () => {
    const next = !sidebarOpen
    setSidebarOpen(next)
    try {
      localStorage.setItem(SIDEBAR_KEY, String(next))
    } catch {
      // 못 쓰면 다음에 다시 열린 채로 시작할 뿐
    }
  }

  return (
    <div className="flex min-h-screen bg-[#F5F5F5] text-[#212121]">
      <aside
        className={`shrink-0 bg-[#2B2B2B] py-6 text-white ${sidebarOpen ? 'w-56 px-3' : 'w-14 px-2'}`}
      >
        <div className="mb-6 flex items-center justify-between">
          {sidebarOpen && <p className="px-3 text-lg font-bold">서로 관리자</p>}
          <button
            type="button"
            onClick={toggleSidebar}
            aria-label={sidebarOpen ? '메뉴 접기' : '메뉴 펴기'}
            aria-expanded={sidebarOpen}
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg text-[#D0D0D0] hover:bg-[#3A3A3A]"
          >
            {sidebarOpen ? <PanelLeftClose size={18} aria-hidden="true" /> : <PanelLeftOpen size={18} aria-hidden="true" />}
          </button>
        </div>
        {sidebarOpen && (
          <nav className="flex flex-col gap-1">
            {MENUS.map((menu) => (
              <NavLink
                key={menu.to}
                to={menu.to}
                end={menu.end}
                className={({ isActive }) =>
                  `rounded-lg px-3 py-2 text-sm ${isActive ? 'bg-[#4A4A4A] font-bold' : 'text-[#D0D0D0] hover:bg-[#3A3A3A]'}`
                }
              >
                {menu.label}
              </NavLink>
            ))}
          </nav>
        )}
      </aside>

      <div className="min-w-0 flex-1">
        <header className="flex justify-end gap-3 px-8 pt-6 text-xs text-[#616161]">
          <span>{me.nickname} (관리자)</span>
          <NavLink to="/" className="hover:underline">
            앱으로
          </NavLink>
          <button type="button" onClick={handleLogout} className="hover:underline">
            로그아웃
          </button>
        </header>
        <main className="px-8 pt-2 pb-10">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
