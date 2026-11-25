import { Link } from 'react-router-dom'
import { useAuth } from '../../context/AuthContext'
import ProfileAvatar from '../common/ProfileAvatar'

// S1 홈 맨 위 줄: 앱 이름 + 로그인 / 회원이면 [작은 프로필] "○○님" → 마이페이지 (프로필은 #56 리뷰 2)
export default function HomeHeader() {
  const { me } = useAuth()

  return (
    <header className="flex h-14 items-center justify-between border-b border-[#d9d9d9] px-4">
      {/* TODO(디자인): 로고를 글자 대신 이미지로 할지
          '서로(書路)'로 쓸지 '서로 書路'로 쓸지
          캘리그라피를 가로로 놓는 것도 괜찮을 것 같음
          로고 누르면 홈으로? (지금은 홈에서만 보이고 하단 탭에 홈이 있어서 안 넣음) */}
      <h1 className="text-xl font-bold text-[#212121]">서로(書路)</h1>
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
