import { useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { KAKAO_REAUTH_URL, reauth } from '../../api/authApi'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import useWithdraw from '../../hooks/useWithdraw'
import { saveReauthPassed, saveReauthPurpose } from '../../utils/reauthPurpose'
import HorongiFigure from '../../components/common/HorongiFigure'
import PageHeader from '../../components/common/PageHeader'

// S8-2 본인 확인(정보 수정) · S8-3 본인 확인(탈퇴) (SB v1.1, API-AUTH-09 · ME-03)
// /me/verify?for=edit | withdraw. 카카오 회원은 카카오로 다시 로그인, 이메일 회원은 비밀번호
// 통과하면 수정 → /me/edit (S8-1), 탈퇴 → 바로 탈퇴하고 홈
const COPY = {
  edit: {
    title: '한 번 더 확인할게요',
    kakaoDesc: '내 정보를 안전하게 수정하기 위해\n카카오로 다시 로그인해 주세요',
    emailDesc: '내 정보를 안전하게 수정하기 위해\n비밀번호를 한 번 더 입력해 주세요',
    kakaoButton: '카카오로 다시 확인',
    emailButton: '확인',
  },
  withdraw: {
    title: '탈퇴 전에 한 번 더 확인할게요',
    kakaoDesc: '카카오로 다시 로그인하면 탈퇴가 완료돼요',
    emailDesc: '비밀번호를 입력하면 탈퇴가 완료돼요',
    kakaoButton: '카카오로 확인하고 탈퇴',
    emailButton: '확인하고 탈퇴',
  },
}
const WRONG_PASSWORD = ['PASSWORD_MISMATCH'] // 본인 확인 비밀번호 틀림 (11/9 결정, 서버 고침)

export default function ReauthPage() {
  const navigate = useNavigate()
  const [searchParams] = useSearchParams()
  const { me } = useAuth()
  const showToast = useToast()
  const withdrawNow = useWithdraw()

  const purpose = searchParams.get('for') === 'withdraw' ? 'withdraw' : 'edit'
  const copy = COPY[purpose]
  const isKakao = me.provider === 'KAKAO'

  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [submitting, setSubmitting] = useState(false)

  // 카카오: 하려던 일을 적어 두고 페이지째 카카오로 (퀴즈 1·2)
  const goKakao = () => {
    saveReauthPurpose(purpose)
    window.location.href = KAKAO_REAUTH_URL
  }

  // 이메일: 비밀번호 확인 → 수정이면 S8-1, 탈퇴면 바로 탈퇴
  const handleSubmit = (e) => {
    e.preventDefault()
    setError('')
    setSubmitting(true)
    reauth(password)
      .then(() => {
        if (purpose === 'withdraw') return withdrawNow()
        saveReauthPassed(me.id) // 9분 안에 다시 [수정] 누르면 안 물어봄
        navigate('/me/edit', { replace: true })
      })
      .catch((err) => {
        if (WRONG_PASSWORD.includes(err.code)) setError('비밀번호가 맞지 않아요.')
        else showToast(err.message)
        setSubmitting(false)
      })
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="본인 확인" />

      {isKakao ? (
        // S8-2 · S8-3 카카오 회원
        // 12/3 승은: 호롱이 크게 + 바탕체 (밤티 탈출)
        <div className="flex flex-col items-center gap-4 px-4 pt-12 pb-10 text-center">
          <HorongiFigure size={150} />
          <h2 className="mt-2 font-['Gowun_Batang'] text-[22px] font-bold text-[#2A1E16]">{copy.title}</h2>
          <p className="mb-4 whitespace-pre-line font-['Gowun_Dodum'] text-[15px] leading-relaxed text-[#5C4A3A]">{copy.kakaoDesc}</p>
          <button
            type="button"
            onClick={goKakao}
            // 카카오 버튼은 카카오 디자인 규칙(노란 바탕·검은 글씨) 그대로, 모서리만 앱과 맞춤
            className="h-12 w-full rounded-[6px] bg-[#FEE500] text-[15px] font-bold text-[#191919]"
          >
            {copy.kakaoButton}
          </button>
        </div>
      ) : (
        // S8-2e · S8-3e 이메일 회원
        <form onSubmit={handleSubmit} className="flex flex-col gap-3 px-4 py-6">
          <p className="whitespace-pre-line font-['Gowun_Batang'] text-base font-bold text-[#2A1E16]">
            {purpose === 'withdraw' ? `${copy.title}\n${copy.emailDesc}` : copy.emailDesc}
          </p>
          <input
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => {
              setPassword(e.target.value)
              setError('')
            }}
            placeholder="비밀번호"
            aria-label="비밀번호"
            aria-invalid={error !== ''}
            className={`h-12 rounded-lg border px-3 text-sm ${error ? 'border-[#D32F2F]' : 'border-[#D9D9D9]'}`}
          />
          {/* 문구가 없어도 한 줄 자리를 비워 둠 → 틀렸을 때 버튼이 안 밀림 */}
          <p className="min-h-4 text-xs text-[#D32F2F]" aria-live="polite">
            {error}
          </p>
          <button
            type="submit"
            disabled={password === '' || submitting}
            className="h-12 rounded-xl bg-primary text-sm font-bold text-white disabled:bg-[#BDBDBD]"
          >
            {submitting ? '확인하는 중…' : copy.emailButton}
          </button>
        </form>
      )}
    </div>
  )
}
