import { useEffect, useState } from 'react'
import { Outlet } from 'react-router-dom'
import BottomTab from './components/BottomTab'
import Splash from './components/Splash'

// 모든 화면의 공통 틀. 앱 켤 때 스플래시를 한 번 덮었다가 걷음
export default function App() {
  const [showSplash, setShowSplash] = useState(true)

  useEffect(() => {
    const timer = setTimeout(() => setShowSplash(false), 3000)
    return () => clearTimeout(timer)
  }, [])

  return (
    <div className="min-h-screen max-w-md mx-auto bg-white pb-14">
      <Outlet />
      <BottomTab />
      {showSplash && <Splash onClose={() => setShowSplash(false)} />}
    </div>
  )
}
