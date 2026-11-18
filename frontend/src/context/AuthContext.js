import { createContext, useContext } from 'react'

// 앱 전체가 같이 보는 로그인 상태 서랍
// me: undefined = 아직 확인 중 / null = 비회원 / { id, nickname, ... } = 회원
export const AuthContext = createContext(null)

// 화면에서 const { me, setMe } = useAuth() 로 꺼내 씀
export function useAuth() {
  return useContext(AuthContext)
}
