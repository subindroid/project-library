import {
  makePopularList,
  POPULAR_BASE_DATE,
  POPULAR_PERIOD_START,
  TRENDING_BASE_DATE,
  trendingBooks,
} from '../mocks/popularBooks'
import { findBookDetail } from '../mocks/bookDetails'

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
