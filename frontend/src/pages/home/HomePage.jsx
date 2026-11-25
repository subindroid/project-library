import { useEffect, useState } from 'react'
import HomeHeader from '../../components/home/HomeHeader'
import NoticeBanner from '../../components/home/NoticeBanner'
import { Link } from 'react-router-dom'
import HeroCard from '../../components/home/HeroCard'
import EventSummaryCard from '../../components/home/EventSummaryCard'
import RecommendCard from '../../components/home/RecommendCard'
import BookSection from '../../components/home/BookSection'
import RecentReviews from '../../components/home/RecentReviews'
import { useAuth } from '../../context/AuthContext'
import { getEvents } from '../../api/eventApi'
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
// TODO(API BOOK-07, 6.6): 서버가 나오면 진짜 최근 리뷰로
// 칸 이름은 API 목록 v2 BOOK-07 그대로 (isbn13·title·coverUrl·authorName·rating·review·createdAt)
// + authorProfile(11/23 요청), id(reading_log 번호, #71 리뷰에서 6.6에 넣기로)
const recentReviews = [
  {
    id: 1,
    isbn13: '9791100000001',
    title: '소년이 온다',
    coverUrl: null,
    authorName: '책읽는곰',
    authorProfile: { type: 'HORONGI', color: '#8BC34A', imageUrl: null },
    rating: 4,
    review: '감정을 배우는 과정이 잔잔하게 남아요',
    createdAt: '2026-11-25T09:10:00+09:00',
  },
  {
    id: 2,
    isbn13: '9791100000008',
    title: '급류',
    coverUrl: null,
    authorName: '밤도서관',
    authorProfile: { type: 'NONE', color: '#64B5F6', imageUrl: null },
    rating: 5,
    review: '따뜻해서 하루 만에 읽었어요',
    createdAt: '2026-11-25T08:40:00+09:00',
  },
]
// S1 홈 (첫 버전: 비회원 화면 기준, 가짜 데이터)
// 11/24: [도서관 찾기] 버튼 뺌 → 히어로 카드 글자 줄이 도서관 입구 ('책으로 가는 길'도 히어로 안으로)
// 11/25: 행사 수는 진짜 API (EVT-01 size=0의 totalCount, #70) / 비회원도 리뷰 칸 보임, 글·작성자 가림 (#71)
export default function HomePage() {
  const { me } = useAuth()
  const isLoggedIn = Boolean(me)
  // 비회원이면 서버(BOOK-07)가 review·authorName·authorProfile을 null로 줌 (11/25 결정 로그)
  // 그전까지 가짜도 같은 모양
  const reviews = isLoggedIn
    ? recentReviews
    : recentReviews.map((item) => ({ ...item, review: null, authorName: null, authorProfile: null }))
  const [eventCount, setEventCount] = useState(null) // null = 받는 중·실패 → '-'

  // 지금 진행 중인 책 행사 수 (kind·status는 서버 기본값 EVENT·ONGOING)
  useEffect(() => {
    let ignore = false // 다 받기 전에 홈을 떠나면 결과 버림
    getEvents({ size: 0 })
      .then((data) => {
        if (!ignore) setEventCount(data.totalCount)
      })
      .catch(() => {}) // 실패해도 홈은 조용히 '-'. 오류 내용은 client.js가 콘솔에 남김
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
        {/* 누구에게나 보임. 가릴지는 카드가 review로 정함 */}
        <RecentReviews reviews={reviews} />
      </div>
    </div>
  )
}
