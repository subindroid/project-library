import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext'

// 회원 전용 화면 문지기 (SB 노출 정책 ①). router.jsx에서 회원 전용 주소들을 이걸로 감쌈
// 비회원이 주소로 바로 들어오면 홈으로. 확인 중엔 아무것도 안 그림 (회원에게 화면이 번쩍 안 바뀌게)
// <Outlet /> = "감싼 주소 중 지금 주소에 맞는 화면"을 여기에 그림
export default function RequireMember() {
  const { me } = useAuth()
  if (me === undefined) return null
  if (me === null) return <Navigate to="/" replace />
  return <Outlet />
}
