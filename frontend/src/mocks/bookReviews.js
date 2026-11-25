import { toDateText } from './dateText'

// TODO(API BOOK-04): 리뷰 전체 API가 나오면 이 파일은 지움 (bookApi.js의 getBookReviews만 바꾸면 됨)
// 확인용: 9791100000001 소년이 온다 = 45개(내 리뷰 포함) → 20 + 20 + 5, [더 보기] 2번
//         9791100000002 불편한 편의점 = 2개(내 기록은 별점만이라 목록에 없음) / 그 밖 = 0개

const NAMES = ['밤산책', '종로책방', '퇴근길독서', '책읽는곰', '탈퇴한 회원', '북촌산책', '새벽두시', '마포책벌레']
// 프로필 배경색 (S8-1 9색 중 몇 개). 탈퇴 회원은 서버가 호롱이 기본으로 줌
const COLORS = ['#FFB84D', '#8BC34A', '#64B5F6', '#BA68C8', '#4A4A4A', null]
const TEXTS = [
  '천천히 읽어야 하는 책이었어요.',
  '두 번 읽었는데 두 번째가 더 좋았어요.',
  '읽고 나서 한동안 아무것도 못 했어요.',
  '생각보다 술술 읽혔어요.',
  '추천받아 읽었는데 오래 남아요.',
]

// 가짜 리뷰 count개: 하루씩 전, 별점은 섞어서
function makeReviews(count, startId) {
  return Array.from({ length: count }, (_, i) => ({
    id: startId + i,
    authorName: NAMES[i % NAMES.length],
    authorProfile:
      NAMES[i % NAMES.length] === '탈퇴한 회원'
        ? { type: 'HORONGI', color: null, imageUrl: null }
        : { type: i % 3 === 0 ? 'NONE' : 'HORONGI', color: COLORS[i % COLORS.length], imageUrl: null },
    rating: ((i * 7) % 5) + 1,
    review: TEXTS[i % TEXTS.length],
    createdAt: `${toDateText(-i)}T12:00:00+09:00`,
  }))
}

const MY_REVIEW = { id: 77, authorName: '책읽는호롱이', rating: 5, review: '마지막 장에서 오래 멈췄어요.', createdAt: '2026-11-12T20:11:00+09:00' }

const reviewsByIsbn = {
  '9791100000001': { mine: MY_REVIEW, others: makeReviews(44, 100) },
  '9791100000002': {
    mine: null,
    others: [
      { id: 95, authorName: '종로책방', rating: 4, review: '따뜻한데 가볍지 않아요.', createdAt: '2026-11-18T18:20:00+09:00' },
      { id: 93, authorName: '퇴근길독서', rating: 3, review: '중간부터 술술 읽혀요.', createdAt: '2026-11-16T08:10:00+09:00' },
    ],
  },
}

// 서버 흉내: 정렬 → 내 리뷰를 맨 위에 한 번 → page로 자르기 (퀴즈 2·3·4)
const byLatest = (a, b) => b.createdAt.localeCompare(a.createdAt)
const SORTERS = {
  LATEST: byLatest,
  RATING_HIGH: (a, b) => b.rating - a.rating || byLatest(a, b),
  RATING_LOW: (a, b) => a.rating - b.rating || byLatest(a, b),
}

export function makeReviewPage(isbn13, sort, page, size) {
  const found = reviewsByIsbn[isbn13] ?? { mine: null, others: [] }
  const sorted = [...found.others].sort(SORTERS[sort] ?? byLatest)
  const all = found.mine ? [found.mine, ...sorted] : sorted
  return { items: all.slice(page * size, page * size + size), page, size, totalCount: all.length }
}
