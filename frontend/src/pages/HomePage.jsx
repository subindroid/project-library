import { useEffect, useState } from 'react'
import HomeHeader from '../components/home/HomeHeader'
import NoticeBanner from '../components/home/NoticeBanner'
import { Link } from 'react-router-dom'
import HeroCard from '../components/home/HeroCard'
import EventSummaryCard from '../components/home/EventSummaryCard'
import RecommendCard from '../components/home/RecommendCard'
import BookSection from '../components/home/BookSection'
import RecentReviews from '../components/home/RecentReviews'
import { useAuth } from '../context/AuthContext'
import { getEvents } from '../api/eventApi'
import { Search } from 'lucide-react'

// TODO(API): 공지 API 생기면 진짜 최신 공지 제목으로 바꾸기
const notice = '서로 서비스 오픈 안내'
// TODO(API): 도서관 API 생기면 지금 열려 있는 수로 바꾸기 (홈엔 기준 날짜 안 보임, 11/24)
const openLibraryCount = 12
// TODO(API): 책 API 생기면 진짜 인기 · 급상승 목록으로 바꾸기
// 번호는 mocks/popularBooks.js와 같게 (누르면 S12 가짜 상세가 열림)
const popularBooks = [
  { isbn: '9791100000001', title: '소년이 온다', author: '한강' },
  { isbn: '9791100000002', title: '불편한 편의점', author: '김호연' },
  { isbn: '9791100000003', title: '아몬드', author: '손원평' },
]
const risingBooks = [
  { isbn: '9791100000007', title: '모순', author: '양귀자' },
  { isbn: '9791100000008', title: '급류', author: '정대건' },
  { isbn: '9791100000009', title: '이처럼 사소한 것들', author: '클레어 키건' },
]
const bookSourceText = '도서관 정보나루 · 서울 · 2026.10.04 기준 최근 30일'
// TODO(API): 리뷰 API 생기면 진짜 최근 리뷰로 바꾸기
const recentReviews = [
  { id: 1, isbn: '9791100000001', nickname: '책읽는곰', rating: 4, bookTitle: '책 제목 A', content: '감정을 배우는 과정이 잔잔하게 남아요', authorProfile: { type: 'HORONGI', color: '#8BC34A', imageUrl: null } },
  { id: 2, isbn: '9791100000008', nickname: '밤도서관', rating: 5, bookTitle: '책 제목 B', content: '따뜻해서 하루 만에 읽었어요', authorProfile: { type: 'NONE', color: '#64B5F6', imageUrl: null } },
]
// S1 홈 (첫 버전: 비회원 화면 기준, 가짜 데이터)
// 11/24: [도서관 찾기] 버튼 뺌 → 히어로 카드 글자 줄이 도서관 입구 ('책으로 가는 길'도 히어로 안으로)
// 11/25: 행사 수는 진짜 API (EVT-01 size=0의 totalCount)
export default function HomePage() {
  const { me } = useAuth()
  const isLoggedIn = Boolean(me) // 회원이면 '방금 올라온 리뷰' 보임
  const [eventCount, setEventCount] = useState(null) // null = 받는 중·실패 → '-'

  // 지금 진행 중인 책 행사 수 (kind·status는 서버 기본값 EVENT·ONGOING)
  useEffect(() => {
    let ignore = false // 다 받기 전에 홈을 떠나면 결과 버림
    getEvents({ size: 0 })
      .then((data) => {
        if (!ignore) setEventCount(data.totalCount)
      })
      .catch(() => {}) // 실패해도 홈은 조용히 '-' (퀴즈 3). 오류 내용은 client.js가 콘솔에 남김
    return () => {
      ignore = true
    }
  }, [])

  return (
    <div>
      <HomeHeader />
      <div className="flex flex-col gap-4 p-4">
        {/* 여기에 칸을 위에서부터 하나씩 추가 */}
        <NoticeBanner title={notice} />
        <HeroCard openCount={openLibraryCount} />
        <EventSummaryCard count={eventCount} />
        <RecommendCard />
        <BookSection popularBooks={popularBooks} risingBooks={risingBooks} sourceText={bookSourceText} />
        <Link
          to="/books/search"
          className="flex items-center justify-center gap-1.5 rounded-xl border border-[#d9d9d9] bg-white py-4 text-center text-sm font-medium text-[#212121]"
        >
          <Search size={16} aria-hidden="true" />책 찾기 (제목·저자·기억나는 내용) ›
        </Link>
        {isLoggedIn && <RecentReviews reviews={recentReviews} />}
      </div>
    </div>
  )
}
