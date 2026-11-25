import { Navigate, useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext'
import { clearReturnTo } from '../../utils/returnTo'

// S7-1 가입 완료: 기뻐하는 호롱이 + 환영 문구 + [시작하기] → 원래 화면
export default function SignupWelcomePage() {
  const { me } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const from = location.state?.from ?? '/'

  // 로그인 안 된 채로 주소를 직접 치면 홈으로
  if (me === null) return <Navigate to="/" replace />

  return (
    <div className="flex min-h-[80vh] flex-col items-center justify-center gap-6 p-4 text-center">
      {/* TODO: 기뻐하는 호롱이 그림 */}
      <div className="flex h-32 w-32 items-center justify-center rounded-full bg-[#EEEEEE] text-xs text-[#9E9E9E]">
        기뻐하는 호롱이
      </div>
      <p className="text-lg font-bold text-[#212121]">
        {me?.nickname}님,
        <br />
        서로의 길에 오신 걸 환영해요!
      </p>
      <button
        type="button"
        onClick={() => {
          clearReturnTo() // 다 썼으니 비움
          navigate(from, { replace: true })
        }}
        className="h-12 w-full rounded-lg bg-[#212121] text-sm font-bold text-white"
      >
        시작하기
      </button>
    </div>
  )
}
