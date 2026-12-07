import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { login } from '../../api/authApi'
import PageHeader from '../../components/common/PageHeader'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { clearReturnTo } from '../../utils/returnTo'

// 칸 아래에 보여 줄 오류 (문구표: 서버 문구 그대로). 나머지 오류는 토스트
const INLINE_CODES = ['LOGIN_FAILED', 'LOGIN_LOCKED']

// 잠김(423)이면 서버가 detail.lockedUntil(잠금 끝 시각)을 줌 → 남은 분으로 안내 (늘 '5분 뒤'였던 것, 12/7 QA TC-MEM02-02·NFR08-01)
// 기기 시계와 서버 시계가 조금 달라도 0분이 안 나오게 1분부터. 시각을 못 읽으면 서버 문구 그대로
function lockedMessage(err) {
  const until = Date.parse(err.detail?.lockedUntil ?? '')
  if (Number.isNaN(until)) return err.message
  const minutes = Math.max(1, Math.ceil((until - Date.now()) / 60000))
  return `${minutes}분 뒤에 다시 시도해 주세요.`
}

const inputClass = 'h-11 w-full rounded-lg border border-[#D9D9D9] px-3 text-sm'

// S17 이메일로 시작하기
export default function EmailLoginPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const { setMe } = useAuth()
  const showToast = useToast()

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [errorText, setErrorText] = useState('') // 칸 아래 빨간 글씨

  // 로그인 전에 있던 주소 (S6·로그인 필요 팝업이 state.from으로 넘겨줄 예정). 없으면 홈
  const from = location.state?.from ?? '/'
  // 빈 칸이거나 보내는 중이면 막음 (두 번 눌러 실패가 2번 세어지는 것 방지)
  const canSubmit = email.trim() !== '' && password !== '' && !submitting

  const handleSubmit = (e) => {
    e.preventDefault()
    if (!canSubmit) return
    setSubmitting(true)
    setErrorText('')
    login(email.trim(), password)
        .then((me) => {
        clearReturnTo() // 카카오에서 뒤로 나왔을 때 남은 주소 지움 → 홈에서 엉뚱한 화면으로 안 튀게 (#50 리뷰)
        setMe(me) // 앱 전체에 "로그인함" 알림
        navigate(from, { replace: true }) // 뒤로 가기로 로그인 화면에 다시 안 오게
      })
      .catch((err) => {
        if (err.code === 'LOGIN_LOCKED') setErrorText(lockedMessage(err))
        else if (INLINE_CODES.includes(err.code)) setErrorText(err.message)
        else showToast(err.message)
      })
      .finally(() => setSubmitting(false))
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="이메일로 시작하기" />

      <form onSubmit={handleSubmit} className="flex flex-col gap-3 p-4">
        <label className="text-sm font-medium text-[#212121]" htmlFor="login-email">
          이메일
        </label>
        <input
          id="login-email"
          type="email"
          autoComplete="email"
          value={email}
          onChange={(e) => {
            setEmail(e.target.value)
            setErrorText('')
          }}
          className={inputClass}
        />

        <label className="mt-2 text-sm font-medium text-[#212121]" htmlFor="login-password">
          비밀번호
        </label>
        <input
          id="login-password"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => {
            setPassword(e.target.value)
            setErrorText('')
          }}
          className={inputClass}
        />

        {/* 실패·잠금 문구 (SB S17 ③). 늘 한 줄 비워 둠 → 문구가 생겨도 버튼이 안 움직임 (11/18) */}
        <p className="min-h-4 text-xs text-[#D32F2F]">{errorText}</p>

        <button
          type="submit"
          disabled={!canSubmit}
          className="mt-2 h-12 rounded-lg bg-primary text-sm font-bold text-white disabled:bg-[#BDBDBD]"
        >
          {submitting ? '로그인 중…' : '로그인'}
        </button>
      </form>

      <div className="flex flex-col items-center gap-3 px-4">
        <Link
          to="/signup/email"
          state={{ from }}
          className="flex h-12 w-full items-center justify-center rounded-lg border border-[#D9D9D9] text-sm text-[#212121]"
        >
          이메일로 가입하기
        </Link>
        <Link to="/login/password" className="text-sm text-[#616161]">
          비밀번호 찾기 ›
        </Link>
      </div>
    </div>
  )
}
