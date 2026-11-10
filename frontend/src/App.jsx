import { useEffect, useState } from 'react'
import { Outlet } from 'react-router-dom'
import BottomTab from './components/BottomTab'
import Splash from './components/Splash'
import { getHealth } from './api/healthApi'
import { useToast } from './context/ToastContext'

// 모든 화면의 공통 틀. 앱 켤 때 스플래시를 덮고, 3초 + 로딩이 끝나면 걷음
export default function App() {
  const [timeUp, setTimeUp] = useState(false) // 3초 지났나
  const [loaded, setLoaded] = useState(false) // 로딩(앱 시작 GET) 끝났나
  const [tapped, setTapped] = useState(false) // 로딩 끝난 뒤 탭했나
  const showToast = useToast()

  // 3초 세기
  useEffect(() => {
    const timer = setTimeout(() => setTimeUp(true), 3000)
    return () => clearTimeout(timer)
  }, [])

  // 앱 시작 GET → 서버가 CSRF 출입증 쿠키(XSRF-TOKEN)를 줌. 5.5 끝나면 /api/me로 바꿀 예정
  // TODO: 실패하면 토스트 대신 호롱이 오류 페이지로 (지금은 토스트가 스플래시 위에서 금방 사라짐)
  useEffect(() => {
    getHealth()
      .catch((e) => showToast(e.message))
      .finally(() => setLoaded(true))
  }, [showToast])

  const showSplash = loaded ? !(timeUp || tapped) : true

  return (
    <div className="min-h-screen max-w-md mx-auto bg-white pb-14">
      <Outlet />
      <BottomTab />
      {showSplash && (
        <Splash
          slow={timeUp && !loaded}
          onClose={() => {
            if (loaded) setTapped(true)
          }}
        />
      )}
    </div>
  )
}
