import { useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { resetPassword } from '../../api/authApi'
import EmailCodeField from '../../components/auth/EmailCodeField'
import NewPasswordFields from '../../components/auth/NewPasswordFields'
import PageHeader from '../../components/common/PageHeader'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import useEmailCode from '../../hooks/useEmailCode'
import { isValidPassword } from '../../utils/passwordRules'

const inputClass = 'h-11 w-full min-w-0 rounded-lg border border-[#D9D9D9] px-3 text-sm disabled:bg-tint'
const labelClass = 'mt-2 text-sm font-medium text-[#212121]'
const submitClass = 'mt-4 h-12 rounded-lg bg-[#212121] text-sm font-bold text-white disabled:bg-[#BDBDBD]'

// S17-2 비밀번호 찾기(1단계: 이메일 인증) → S17-3 새 비밀번호 정하기(2단계)
// 한 화면에서 단계만 바꿈 → 인증한 이메일이 화면 상태에 그대로 있음 (퀴즈 2)
export default function PasswordResetPage() {
  const { me } = useAuth()
  const navigate = useNavigate()
  const showToast = useToast()

  const [step, setStep] = useState(1)
  const [email, setEmail] = useState('')
  const emailCode = useEmailCode(email, 'PASSWORD_RESET')
  const [password, setPassword] = useState('')
  const [password2, setPassword2] = useState('')
  const [submitting, setSubmitting] = useState(false)

  const canSave = isValidPassword(password) && password2 !== '' && password === password2 && !submitting

  // 로그인한 사람은 못 들어옴 (SB S17-2, 퀴즈 5)
  if (me) return <Navigate to="/" replace />

  const handleEmailChange = (value) => {
    setEmail(value)
    emailCode.reset()
  }

  // S17-3 [비밀번호 바꾸기] (API-AUTH-12). 로그인은 안 시킴 → S17로
  const handleSave = (e) => {
    e.preventDefault()
    if (!canSave) return
    setSubmitting(true)
    resetPassword(email.trim(), password)
      .then(() => {
        showToast('비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요')
        navigate('/login/email', { replace: true }) // 뒤로가기로 여기 안 오게 (퀴즈 3)
      })
      .catch((err) => {
        if (err.code === 'EMAIL_NOT_VERIFIED') {
          // 인증이 끝남(30분) 또는 이미 한 번 씀 → 1단계부터 (퀴즈 4)
          showToast(err.message)
          emailCode.reset()
          setPassword('')
          setPassword2('')
          setStep(1)
        } else {
          showToast(err.message)
        }
      })
      .finally(() => setSubmitting(false))
  }

  if (step === 1) {
    return (
      <div className="flex flex-col">
        <PageHeader title="비밀번호 찾기" />
        <div className="flex flex-col gap-2 p-4">
          {/* 이메일 (중복 확인 없음: 가입 여부가 드러나지 않게, 퀴즈 1) */}
          <label className="text-sm font-medium text-[#212121]" htmlFor="reset-email">
            이메일
          </label>
          <input
            id="reset-email"
            type="email"
            autoComplete="email"
            placeholder="example@email.com"
            value={email}
            disabled={emailCode.verified}
            onChange={(e) => handleEmailChange(e.target.value)}
            className={inputClass}
          />

          <label className={labelClass} htmlFor="reset-code">
            인증 코드 6자리
          </label>
          <EmailCodeField
            id="reset-code"
            emailCode={emailCode}
            canSend={email.trim() !== ''}
            sentText="가입한 이메일이면 인증 코드를 보냈어요 · 10분 동안 유효"
          />

          <button
            type="button"
            onClick={() => setStep(2)}
            disabled={!emailCode.verified}
            className={submitClass}
          >
            다음
          </button>
        </div>
      </div>
    )
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="새 비밀번호 정하기" />
      <form onSubmit={handleSave} className="flex flex-col gap-2 p-4">
        <NewPasswordFields
          idPrefix="reset"
          label="새 비밀번호"
          password={password}
          onPasswordChange={setPassword}
          password2={password2}
          onPassword2Change={setPassword2}
        />
        <button type="submit" disabled={!canSave} className={submitClass}>
          {submitting ? '바꾸는 중…' : '비밀번호 바꾸기'}
        </button>
      </form>
    </div>
  )
}
