import { Outlet } from 'react-router-dom'
import BottomTab from './components/BottomTab'

// 모든 화면의 공통 틀. 나중에 하단 탭바 등을 여기에 추가
export default function App() {
  return (
    <div className="min-h-screen max-w-md mx-auto bg-white pb-14">
      <Outlet />
      <BottomTab />
    </div>
  )
}