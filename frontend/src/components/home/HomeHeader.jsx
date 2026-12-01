import { Link } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext'
import ProfileAvatar from '../common/ProfileAvatar'

// S1 홈 맨 위 줄: 앱 이름 + 로그인 / 회원이면 [작은 프로필] "○○님" → 마이페이지 (프로필은 #56 리뷰 2)
export default function HomeHeader() {
  const { me } = useAuth()

  return (
    <header className="flex h-14 items-center justify-between border-b border-[#d9d9d9] px-4">
      {/* 캘리 로고 (12/1). 누르면 홈 맨 위로 (헤더가 홈에만 있어서 '홈으로'는 의미 없음) */}
      <h1>
        <button
          type="button"
          onClick={() => window.scrollTo({ top: 0, behavior: 'smooth' })}
          aria-label="서로, 맨 위로"
          className="block"
        >
          <img src="/brand/logo-ink.webp" alt="" className="block h-8 w-auto" />
        </button>
      </h1>
      {/* 확인 중(undefined)엔 비워 둠 → '로그인'이 깜빡 보였다 바뀌지 않게 */}
      {me && (
        <Link to="/me" className="flex items-center gap-1.5 text-sm text-[#616161]">
          <ProfileAvatar profile={me.profile} size={28} />
          <span>
            <span className="font-bold text-[#212121]">{me.nickname}</span>님
          </span>
        </Link>
      )}
      {me === null && (
        <Link to="/login" state={{ from: '/' }} className="text-sm text-[#616161]">
          로그인
        </Link>
      )}
    </header>
  )
}
