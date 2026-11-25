import { toDateText } from './dateText'

// TODO(API BOOK-01): 인기 도서 조회 API가 나오면 이 파일은 지움 (bookApi.js의 getPopularBooks만 바꾸면 됨)
// 칸 이름은 API 목록 v2 BOOK-01 응답과 같게. 표지(coverUrl)는 전부 null → 기본 표지로 보임
// 확인용: 10대(TEENS) + 남성(MALE) = 0권 → "조건에 맞는 인기 도서가 없어요"

const baseBooks = [
  { title: '소년이 온다', author: '한강' },
  { title: '불편한 편의점', author: '김호연' },
  { title: '아몬드', author: '손원평' },
  { title: '달러구트 꿈 백화점', author: '이미예' },
  { title: '작별하지 않는다', author: '한강' },
  { title: '세이노의 가르침', author: '세이노' },
  { title: '모순', author: '양귀자' },
  { title: '급류', author: '정대건' },
  { title: '이처럼 사소한 것들', author: '클레어 키건' },
  { title: '채식주의자', author: '한강' },
  { title: '트렌드 코리아 2026', author: '김난도 외' },
  { title: '흔한남매', author: '흔한남매' },
]
// 가짜 ISBN은 책마다 하나 (순위가 바뀌어도 같은 책 = 같은 번호, S12 상세와 맞음)
const bookIsbn = (index) => `979110${String(index + 1).padStart(7, '0')}`
const AGE_ORDER = ['ALL', 'TEENS', 'TWENTIES', 'THIRTIES', 'FORTIES', 'FIFTIES_PLUS']
const GENDER_ORDER = ['ALL', 'FEMALE', 'MALE']

// 인기 대출 100권 (조건마다 순서가 조금씩 다르게 → 드롭다운 바꾸면 목록이 바뀌는 게 보임)
export function makePopularList(ageGroup, gender) {
  const shift = AGE_ORDER.indexOf(ageGroup) * 3 + GENDER_ORDER.indexOf(gender)
  return Array.from({ length: 100 }, (_, i) => {
    const bookIndex = (i + shift) % baseBooks.length
    const book = baseBooks[bookIndex]
    return {
      ranking: i + 1,
      // 앞 12권은 진짜 책 → 책 번호, 나머지 '예시 도서 n'은 순위 번호(979119…)
      isbn13: i < baseBooks.length ? bookIsbn(bookIndex) : `979119${String(i + 1).padStart(7, '0')}`,
      title: i < baseBooks.length ? book.title : `예시 도서 ${i + 1}`,
      author: i < baseBooks.length ? book.author : '예시 저자',
      coverUrl: null,
    }
  })
}

// 대출 급상승 5권 (전국, 필터 없음)
export const trendingBooks = baseBooks.slice(6, 11).map((book, i) => ({
  ranking: i + 1,
  isbn13: bookIsbn(i + 6), // slice(6, 11)이라 6번째 책부터
  title: book.title,
  author: book.author,
  coverUrl: null,
}))

// 기준 날짜: 실제로는 서버가 줌. 가짜는 "인기 = 약 3주 전 수집 / 급상승 = 어제"
export const POPULAR_BASE_DATE = toDateText(-19)
export const POPULAR_PERIOD_START = toDateText(-48)
export const TRENDING_BASE_DATE = toDateText(-1)
