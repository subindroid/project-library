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
  { to: '/admin/contents', label: '장르 · 공지 · 알림' }, // A5
  { to: '/admin/action-logs', label: '작업 기록 (선택)' }, // A6
]

export default function AdminLayout() {
  const { me, setMe } = useAuth()
  const navigate = useNavigate()

  if (me === undefined) return null // 로그인 확인 중
  if (me === null || me.role !== 'ADMIN') return <Navigate to="/" replace />

  const handleLogout = () => {
    logout()
      .catch(() => {}) // 실패해도 화면은 비회원으로
      .finally(() => {
        setMe(null)
        navigate('/', { replace: true })
      })
  }

  return (
    <div className="flex min-h-screen bg-[#F5F5F5] text-[#212121]">
      <aside className="w-56 shrink-0 bg-[#2B2B2B] px-3 py-6 text-white">
        <p className="mb-6 px-3 text-lg font-bold">서로 관리자</p>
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
