import client from './client'
import { makeReviewPage } from '../mocks/bookReviews'

// API-BOOK-01 인기 도서. 응답 data = { listType, ageGroup, gender, periodStart, baseDate, items, page, size, totalCount }
// items 한 줄 = { ranking, isbn13, title, author, coverUrl } (ranking은 공동 순위 있음)
// 급상승(TRENDING)은 ageGroup·gender·periodStart = null. 아직 수집 전이면 baseDate = null, items = [] (#74)
export const getPopularBooks = (params) => client.get('/books/popular', { params })

// API-BOOK-03 책 상세. 없는 책이면 404 BOOK_NOT_FOUND
// 로그인했으면 myReadingLog·latestReviews(최신 3개)를 채움, 비회원은 null·[] (#74)
// kdc·kdcName = 주제 (없으면 null → 주제 칩 숨김)
export const getBook = (isbn13) => client.get(`/books/${isbn13}`)

// API-BOOK-05 소장 도서관. 8초 넘음·정보나루 몫 다 씀·오류도 200 + data.status (TIMEOUT·SERVICE_LIMIT·ERROR)
// 실패면 예전 결과(checkedAt + libraries)를 같이 줌 (11/23 결정)
// lat·lng는 위치를 허용했을 때만 (undefined면 axios가 주소에서 뺌 → 서버가 구 이름순)
export const getBookLibraries = (isbn13, params) => client.get(`/books/${isbn13}/libraries`, { params })

// API-BOOK-04 리뷰 전체 (회원만). 응답 data = { items, page, size, totalCount }
// 정렬·나누기·내 리뷰 맨 위는 서버가 함 → 화면은 받은 대로 그림
// TODO(API BOOK-04, 6.6): 서버가 나오면 아래 가짜를 지우고 이 한 줄로
//   export const getBookReviews = (isbn13, params) => client.get(`/books/${isbn13}/reviews`, { params })
export function getBookReviews(isbn13, { sort = 'LATEST', page = 0, size = 20 } = {}) {
  return new Promise((resolve) => setTimeout(() => resolve(makeReviewPage(isbn13, sort, page, size)), 300))
}

// API-BOOK-06 오늘의 책 (누구나, 모두 같은 책). data = { date, isbn13, title, author, coverUrl } 또는 null(뽑을 책 없음)
export const getTodayBook = () => client.get('/books/today')

// API-BOOK-07 방금 올라온 리뷰 (누구나). 비회원이면 review·authorName·authorProfile = null
// 전체 리뷰가 3개 미만이면 [] → 홈은 칸을 안 그림
export const getRecentReviews = (params) => client.get('/reviews/recent', { params })
