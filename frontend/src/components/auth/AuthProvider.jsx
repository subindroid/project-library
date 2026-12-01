import { useCallback, useEffect, useState } from 'react'
import { getMe } from '../../api/authApi'
import { AuthContext } from '../../context/AuthContext'
import { resyncPush } from '../../utils/webPush'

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
    // 카카오에 갔다가 뒤로 오면 브라우저가 가기 전 화면(비회원 상태)을 통째로 되살림(bfcache)
  // → 되살아난 거면(persisted) 로그인 상태를 다시 물어봄
  useEffect(() => {
    const onPageShow = (e) => {
      if (e.persisted) refresh()
    }
    window.addEventListener('pageshow', onPageShow)
    return () => window.removeEventListener('pageshow', onPageShow)
  }, [refresh])
  
  // 7.9 로그인 상태면 이 기기 푸시 구독을 한 번 더 저장 (주인·키 최신으로). 실패해도 조용히
  // me 전체가 아니라 id로 봐서 알림 스위치 저장(setMe) 때마다 다시 보내지 않음
  const memberId = me?.id
  useEffect(() => {
    if (memberId) resyncPush().catch(() => {})
  }, [memberId])

  return <AuthContext.Provider value={{ me, setMe, refresh }}>{children}</AuthContext.Provider>
}
