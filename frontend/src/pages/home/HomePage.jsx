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
import { getPopularBooks } from '../../api/bookApi'
import { searchLibraries } from '../../api/libraryApi'
import { getDistricts } from '../../api/districtApi'
import { getMyLocation, isInSeoul, loadLastDistrict } from '../../utils/location'
import { Search } from 'lucide-react'

// TODO(API): 공지 API 생기면 진짜 최신 공지 제목으로 바꾸기
const notice = '서로 서비스 오픈 안내'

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

// 홈 '지금 열린 도서관' 셀 범위 정하기 (11/25 승은)
// ① 위치를 이미 허용 + 서울 안 → 내 주변 2km (홈에서 권한 창은 안 띄움: permissions로 상태만 봄, 퀴즈 1)
// ② 아니면 S2·소장 시트에서 마지막으로 고른 구
// ③ 둘 다 없으면(처음 온 사람) 서울 공공도서관 (작은도서관까지 세면 1,100곳+라 너무 큼)
// 서울 밖이면 ①을 건너뜀 (퀴즈 2)
async function decideOpenScope() {
  try {
    const permission = await navigator.permissions?.query({ name: 'geolocation' })
    if (permission?.state === 'granted') {
      // 홈은 오래 기다리지 않음: 최대 3초, 10분 안에 받은 위치는 바로 씀 → 넘으면 고른 구로 (#78 리뷰 4)
      const location = await getMyLocation({ timeout: 3000, maximumAge: 10 * 60 * 1000 })
      if (isInSeoul(location)) {
        return { label: '내 주변 2km', params: { lat: location.lat, lng: location.lng, radiusKm: 2 } }
      }
    }
  } catch {
    // 권한 상태를 못 보는 브라우저 · 위치를 못 받음 → 아래로
  }
  const code = loadLastDistrict()
  if (code) {
    const districts = await getDistricts().catch(() => [])
    const name = districts.find((d) => d.code === code)?.name
    if (name) return { label: name, params: { district: code } }
  }
  return { label: '서울 공공도서관', params: { type: 'PUBLIC,NATIONAL' } }
}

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
  // 지금 열린 도서관: { label: 범위 이름, count: 수 }. count null = 받는 중·실패 → '-곳'
  const [openInfo, setOpenInfo] = useState({ label: null, count: null })

  // 범위 정하고 → S2 [지금 운영 중]과 같은 조건(quick=OPEN_NOW) + 범위, size 0 → totalCount만
  useEffect(() => {
    let ignore = false
    decideOpenScope()
      .then(({ label, params }) =>
        searchLibraries({ quick: 'OPEN_NOW', size: 0, ...params }).then((data) => {
          if (!ignore) setOpenInfo({ label, count: data.totalCount })
        }),
      )
      .catch(() => {}) // 실패해도 홈은 조용히 '-곳'
    return () => {
      ignore = true
    }
  }, [])

  // 책 칸 (BOOK-01). books = { popular, rising } / null = 받는 중
  const [books, setBooks] = useState(null)
  const [booksFailed, setBooksFailed] = useState(false)
  const [booksReload, setBooksReload] = useState(0) // [다시 시도]마다 +1
  // 이달의 인기 기본값: 회원은 내 연령대·성별, 비회원은 전체·전체 (노출 정책 S1, S11과 같음)
  const ageGroup = me?.ageGroup ?? 'ALL'
  const gender = me?.gender ?? 'ALL'

  // 인기·급상승 3권씩 (퀴즈 1: size 3으로 두 번)
  useEffect(() => {
    let ignore = false
    Promise.all([
      getPopularBooks({ listType: 'POPULAR', ageGroup, gender, size: 3 }),
      getPopularBooks({ listType: 'TRENDING', size: 3 }),
    ])
      .then(([popular, rising]) => {
        if (ignore) return
        setBooks({ popular, rising })
        setBooksFailed(false)
      })
      .catch(() => {
        if (!ignore) setBooksFailed(true)
      })
    return () => {
      ignore = true
    }
  }, [ageGroup, gender, booksReload])

  // 히어로 말풍선 '오늘의 책' (10/30 결정: 서버가 하루 한 번 인기 100권에서 랜덤, 모두 같은 책)
  // TODO(API BOOK-06, 6.6): 서버가 나오면 GET /api/books/today 한 번으로
  // 그전까지: 인기 100권(전체·전체) 중 '오늘 날짜로 정한 번호' → 하루 동안 같은 책, 날마다 바뀜
  // 받기 전엔 null → 호롱이는 보이고 말풍선만 안 열림 (퀴즈 2)
  const [todayBook, setTodayBook] = useState(null)
  useEffect(() => {
    let ignore = false
    getPopularBooks({ listType: 'POPULAR', ageGroup: 'ALL', gender: 'ALL', size: 100 })
      .then((data) => {
        // 제목 없는 책(카카오 못 찾음)은 말풍선에 못 쓰니까 뺌 (#75 리뷰 3)
        const candidates = data.items.filter((item) => item.title)
        if (ignore || candidates.length === 0) return
        const now = new Date()
        const dayNumber = now.getFullYear() * 10000 + (now.getMonth() + 1) * 100 + now.getDate() // 예: 20261125
        setTodayBook(candidates[dayNumber % candidates.length])
      })
      .catch(() => {}) // 못 받으면 말풍선만 안 열림
    return () => {
      ignore = true
    }
  }, [])
  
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
        <HeroCard openCount={openInfo.count} openScope={openInfo.label} todayBook={todayBook} />
        <EventSummaryCard count={eventCount} />
        <RecommendCard />
        <BookSection
          popular={books?.popular ?? null}
          rising={books?.rising ?? null}
          failed={booksFailed}
          onRetry={() => {
            setBooksFailed(false)
            setBooks(null)
            setBooksReload((n) => n + 1)
          }}
        />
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
