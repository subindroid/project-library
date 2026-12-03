import client from './client'

// API-BOOK-01 인기 도서. 응답 data = { listType, ageGroup, gender, periodStart, baseDate, items, page, size, totalCount }
// items 한 줄 = { ranking, isbn13, title, author, coverUrl } (ranking은 공동 순위 있음)
// 급상승(TRENDING)은 ageGroup·gender·periodStart = null. 아직 수집 전이면 baseDate = null, items = [] (#74)
export const getPopularBooks = (params) => client.get('/books/popular', { params })

// API-BOOK-02 제목·저자 책 검색 (누구나, S14 [제목·저자로], #119). 카카오 정확도순
// params = { query, page, size } → { query, items: [{ isbn13, title, author, publisher, coverUrl }], page, size, totalCount, hasNext }
// [더 보기]는 hasNext로 (totalCount는 대략값). 검색어 없음·100자 넘음 400, 카카오 실패·오늘 몫 다 씀 502
export const searchBooks = (params) => client.get('/books/search', { params })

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
// params = { sort: LATEST | RATING_HIGH | RATING_LOW, page, size }. 비회원이면 401
export const getBookReviews = (isbn13, params) => client.get(`/books/${isbn13}/reviews`, { params })

// API-BOOK-06 오늘의 책 (누구나, 모두 같은 책). data = { date, isbn13, title, author, coverUrl } 또는 null(뽑을 책 없음)
export const getTodayBook = () => client.get('/books/today')

// API-BOOK-07 방금 올라온 리뷰 (누구나). 비회원이면 review·authorName·authorProfile = null
// 전체 리뷰가 3개 미만이면 [] → 홈은 칸을 안 그림
export const getRecentReviews = (params) => client.get('/reviews/recent', { params })

// API-AI-04 AI 책찾기 (회원만, S14-2). body = { mode: PLOT | QUOTE, text } (200자까지)
// data = { mode, matches: [최대 3], similar: [최대 2] }, 한 권 = { isbn13, title, author, coverUrl, reason }
// 둘 다 비면 "찾지 못했어요"(200), 실패 503 AI_FAILED, 비회원 401
// 서버가 줄거리 40초·구절 30초 안에 끝내거나 503 → 화면은 조금 더 길게 기다림 (서버 실패가 먼저 오게, #103)
const AI_BOOK_SEARCH_TIMEOUT = { PLOT: 45000, QUOTE: 35000 }
export const searchBooksByAi = (mode, text) =>
  client.post('/ai/book-search', { mode, text }, { timeout: AI_BOOK_SEARCH_TIMEOUT[mode] })
