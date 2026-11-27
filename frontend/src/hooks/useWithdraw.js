import { useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import { withdraw } from '../api/authApi'
import { useAuth } from '../context/AuthContext'
import { useToast } from '../context/ToastContext'

// 탈퇴하고 비회원으로 홈 (S8-3 이메일 · 카카오에서 돌아온 마이페이지 둘 다 씀)
// 성공: 홈으로 → me 비움(퀴즈 3) → 토스트. 실패는 부르는 쪽이 .catch로 토스트
export default function useWithdraw() {
  const { setMe } = useAuth()
  const navigate = useNavigate()
  const showToast = useToast()

  return useCallback(
    () =>
      withdraw().then(() => {
        navigate('/', { replace: true }) // 먼저 홈으로 (회원 전용 화면에서 me가 비면 문지기가 또 보냄)
        setMe(null)
        showToast('탈퇴했어요. 그동안 함께해 줘서 고마워요')
      }),
    [setMe, navigate, showToast],
  )
}
