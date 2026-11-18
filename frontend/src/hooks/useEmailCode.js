import { useEffect, useState } from 'react'
import { sendEmailCode, verifyEmailCode } from '../api/authApi'
import { useToast } from '../context/ToastContext'

// 이메일 인증 코드 받기·확인 (S17-1 가입 · S17-2 비밀번호 찾기 공통, 11/18)
// purpose: 'SIGNUP' | 'PASSWORD_RESET'
export default function useEmailCode(email, purpose) {
  const showToast = useToast()
  const [codeSent, setCodeSent] = useState(false)
  const [sending, setSending] = useState(false)
  const [resendAt, setResendAt] = useState(null) // 다시 받을 수 있는 시각(ms), 서버가 알려 줌
  const [now, setNow] = useState(() => Date.now())
  const [code, setCodeValue] = useState('')
  const [verifying, setVerifying] = useState(false)
  const [verified, setVerified] = useState(false)
  const [codeError, setCodeError] = useState('')

  // "n초 뒤" 숫자: 기다리는 동안만 1초마다 시계를 다시 봄
  useEffect(() => {
    if (!resendAt) return
    const timer = setInterval(() => setNow(Date.now()), 1000)
    return () => clearInterval(timer)
  }, [resendAt])
  const secondsLeft = resendAt ? Math.max(0, Math.ceil((resendAt - now) / 1000)) : 0

  // 코드 칸에 칠 때: 숫자만, 치면 오류 문구 지움
  const setCode = (value) => {
    setCodeValue(value.replace(/\D/g, ''))
    setCodeError('')
  }

  // [코드 받기] (API-AUTH-10). 기다리는 시간은 서버 값으로
  const send = () => {
    setSending(true)
    setCodeError('')
    sendEmailCode(email.trim(), purpose)
      .then((data) => {
        setCodeSent(true)
        setNow(Date.now())
        setResendAt(Date.parse(data.resendAvailableAt))
      })
      .catch((err) => {
        if (err.code === 'RESEND_TOO_SOON' && err.detail?.retryAfterSeconds) {
          setCodeSent(true)
          setNow(Date.now())
          setResendAt(Date.now() + err.detail.retryAfterSeconds * 1000)
        } else {
          showToast(err.message)
        }
      })
      .finally(() => setSending(false))
  }

  // [인증 완료] (API-AUTH-11). 맞으면 서버 세션에 "인증한 이메일"이 적힘
  const verify = () => {
    setVerifying(true)
    setCodeError('')
    verifyEmailCode(email.trim(), purpose, code)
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

  // 이메일을 고치거나 처음부터 다시 할 때
  const reset = () => {
    setCodeSent(false)
    setResendAt(null)
    setCodeValue('')
    setCodeError('')
    setVerified(false)
  }

  return { codeSent, sending, secondsLeft, code, setCode, verifying, verified, codeError, send, verify, reset }
}
