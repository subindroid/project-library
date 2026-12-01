import { Link } from 'react-router-dom'

// S1 홈 '호롱이의 책 추천' 띠 (8.8, 12/1 승은 그림) → 누구나 S9-0 추천 시작으로
// 비회원 안내는 S9-0이 [로그인하고 추천 받기]로 맡음 → 여기서 로그인 팝업 안 띄움 (리뷰 #6)
// 그림: public/home/ 896×320 두 장 (기본 + 빗금만, 같은 캔버스라 겹치면 위치가 맞음)
// 띠는 양옆 끝까지, 그림은 띠 높이에 맞춰 통째로 줄여서 왼쪽에 붙임 (12/1 승은: 호롱이·책장 작게)
// 빗금은 마우스 올림(hover) · 누르는 동안(active, 휴대폰) · Tab으로 왔을 때 보임 (퀴즈 4)
export default function RecommendCard() {
  return (
    <Link
      to="/recommend"
      // -mx-4: 홈 양옆 여백 밖으로 → 앱 양끝까지 (퀴즈 1) / relative: 글자·그림의 기준 (퀴즈 3)
      // h-[100px]: 띠 높이. 크기를 바꾸고 싶으면 이 숫자만
      className="group relative -mx-4 block h-[100px] overflow-hidden"
    >
      {/* 꾸밈 그림이라 alt는 비움 → 읽는 건 아래 글자 (퀴즈 5) */}
      {/* h-full w-auto: 높이는 띠에 맞추고 폭은 비율대로 → 책장·호롱이가 같이 작아짐 */}
      <img src="/home/home-recommend.webp" alt="" className="absolute top-0 left-0 h-full w-auto" />
      {/* 빗금: 늘 그려 두고 투명하게만 → 처음 올릴 때도 깜빡이지 않음 */}
      <img
        src="/home/home-recommend-lines.webp"
        alt=""
        className="absolute top-0 left-0 h-full w-auto opacity-0 transition-opacity duration-150 group-hover:opacity-100 group-focus-visible:opacity-100 group-active:opacity-100"
      />
      {/* 글자 덩어리: 호롱이 바로 오른쪽에서 시작 (그림 폭 약 280px 중 호롱이 끝이 약 178px) */}
      <div className="absolute top-1/2 right-4 left-[210px] -translate-y-1/2">
        <p className="font-['Gowun_Dodum'] text-lg text-[#212121] [-webkit-text-stroke:0.3px_#212121]">호롱이의 책 추천 ›</p>
        <p className="mt-0.5 text-[11px] text-[#757575]">내 취향에 맞는 책, 갈 수 있는 도서관에서</p>
      </div>
    </Link>
  )
}
