import { useEffect, useState } from 'react'
import { Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from './context/AuthContext'
import { clearReturnTo, peekReturnTo } from './utils/returnTo'
import BottomTab from './components/common/BottomTab'
import Splash from './components/common/Splash'
import { getHealth } from './api/healthApi'
import { useToast } from './context/ToastContext'
import PwaInstallPopup from './components/common/PwaInstallPopup'

// [11/12] 이 탭에서 스플래시를 봤는지 기억하는 이름 (sessionStorage: 탭 닫으면 지워짐)
const SPLASH_SHOWN_KEY = 'splashShown'

// 모든 화면의 공통 틀. 앱 켤 때 스플래시를 덮고, 3초 + 로딩이 끝나면 걷음
// [11/12] 탭당 한 번만: 새로고침엔 안 뜨고, 탭을 새로 열면 다시 뜸 (결정 로그 11/12)
export default function App() {
  const [timeUp, setTimeUp] = useState(false) // 3초 지났나
  const [loaded, setLoaded] = useState(false) // 로딩(앱 시작 GET) 끝났나
  const [tapped, setTapped] = useState(false) // 로딩 끝난 뒤 탭했나
  // [11/12] 이 탭에서 이미 봤나 (앱 켤 때 한 번만 확인)
  const [alreadyShown] = useState(() => sessionStorage.getItem(SPLASH_SHOWN_KEY) === 'true')
  const showToast = useToast()
  const { me } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()

  // 카카오 로그인(기존 회원)은 서버가 홈('/')으로 보냄 → 맡겨 둔 원래 주소로 (SB S6 ③, 11/18)
  // 처음 가입하는 사람은 /signup/extra로 오니까 여기선 안 꺼냄 (S7-1 [시작하기]에서 씀)
  useEffect(() => {
    if (!me || location.pathname !== '/') return
    const to = peekReturnTo()
    if (!to) return
    clearReturnTo()
    if (to !== '/') navigate(to, { replace: true })
  }, [me, location.pathname, navigate])

  // 3초 세기
  useEffect(() => {
    const timer = setTimeout(() => setTimeUp(true), 3000)
    return () => clearTimeout(timer)
  }, [])

  // 앱 시작 GET → 서버가 CSRF 출입증 쿠키(XSRF-TOKEN)를 줌. 5.5 끝나면 /api/me로 바꿀 예정
  // 스플래시를 건너뛰어도 이건 매번 함 (로그인 상태 확인은 새로고침마다 필요)
  // TODO: 실패하면 토스트 대신 호롱이 오류 페이지로 (지금은 토스트가 스플래시 위에서 금방 사라짐)
  useEffect(() => {
    getHealth()
      .catch((e) => showToast(e.message))
      .finally(() => setLoaded(true))
  }, [showToast])

  const showSplash = !alreadyShown && (loaded ? !(timeUp || tapped) : true)
  // 걷힌 뒤에도 0.5초는 화면에 남겨서 서서히 사라지게
  const [splashMounted, setSplashMounted] = useState(!alreadyShown)
  useEffect(() => {
    if (showSplash || !splashMounted) return
    const timer = setTimeout(() => setSplashMounted(false), 500)
    return () => clearTimeout(timer)
  }, [showSplash, splashMounted])

  // [11/12] 스플래시가 걷히면 "봤음" 기록
  useEffect(() => {
    if (!alreadyShown && !showSplash) {
      sessionStorage.setItem(SPLASH_SHOWN_KEY, 'true')
    }
  }, [alreadyShown, showSplash])

  return (
    // overflow-x-clip: 홈 호롱이 불빛처럼 앱 기둥 밖으로 나가는 꾸밈을 잘라서 폰에서 화면 폭이 늘어나지 않게 (12/4)
    // min-h-dvh: 폰 주소창이 보일 때의 높이 기준. min-h-screen(100vh)은 주소창이 없을 때 높이라
    //   S9-0처럼 화면 높이에 딱 맞춘 화면 아래로 주소창만큼 빈 여백이 생겼음 (12/7 QA IMP-03)
    <div className="min-h-dvh max-w-md mx-auto overflow-x-clip bg-paper pb-14">
      <Outlet />
      <BottomTab />
      {/* S1-1 설치 안내: 스플래시가 걷힌 뒤에 */}
      <PwaInstallPopup ready={!showSplash} />
      {splashMounted && (
        <Splash
          leaving={!showSplash}
          slow={timeUp && !loaded}
          onClose={() => {
            if (loaded) setTapped(true)
          }}
        />
      )}
    </div>
  )
}
