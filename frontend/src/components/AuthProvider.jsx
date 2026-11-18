import { useCallback, useEffect, useState } from 'react'
import { getMe } from '../api/authApi'
import { AuthContext } from '../context/AuthContext'

// 앱이 켜질 때 /api/me를 한 번 불러서 로그인 상태를 기억 (로그인 유지는 서버 세션 쿠키가 함)
export default function AuthProvider({ children }) {
  const [me, setMe] = useState(undefined) // undefined = 확인 중

  // 다시 확인하고 싶을 때도 씀 (예: 로그아웃 뒤)
  const refresh = useCallback(() => {
    return getMe()
      .then((data) => setMe(data))
      .catch(() => setMe(null)) // 401이면 비회원
  }, [])

  useEffect(() => {
    refresh()
  }, [refresh])

  return <AuthContext.Provider value={{ me, setMe, refresh }}>{children}</AuthContext.Provider>
}
