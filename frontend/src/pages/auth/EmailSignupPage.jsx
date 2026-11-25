import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { checkEmail } from '../../api/authApi'
import EmailCodeField from '../../components/auth/EmailCodeField'
import NewPasswordFields from '../../components/auth/NewPasswordFields'
import PageHeader from '../../components/common/PageHeader'
import { useToast } from '../../context/ToastContext'
import useEmailCode from '../../hooks/useEmailCode'
import { isValidPassword } from '../../utils/passwordRules'
import { setSignupDraft } from '../../utils/signupDraft'

const inputClass = 'h-11 w-full min-w-0 rounded-lg border border-[#D9D9D9] px-3 text-sm disabled:bg-tint'
const sideButtonClass =
  'h-11 w-28 shrink-0 rounded-lg border border-[#212121] text-sm text-[#212121] disabled:border-[#D9D9D9] disabled:text-[#BDBDBD]'
const labelClass = 'mt-2 text-sm font-medium text-[#212121]'

// S17-1 이메일로 회원가입: 중복 확인 → 코드 받기 → 인증 완료 → 비밀번호 → [다음] → S7
export default function EmailSignupPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const showToast = useToast()
  const from = location.state?.from ?? '/' // 가입 끝나면 돌아갈 곳 (S7까지 들고 감)

  const [email, setEmail] = useState('')
  const [emailStatus, setEmailStatus] = useState('idle') // idle | checking | ok | invalid | duplicate
  const emailCode = useEmailCode(email, 'SIGNUP')
  const { verified } = emailCode
  const [password, setPassword] = useState('')
  const [password2, setPassword2] = useState('')

  // [다음]: 인증 완료 + 비밀번호 규칙 + 확인 일치
  const canNext = verified && isValidPassword(password) && password2 !== '' && password === password2

  // 이메일을 고치면 확인·코드를 처음부터
  const handleEmailChange = (value) => {
    setEmail(value)
    setEmailStatus('idle')
    emailCode.reset()
  }

  // ⑥ [중복 확인] (API-AUTH-07)
  const handleCheckEmail = () => {
    setEmailStatus('checking')
    checkEmail(email.trim())
      .then(({ result }) => {
        if (result === 'AVAILABLE') setEmailStatus('ok')
        else if (result === 'DUPLICATE') setEmailStatus('duplicate')
        else setEmailStatus('invalid')
      })
      .catch((err) => {
        setEmailStatus('idle')
        showToast(err.message)
      })
  }

  // ⑨ [다음] → S7 (비밀번호는 메모리로만)
  const handleNext = (e) => {
    e.preventDefault()
    if (!canNext) return
    setSignupDraft({ email: email.trim(), password })
    navigate('/signup/extra', { state: { from } })
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="이메일로 회원가입" />

      <form onSubmit={handleNext} className="flex flex-col gap-2 p-4">
        {/* ⑥ 이메일 + [중복 확인] */}
        <label className="text-sm font-medium text-[#212121]" htmlFor="signup-email">
          이메일
        </label>
        <div className="flex gap-2">
          <input
            id="signup-email"
            type="email"
            autoComplete="email"
            placeholder="example@email.com"
            value={email}
            disabled={verified}
            onChange={(e) => handleEmailChange(e.target.value)}
            className={inputClass}
          />
          <button
            type="button"
            onClick={handleCheckEmail}
            disabled={verified || email.trim() === '' || emailStatus === 'checking'}
            className={sideButtonClass}
          >
            중복 확인
          </button>
        </div>
        {/* 문구 자리 고정 */}
        <p className={`min-h-4 text-xs ${emailStatus === 'ok' ? 'text-[#2E7D32]' : 'text-[#D32F2F]'}`}>
          {emailStatus === 'ok' && !verified && '사용할 수 있는 이메일이에요'}
          {emailStatus === 'invalid' && '이메일 형식이 맞지 않아요'}
          {emailStatus === 'duplicate' && (
            <>
              이미 가입한 이메일이에요. ·{' '}
              <Link to="/login/email" state={{ from }} className="underline">
                로그인하기 ›
              </Link>
            </>
          )}
        </p>

        {/* 인증 코드 (공통 부품) */}
        <label className={labelClass} htmlFor="signup-code">
          인증 코드 6자리
        </label>
        <EmailCodeField
          id="signup-code"
          emailCode={emailCode}
          canSend={emailStatus === 'ok'}
          sentText="입력한 이메일로 인증 코드를 보냈어요 · 10분 동안 유효"
        />

        {/* ⑦ ⑧ 비밀번호 + 확인 (공통 부품) */}
        <NewPasswordFields
          idPrefix="signup"
          label="비밀번호"
          password={password}
          onPasswordChange={setPassword}
          password2={password2}
          onPassword2Change={setPassword2}
        />

        {/* ⑨ [다음] */}
        <button
          type="submit"
          disabled={!canNext}
          className="mt-4 h-12 rounded-lg bg-[#212121] text-sm font-bold text-white disabled:bg-[#BDBDBD]"
        >
          다음
        </button>
      </form>
    </div>
  )
}
