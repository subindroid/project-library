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
import { getPopularBooks, getRecentReviews, getTodayBook } from '../../api/bookApi'
import { searchLibraries } from '../../api/libraryApi'
import { getDistricts } from '../../api/districtApi'
import { getMyLocation, isInSeoul, loadLastDistrict } from '../../utils/location'
import { getNotices } from '../../api/noticeApi'
import Skeleton from '../../components/common/Skeleton'

// 홈 '지금 열린 도서관' 셀 범위 정하기 (11/25 승은)
// ① 위치를 이미 허용 + 서울 안 → 내 주변 2km (홈에서 권한 창은 안 띄움: permissions로 상태만 봄)
// ② 아니면 S2·소장 시트에서 마지막으로 고른 구
// ③ 둘 다 없으면(처음 온 사람) 서울 공공도서관 (작은도서관까지 세면 1,100곳+라 너무 큼)
// 서울 밖이면 ①을 건너뜀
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
  // 방금 올라온 리뷰 (BOOK-07). 비회원이면 서버가 review·authorName·authorProfile을 null로 줌
  // 로그인 상태가 바뀌면 다시 받음 (서버가 로그인 여부로 가리니까)
  // 못 받으면 [] → 칸이 안 보임
  const [reviews, setReviews] = useState([])
  useEffect(() => {
    let ignore = false
    getRecentReviews({ size: 3 })
      .then((data) => {
        if (!ignore) setReviews(data)
      })
      .catch(() => {
        if (!ignore) setReviews([])
      })
    return () => {
      ignore = true
    }
  }, [isLoggedIn])

  // 공지 줄 = 최신 공지 1개 (COMMON-05 size=1)
  // undefined = 받는 중(스켈레톤) / null = 없음·실패(칸 숨김) (수빈 제안: 툭 튀어나오지 않게)
  const [notice, setNotice] = useState(undefined)
  useEffect(() => {
    let ignore = false
    getNotices({ page: 0, size: 1 })
      .then((data) => {
        if (!ignore) setNotice(data.items[0] ?? null)
      })
      .catch(() => {
        if (!ignore) setNotice(null)
      })
    return () => {
      ignore = true
    }
  }, [])

  const [eventCount, setEventCount] = useState(null) // null = 받는 중·실패 → '-'
    const [programCount, setProgramCount] = useState(null) // 진행 중 책 프로그램 수 (8.8 띠). null = 받는 중·실패 → '-'
  // 지금 열린 도서관: { label: 범위 이름, count: 수 }. count null = 받는 중·실패 → '-곳'
  // params = 센 범위 그대로 S2에 넘겨서, 눌렀을 때 같은 조건으로 바로 검색 (12/7 QA BUG-15)
  const [openInfo, setOpenInfo] = useState({ label: null, count: null, params: null })

  // 범위 정하고 → S2 [지금 운영 중]과 같은 조건(quick=OPEN_NOW) + 범위, size 0 → totalCount만
  useEffect(() => {
    let ignore = false
    decideOpenScope()
      .then(({ label, params }) =>
        searchLibraries({ quick: 'OPEN_NOW', size: 0, ...params }).then((data) => {
          if (!ignore) setOpenInfo({ label, count: data.totalCount, params })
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

  // 인기·급상승 3권씩 (size 3으로 두 번 부름)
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

  // 히어로 말풍선 '오늘의 책' (BOOK-06): 서버가 하루 한 번 인기 100권에서 랜덤, 모두 같은 책
  // null(뽑을 책 없음) · 제목 없음 · 실패 → 호롱이는 보이고 말풍선만 안 열림
  const [todayBook, setTodayBook] = useState(null)
  useEffect(() => {
    let ignore = false
    getTodayBook()
      .then((data) => {
        if (!ignore && data?.title) setTodayBook(data)
      })
      .catch(() => {})
    return () => {
      ignore = true
    }
  }, [])
  
  // 지금 진행 중인 책 행사 수 · 책 프로그램 수 (status는 서버 기본값 ONGOING, kind 기본 EVENT)
  useEffect(() => {
    let ignore = false // 다 받기 전에 홈을 떠나면 결과 버림
    getEvents({ size: 0 })
      .then((data) => {
        if (!ignore) setEventCount(data.totalCount)
      })
      .catch(() => {}) // 실패해도 홈은 조용히 '-'. 오류 내용은 client.js가 콘솔에 남김
    getEvents({ kind: 'PROGRAM', size: 0 }) // 8.8 프로그램 띠
      .then((data) => {
        if (!ignore) setProgramCount(data.totalCount)
      })
      .catch(() => {})
    return () => {
      ignore = true
    }
  }, [])

  return (
    <div>
      <HomeHeader />
      {/* 12/2 피드백: 칸 사이 여백 넓게(gap-7), 공지는 맨 위 말고 추천 띠 아래, 책 찾기는 책 칸 위로
          히어로는 헤더에 바로 붙임(위 여백 0, 12/3 승은) */}
      <div className="flex flex-col gap-7 px-4 pb-4">
        <HeroCard openCount={openInfo.count} openScope={openInfo.label} openParams={openInfo.params} todayBook={todayBook} />
        <EventSummaryCard eventCount={eventCount} programCount={programCount} />
        <RecommendCard />
        {notice === undefined ? <Skeleton className="h-11 w-full rounded-xl" /> : <NoticeBanner notice={notice} />}
        {/* 12/3 승은 그림 (896×128, 오른쪽 돋보기·책). 왼쪽 60%에 글씨 */}
        <Link
          to="/books/search"
          className="flex aspect-[7/1] min-h-12 flex-col justify-center rounded-[3px] bg-[#323135] bg-[url('/brand/find-button.webp')] bg-cover bg-right pl-4"
        >
          <span className="font-['Gowun_Batang'] text-[15px] font-bold text-[#FFF8EE]">책 찾기 ›</span>
          <span className="font-['Gowun_Dodum'] text-[11px] text-[#FFF8EE]/70">제목·저자·기억나는 내용으로</span>
        </Link>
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
        {/* 누구에게나 보임. 가릴지는 카드가 review로 정함 */}
        <RecentReviews reviews={reviews} />
      </div>
    </div>
  )
}
