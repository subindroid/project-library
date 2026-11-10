import HomeHeader from '../components/home/HomeHeader'
import NoticeBanner from '../components/home/NoticeBanner'
import { Link } from 'react-router-dom'
import HeroCard from '../components/home/HeroCard'
import EventSummaryCard from '../components/home/EventSummaryCard'
import RecommendCard from '../components/home/RecommendCard'

// TODO(API): 공지 API 생기면 진짜 최신 공지 제목으로 바꾸기
const notice = '서로 서비스 오픈 안내'
// TODO(API): 도서관 API 생기면 지금 열려 있는 수 · 운영시간 기준일로 바꾸기
const openLibraryCount = 12
const hoursBaseDate = '2026.11.09'
// TODO(API): 행사 API 생기면 이번 주 행사 수로 바꾸기
const weeklyEventCount = 6
// TODO(API): 로그인(5.5) 생기면 진짜 로그인 여부로 바꾸기
const isLoggedIn = false

// S1 홈 (첫 버전: 비회원 화면 기준, 가짜 데이터)
export default function HomePage() {
  return (
    <div>
      <HomeHeader />
      <div className="flex flex-col gap-4 p-4">
        {/* 여기에 칸을 위에서부터 하나씩 추가 */}
        <NoticeBanner title={notice} />
                <HeroCard openCount={openLibraryCount} baseDate={hoursBaseDate} />
        <Link
          to="/libraries"
          className="rounded-xl bg-[#212121] py-4 text-center text-sm font-medium text-white"
        >
          📍 도서관 찾기 · 책으로 가는 길
        </Link>
        <EventSummaryCard count={weeklyEventCount} />
        <RecommendCard isLoggedIn={isLoggedIn} />
      </div>
    </div>
  )
}
