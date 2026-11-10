import { Link } from 'react-router-dom'

// S1 홈 맨 위 줄: 앱 이름 + 로그인 (지금은 비회원 화면 기준)
export default function HomeHeader() {
  return (
    <header className="flex h-14 items-center justify-between border-b border-[#d9d9d9] px-4">
      {/* TODO(디자인): 로고를 글자 대신 이미지로 할지
          '서로(書路)'로 쓸지 '서로 書路'로 쓸지
          캘리그라피를 가로로 놓는 것도 괜찮을 것 같음
          로고 누르면 홈으로? (지금은 홈에서만 보이고 하단 탭에 홈이 있어서 안 넣음) */}
      <h1 className="text-xl font-bold text-[#212121]">서로(書路)</h1>
      <Link to="/login" className="text-sm text-[#616161]">
        로그인
      </Link>
    </header>
  )
}
