import { makePopularList, trendingBooks } from './popularBooks'

// TODO(API BOOK-03): 책 상세 API가 나오면 이 파일은 지움 (bookApi.js의 getBook만 바꾸면 됨)
// 칸 이름은 API 목록 v2 BOOK-03 응답과 같게. 표지(coverUrl)는 전부 null → 기본 표지
// 확인용 ISBN (S11 인기 도서 '전체·전체' 1~3위와 같은 번호)
//   9791100000001 소년이 온다: 내 리뷰 있음 + 다른 리뷰(탈퇴한 회원 포함) + 긴 소개 → [더보기]
//   9791100000002 불편한 편의점: 내 기록은 별점만(리뷰 글 없음) + 소개 없음 → '정보 없음'
//   9791100000003 아몬드: 리뷰 0개 + 카카오 소개(짧음)
//   9780000000000: 없는 책 → 404 BOOK_NOT_FOUND
//   그 밖의 인기 도서 번호: 제목·저자만 있는 기본 책

const details = {
  '9791100000001': {
    isbn13: '9791100000001',
    title: '소년이 온다',
    author: '한강',
    publisher: '창비',
    pubYear: 2014,
    coverUrl: null,
    description:
      '1980년 5월의 광주를 배경으로 한 장편소설이에요.\n한 소년의 죽음을 가운데 두고, 그를 기억하는 여러 사람의 목소리가 장마다 이어져요.\n살아남은 사람들이 그날 이후를 어떻게 견뎌 왔는지 조용한 문장으로 따라가요.\n(가짜 데이터: 3줄을 넘겨서 [더보기]가 보이는지 확인용)',
    descriptionSource: 'D4L',
    ratingAverage: 4.6,
    reviewCount: 45,
    myReadingLog: { id: 77, rating: 5, review: '마지막 장에서 오래 멈췄어요.', createdAt: '2026-11-12T20:11:00+09:00' },
    // 서버는 최신 3개를 줌. 내 리뷰가 섞여 있을 수 있음 → 화면이 빼고 보여 줌 (퀴즈 8)
    latestReviews: [
      { id: 91, authorName: '밤산책', rating: 5, review: '천천히 읽어야 하는 책이었어요.', createdAt: '2026-11-20T22:03:00+09:00' },
      { id: 77, authorName: '책읽는호롱이', rating: 5, review: '마지막 장에서 오래 멈췄어요.', createdAt: '2026-11-12T20:11:00+09:00' },
      { id: 90, authorName: '탈퇴한 회원', rating: 4, review: '읽고 나서 한동안 아무것도 못 했어요.', createdAt: '2026-11-10T09:30:00+09:00' },
    ],
  },
  '9791100000002': {
    isbn13: '9791100000002',
    title: '불편한 편의점',
    author: '김호연',
    publisher: '나무옆의자',
    pubYear: 2021,
    coverUrl: null,
    description: null,
    descriptionSource: null,
    ratingAverage: 4.0,
    reviewCount: 2,
    myReadingLog: { id: 80, rating: 4, review: null, createdAt: '2026-11-15T13:00:00+09:00' },
    latestReviews: [
      { id: 95, authorName: '종로책방', rating: 4, review: '따뜻한데 가볍지 않아요.', createdAt: '2026-11-18T18:20:00+09:00' },
      { id: 93, authorName: '퇴근길독서', rating: 3, review: '중간부터 술술 읽혀요.', createdAt: '2026-11-16T08:10:00+09:00' },
    ],
  },
  '9791100000003': {
    isbn13: '9791100000003',
    title: '아몬드',
    author: '손원평',
    publisher: '창비',
    pubYear: 2017,
    coverUrl: null,
    description: '감정을 잘 느끼지 못하는 소년이 친구들을 만나며 달라져 가는 이야기예요. (가짜 데이터: 카카오 소개)',
    descriptionSource: 'KAKAO',
    ratingAverage: null,
    reviewCount: 0,
    myReadingLog: null,
    latestReviews: [],
  },
}

// 상세가 없는 인기 도서 번호 → 제목·저자만 있는 기본 책
function basicBook(isbn13) {
  const found = [...makePopularList('ALL', 'ALL'), ...trendingBooks].find((b) => b.isbn13 === isbn13)
  if (!found) return null
  return {
    isbn13,
    title: found.title,
    author: found.author,
    publisher: null,
    pubYear: null,
    coverUrl: null,
    description: null,
    descriptionSource: null,
    ratingAverage: null,
    reviewCount: 0,
    myReadingLog: null,
    latestReviews: [],
  }
}

// 없으면 null. 화면이 고쳐도 원본이 안 바뀌게 복사해서 줌
export function findBookDetail(isbn13) {
  const book = details[isbn13] ?? basicBook(isbn13)
  return book ? structuredClone(book) : null
}
// ── 내 기록 저장 흉내 (LOG-02·03 가짜용). 새로고침하면 처음 데이터로 돌아감 ──
// 진짜는 서버 DB에 저장 → S12로 돌아가면 BOOK-03을 다시 불러서 버튼이 바뀜

function findByLogId(logId) {
  return Object.values(details).find((b) => b.myReadingLog?.id === logId) ?? null
}

// 내 기록을 책 상세에 반영 (리뷰 수·최신 리뷰도 같이)
function applyMyLog(book, rating, review) {
  const prev = book.myReadingLog
  const log = {
    id: prev?.id ?? Date.now(),
    rating,
    review,
    createdAt: prev?.createdAt ?? new Date().toISOString(), // 읽은 날짜 = 처음 저장한 날
  }
  book.myReadingLog = log
  book.reviewCount += (review ? 1 : 0) - (prev?.review ? 1 : 0)
  if (book.ratingAverage == null) book.ratingAverage = rating
  book.latestReviews = book.latestReviews.filter((r) => r.id !== log.id)
  if (review) book.latestReviews.unshift({ id: log.id, authorName: '나', rating, review, createdAt: log.createdAt })
  return structuredClone(log)
}

// 새로 (LOG-02). 상세가 없는 인기 도서면 기본 책을 만들어서 거기에 저장. 없는 책이면 null
export function createMyLog(isbn13, rating, review) {
  if (!details[isbn13]) {
    const basic = basicBook(isbn13)
    if (!basic) return null
    details[isbn13] = basic
  }
  return applyMyLog(details[isbn13], rating, review)
}

// 고치기 (LOG-03)
export function updateMyLog(logId, rating, review) {
  const book = findByLogId(logId)
  return book ? applyMyLog(book, rating, review) : null
}

// 리뷰 글만 지우기 (LOG-03 review: null). 별점·내 서재는 그대로
export function removeMyReview(logId) {
  const book = findByLogId(logId)
  if (book) applyMyLog(book, book.myReadingLog.rating, null)
}
