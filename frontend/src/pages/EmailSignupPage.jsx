import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { checkEmail, sendEmailCode, verifyEmailCode } from '../api/authApi'
import PageHeader from '../components/PageHeader'
import { useToast } from '../context/ToastContext'
import { setSignupDraft } from '../utils/signupDraft'

const PURPOSE = 'SIGNUP'

const inputClass = 'h-11 w-full min-w-0 rounded-lg border border-[#D9D9D9] px-3 text-sm disabled:bg-[#F5F5F5]'
const sideButtonClass =
  'h-11 w-28 shrink-0 rounded-lg border border-[#212121] text-sm text-[#212121] disabled:border-[#D9D9D9] disabled:text-[#BDBDBD]'
const labelClass = 'mt-2 text-sm font-medium text-[#212121]'

// 비밀번호 규칙 (SB S17-1 ⑦, 서버 MEM-01 ⑥과 같음)
const isLongEnough = (pw) => pw.length >= 8
const hasLetterAndNumber = (pw) => /[A-Za-z]/.test(pw) && /\d/.test(pw)

// 규칙 한 줄: 아직 안 쳤으면 회색, 맞으면 초록, 틀리면 빨강
function RuleText({ ok, empty, children }) {
  const color = empty ? 'text-[#9E9E9E]' : ok ? 'text-[#2E7D32]' : 'text-[#D32F2F]'
  return <span className={color}>✓ {children}</span>
}

// S17-1 이메일로 회원가입: 중복 확인 → 코드 받기 → 인증 완료 → 비밀번호 → [다음] → S7
export default function EmailSignupPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const showToast = useToast()
  const from = location.state?.from ?? '/' // 가입 끝나면 돌아갈 곳 (S7까지 들고 감)

  // ── 이메일 ──
  const [email, setEmail] = useState('')
  const [emailStatus, setEmailStatus] = useState('idle') // idle | checking | ok | invalid | duplicate

  // ── 인증 코드 ──
  const [codeSent, setCodeSent] = useState(false)
  const [sending, setSending] = useState(false)
  const [resendAt, setResendAt] = useState(null) // 다시 받을 수 있는 시각(ms), 서버가 알려 줌
  const [now, setNow] = useState(() => Date.now())
  const [code, setCode] = useState('')
  const [verifying, setVerifying] = useState(false)
  const [verified, setVerified] = useState(false)
  const [codeError, setCodeError] = useState('')

  // ── 비밀번호 ──
  const [password, setPassword] = useState('')
  const [password2, setPassword2] = useState('')

  // "n초 뒤" 숫자: 기다리는 동안만 1초마다 시계를 다시 봄
  useEffect(() => {
    if (!resendAt) return
    const timer = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(timer)
  }, [resendAt])
  const secondsLeft = resendAt ? Math.max(0, Math.ceil((resendAt - now) / 1000)) : 0

  const passwordOk = isLongEnough(password) && hasLetterAndNumber(password)
  const passwordMatch = password2 !== '' && password === password2
  // [다음]: 인증 완료 + 비밀번호 규칙 + 확인 일치 (중복 확인은 인증 전에 이미 통과)
  const canNext = verified && passwordOk && passwordMatch

  // 이메일을 고치면 확인·코드를 처음부터 (퀴즈 1)
  const handleEmailChange = (value) => {
    setEmail(value)
    setEmailStatus('idle')
    setCodeSent(false)
    setResendAt(null)
    setCode('')
    setCodeError('')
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

  // [코드 받기] (API-AUTH-10). 기다리는 시간은 서버 값으로 (퀴즈 2)
  const handleSendCode = () => {
    setSending(true)
    setCodeError('')
    sendEmailCode(email.trim(), PURPOSE)
      .then((data) => {
        setCodeSent(true)
        setNow(Date.now())
        setResendAt(Date.parse(data.resendAvailableAt))
      })
      .catch((err) => {
        if (err.code === 'RESEND_TOO_SOON' && err.detail?.retryAfterSeconds) {
          setNow(Date.now())
          setResendAt(Date.now() + err.detail.retryAfterSeconds * 1000)
        } else {
          showToast(err.message)
        }
      })
      .finally(() => setSending(false))
  }

  // [인증 완료] (API-AUTH-11). 맞으면 서버 세션에 "인증한 이메일"이 적힘
  const handleVerify = () => {
    setVerifying(true)
    setCodeError('')
    verifyEmailCode(email.trim(), PURPOSE, code)
      .then(() => setVerified(true))
      .catch((err) => {
        if (err.code === 'CODE_MISMATCH') {
          const left = err.detail?.remainingTries
          setCodeError(left != null ? `${err.message} 남은 횟수 ${left}번` : err.message)
        } else if (err.code === 'CODE_EXPIRED') {
          setCodeError(err.message) // "인증 코드를 다시 받아 주세요."
        } else {
          showToast(err.message)
        }
      })
      .finally(() => setVerifying(false))
  }

  // ⑨ [다음] → S7 (비밀번호는 메모리로만, 퀴즈 3)
  const handleNext = (e) => {
    e.preventDefault()
    if (!canNext) return
    setSignupDraft({ email: email.trim(), password })
    navigate('/signup/extra', { state: { from } })
  }

  const sendLabel = secondsLeft > 0 ? `${secondsLeft}초 뒤` : codeSent ? '코드 다시 받기' : '코드 받기'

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
        {/* 문구 자리: 늘 한 줄 비워 둠 → 문구가 생겨도 아래 칸이 안 움직임 (11/18) */}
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

        {/* 인증 코드 6자리 + [코드 받기] / [인증 완료] */}
        <label className={labelClass} htmlFor="signup-code">
          인증 코드 6자리
        </label>
        <div className="flex gap-2">
          <input
            id="signup-code"
            inputMode="numeric"
            autoComplete="one-time-code"
            maxLength={6}
            value={code}
            disabled={!codeSent || verified}
            onChange={(e) => {
              setCode(e.target.value.replace(/\D/g, '')) // 숫자만
              setCodeError('')
            }}
            className={inputClass}
          />
          {codeSent && !verified && code.length === 6 ? (
            <button type="button" onClick={handleVerify} disabled={verifying} className={sideButtonClass}>
              인증 완료
            </button>
          ) : (
            <button
              type="button"
              onClick={handleSendCode}
              disabled={emailStatus !== 'ok' || verified || sending || secondsLeft > 0}
              className={sideButtonClass}
            >
              {sendLabel}
            </button>
          )}
        </div>
                {/* 문구 자리 고정 + 순서: 인증됨 → 오류 → 6자리 다 침(아직 안 누름) → 보낸 안내 (수빈 리뷰 제안, 11/18) */}
        <p
          className={`min-h-4 text-xs ${
            verified ? 'text-[#2E7D32]' : codeError ? 'text-[#D32F2F]' : 'text-[#9E9E9E]'
          }`}
        >
          {verified
            ? '✓ 인증됐어요'
            : codeError ||
              (code.length === 6
                ? '[인증 완료]를 눌러 주세요'
                : codeSent
                  ? '입력한 이메일로 인증 코드를 보냈어요 · 10분 동안 유효'
                  : '')}
        </p>
        

        {/* ⑦ 비밀번호 + 규칙 */}
        <label className={labelClass} htmlFor="signup-password">
          비밀번호
        </label>
        <input
          id="signup-password"
          type="password"
          autoComplete="new-password"
          maxLength={64}
          placeholder="8자 이상, 영문+숫자"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          className={inputClass}
        />
        <p className="flex gap-3 text-xs">
          <RuleText ok={isLongEnough(password)} empty={password === ''}>
            8자 이상
          </RuleText>
          <RuleText ok={hasLetterAndNumber(password)} empty={password === ''}>
            영문+숫자
          </RuleText>
        </p>

        {/* ⑧ 비밀번호 확인 */}
        <label className={labelClass} htmlFor="signup-password2">
          비밀번호 확인
        </label>
        <input
          id="signup-password2"
          type="password"
          autoComplete="new-password"
          maxLength={64}
          placeholder="비밀번호 다시 입력"
          value={password2}
          onChange={(e) => setPassword2(e.target.value)}
          className={inputClass}
        />
        <p className="min-h-4 text-xs text-[#D32F2F]">
          {password2 !== '' && password !== password2 ? '비밀번호가 서로 달라요' : ''}
        </p>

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
