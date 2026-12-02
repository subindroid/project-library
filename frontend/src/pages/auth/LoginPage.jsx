import { useEffect } from 'react'
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import PageHeader from '../../components/common/PageHeader'
import { useAuth } from '../../context/AuthContext'
import { useToast } from '../../context/ToastContext'
import { clearReturnTo, saveReturnTo } from '../../utils/returnTo'
import HorongiFigure from '../../components/common/HorongiFigure'

// S6 로그인
export default function LoginPage() {
  const { me } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const showToast = useToast()
  const [searchParams, setSearchParams] = useSearchParams()

  const from = location.state?.from ?? '/' // 로그인 필요 팝업·홈이 넘겨준 원래 주소
  const kakaoError = searchParams.get('error') === 'kakao'

  // 카카오 실패·취소로 돌아옴 (#47: 지금은 둘 다 error=kakao → 흔한 쪽인 '취소' 문구, 퀴즈 4)
  useEffect(() => {
    if (!kakaoError) return
    showToast('로그인이 취소됐어요')
    clearReturnTo() // 맡겨 둔 주소가 나중에 엉뚱하게 쓰이지 않게
    setSearchParams({}, { replace: true }) // 주소에서 ?error 지움 (새로고침해도 또 안 뜨게)
  }, [kakaoError, showToast, setSearchParams])

  // 확인 중이면 아무것도 안 그림, 이미 회원이면 홈으로 (뒤로 가기로 와도 로그인 화면이 안 보임)
  if (me === undefined) return null
  if (me) return <Navigate to="/" replace />

  // ③ 카카오: 페이지를 통째로 이동 (axios 아님, 퀴즈 1). 원래 주소는 탭에 맡김
  const handleKakao = () => {
    saveReturnTo(from)
    window.location.href = '/api/auth/kakao/login'
  }

  return (
    <div className="flex flex-col">
      <PageHeader title="로그인" />

      {/* ② 호롱이 그림 · 서비스명 · 소개 */}
      <div className="flex flex-col items-center gap-3 px-4 pt-10 text-center">
        <HorongiFigure size={120} />
        {/* 서비스명 = 캘리 로고 (스플래시·홈 헤더와 같은 그림) + 작은 한자 (12/3) */}
        <p className="flex flex-col items-center gap-1">
          <img src="/brand/logo-ink.webp" alt="서로(書路)" className="h-16 w-auto" />
          <span aria-hidden="true" className="font-['Gowun_Batang'] text-sm tracking-[0.3em] text-[#8B6B4A]">
            書路
          </span>
        </p>
        <p className="text-sm text-[#616161]">책으로 가는 길, 호롱이가 비춰줄게요</p>
      </div>

      <div className="mt-10 flex flex-col gap-3 px-4">
        {/* ③ 카카오 */}
        <button
          type="button"
          onClick={handleKakao}
          className="h-12 rounded-lg bg-[#FEE500] text-sm font-bold text-[#191919]"
        >
          카카오로 시작하기
        </button>

        {/* ④ 이메일 → S17 (원래 주소 그대로 넘김) */}
        <Link
          to="/login/email"
          state={{ from }}
          className="flex h-12 items-center justify-center rounded-lg border border-[#D9D9D9] text-sm text-[#212121]"
        >
          이메일로 시작하기
        </Link>
        <p className="text-center text-xs text-[#9E9E9E]">카카오로 가입했다면 카카오로 로그인해 주세요</p>

        {/* ⑤ 둘러보기 → 원래 화면 */}
        <button
          type="button"
          onClick={() => navigate(from, { replace: true })}
          className="mt-14 text-sm text-[#616161] underline"
        >
          {/* mt-14: 로그인 버튼들과 확실히 떨어지게 (12/2 피드백) */}
          로그인 없이 둘러보기
        </button>

        <p className="mt-2 text-center text-xs text-[#9E9E9E]">
          로그인하면 맞춤 추천·즐겨찾기·내 서재를 쓸 수 있어요
        </p>
      </div>
    </div>
  )
}
