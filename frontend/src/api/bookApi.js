import {
  makePopularList,
  POPULAR_BASE_DATE,
  POPULAR_PERIOD_START,
  TRENDING_BASE_DATE,
  trendingBooks,
} from '../mocks/popularBooks'
import { findBookDetail } from '../mocks/bookDetails'
import { makeHoldings } from '../mocks/bookHoldings'
import { makeReviewPage } from '../mocks/bookReviews'

// API-BOOK-01 인기 도서. 응답 data = { listType, ageGroup, gender, periodStart, baseDate, items, page, size, totalCount }
// TODO(API BOOK-01): 서버가 나오면 아래 가짜를 지우고 이 한 줄로 (+ client import)
//   export const getPopularBooks = (params) => client.get('/books/popular', { params })
export function getPopularBooks({ listType = 'POPULAR', ageGroup = 'ALL', gender = 'ALL', page = 0, size = 20 } = {}) {
  let all
  if (listType === 'TRENDING') {
    all = trendingBooks
  } else if (ageGroup === 'TEENS' && gender === 'MALE') {
    all = [] // 0권 확인용
  } else {
    all = makePopularList(ageGroup, gender)
  }
  const items = all.slice(page * size, page * size + size)
  const data = {
    listType,
    ageGroup: listType === 'POPULAR' ? ageGroup : null,
    gender: listType === 'POPULAR' ? gender : null,
    periodStart: listType === 'POPULAR' ? POPULAR_PERIOD_START : null,
    baseDate: listType === 'POPULAR' ? POPULAR_BASE_DATE : TRENDING_BASE_DATE,
    items,
    page,
    size,
    totalCount: all.length,
  }
  return new Promise((resolve) => setTimeout(() => resolve(data), 300))
}
// API-BOOK-03 책 상세. 없는 책이면 404 BOOK_NOT_FOUND
// 서버는 로그인한 회원에게만 myReadingLog·latestReviews를 채워 줌. 가짜는 늘 채워 줌 → 화면이 me로 가림
// TODO(API BOOK-03): 서버가 나오면 아래 가짜를 지우고 이 한 줄로 (+ client import)
//   export const getBook = (isbn13) => client.get(`/books/${isbn13}`)
export function getBook(isbn13) {
  return new Promise((resolve, reject) => {
    setTimeout(() => {
      const book = findBookDetail(isbn13)
      if (book) resolve(book)
      else reject({ code: 'BOOK_NOT_FOUND', message: '책을 찾을 수 없어요.', detail: null, status: 404 })
    }, 300)
  })
}
// API-BOOK-05 소장 도서관. 8초 넘음·정보나루 몫 다 씀은 오류가 아니라 200 + data.status (퀴즈 5)
// lat·lng는 위치를 허용했을 때만 보냄 (없으면 서버가 구 이름순, 퀴즈 3)
// TODO(API BOOK-05): 서버가 나오면 아래 가짜를 지우고 이 한 줄로
//   export const getBookLibraries = (isbn13, params) => client.get(`/books/${isbn13}/libraries`, { params })
export function getBookLibraries(isbn13, { lat, lng } = {}) {
  const location = lat != null ? { lat, lng } : null
  // 1.2초 기다림: "찾는 중…"이 보이는지 확인용
  return new Promise((resolve) => setTimeout(() => resolve(makeHoldings(isbn13, location)), 1200))
}
// API-BOOK-04 리뷰 전체 (회원만). 응답 data = { items, page, size, totalCount }
// 정렬·나누기·내 리뷰 맨 위는 서버가 함 → 화면은 받은 대로 그림 (퀴즈 2·3·4)
// TODO(API BOOK-04): 서버가 나오면 아래 가짜를 지우고 이 한 줄로
//   export const getBookReviews = (isbn13, params) => client.get(`/books/${isbn13}/reviews`, { params })
export function getBookReviews(isbn13, { sort = 'LATEST', page = 0, size = 20 } = {}) {
  return new Promise((resolve) => setTimeout(() => resolve(makeReviewPage(isbn13, sort, page, size)), 300))
}
