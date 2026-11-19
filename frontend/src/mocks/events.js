// TODO(API 6.1·EVT-01): 행사 API가 나오면 이 파일은 지움 (eventApi.js의 getEvents만 바꾸면 됨)
// 칸 이름은 API 목록 v2 EVT-01 응답과 같게
// 날짜는 "오늘 기준 며칠 뒤"로 계산 → 언제 열어도 진행 중·진행 예정이 다 보임

// 오늘 + offset일 → "2026-11-19" (toISOString은 UTC라 밤 9시 전후로 하루 밀려서 안 씀)
export function toDateText(offset = 0) {
  const d = new Date()
  d.setDate(d.getDate() + offset)
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${mm}-${dd}`
}

const day = toDateText

// 확인용: 504 = 요금 빈칸(무료·유료 어느 쪽에도 안 나옴), 509 = 끝난 행사(어디에도 안 나옴)
// 503·504·508 = 도서관 아닌 곳 (libraryId null → place를 보여 줌)
export const events = [
  { id: 501, title: '그림책 낭독회', kind: 'EVENT', startDate: day(0), endDate: day(0), timeText: '14:00~15:00', libraryId: 2, libraryName: '정독도서관', place: '정독도서관 2층 어린이실', targetGroup: 'CHILD', free: true, category: '교육/체험', imageUrl: null },
  { id: 502, title: '필사 모임: 시를 옮겨 적는 밤', kind: 'EVENT', startDate: day(-1), endDate: day(2), timeText: '19:00~21:00', libraryId: 2, libraryName: '정독도서관', place: '정독도서관 세미나실', targetGroup: 'ADULT', free: true, category: '교육/체험', imageUrl: null },
  { id: 503, title: '북토크: 작가와의 만남', kind: 'EVENT', startDate: day(3), endDate: day(3), timeText: '15:00~16:30', libraryId: null, libraryName: null, place: '동네책방 ○○', targetGroup: 'ADULT', free: false, category: '강연', imageUrl: null },
  { id: 504, title: '북마켓 in 서울', kind: 'EVENT', startDate: day(5), endDate: day(6), timeText: '11:00~17:00', libraryId: null, libraryName: null, place: '서울도서관 앞', targetGroup: 'BOTH', free: null, category: '축제', imageUrl: null },
  { id: 505, title: '어린이 독서 교실', kind: 'PROGRAM', startDate: day(-20), endDate: day(40), timeText: '매주 토 10:00~11:30', libraryId: 3, libraryName: '마포중앙도서관', place: '마포중앙도서관 1층', targetGroup: 'CHILD', free: true, category: '교육/체험', imageUrl: null },
  { id: 506, title: '어른을 위한 글쓰기 수업', kind: 'PROGRAM', startDate: day(-5), endDate: day(25), timeText: '매주 수 19:00~21:00', libraryId: 2, libraryName: '정독도서관', place: '정독도서관 강의실', targetGroup: 'ADULT', free: false, category: '교육/체험', imageUrl: null },
  { id: 507, title: '겨울 방학 독서 캠프', kind: 'PROGRAM', startDate: day(10), endDate: day(45), timeText: '평일 10:00~12:00', libraryId: 3, libraryName: '마포중앙도서관', place: '마포중앙도서관 강당', targetGroup: 'CHILD', free: true, category: '교육/체험', imageUrl: null },
  { id: 508, title: '시민 인문학 강좌', kind: 'PROGRAM', startDate: day(7), endDate: day(60), timeText: '매주 금 19:30~21:00', libraryId: null, libraryName: null, place: '서울시민청', targetGroup: 'BOTH', free: true, category: '강연', imageUrl: null },
  { id: 509, title: '지난 행사 (보이면 안 됨)', kind: 'EVENT', startDate: day(-10), endDate: day(-8), timeText: '10:00', libraryId: 2, libraryName: '정독도서관', place: '정독도서관', targetGroup: 'BOTH', free: true, category: '교육/체험', imageUrl: null },
  { id: 510, title: '도서관 영화 상영회', kind: 'EVENT', startDate: day(1), endDate: day(1), timeText: '18:00~20:00', libraryId: 3, libraryName: '마포중앙도서관', place: '마포중앙도서관 시청각실', targetGroup: 'BOTH', free: true, category: '공연', imageUrl: null },
]

// S5 상세에만 있는 칸 (API-EVT-02). 행사 번호 → 칸. 목록(EVT-01)에는 안 나옴
// 확인용: 501 = 안내가 길어서 [더보기] / 502 = 이미지 주소가 깨짐 → 호롱이 기본 / 503 = 유료 + 요금 문구, 신청 주소 없음
//        504 = 요금 빈칸·대상 원문 없음 → "정보 없음"·"누구나" / 509 = 끝난 행사
export const eventDetails = {
  501: {
    programText:
      '그림책을 함께 소리 내어 읽고 이야기를 나누는 시간이에요.\n이번 달 그림책은 계절과 날씨를 주제로 골랐어요.\n읽은 뒤에는 책 속 장면을 따라 그려 보는 활동이 이어져요.\n준비물은 없고, 색연필과 종이는 도서관에서 드려요.\n보호자는 어린이실 밖 쉼터에서 기다려 주세요.',
    feeText: null,
    targetText: '초등 1~3학년',
    linkUrl: 'https://www.example.com/events/501',
  },
  502: {
    imageUrl: 'https://example.invalid/poster-502.jpg',
    programText: '좋아하는 시를 한 편씩 골라 천천히 옮겨 적어요.',
    feeText: null,
    targetText: '성인',
    linkUrl: 'https://www.example.com/events/502',
  },
  503: { programText: null, feeText: '10,000원 (음료 포함)', targetText: '성인', linkUrl: null },
  504: {
    programText: '서울의 동네 책방들이 모여 책과 굿즈를 파는 장터예요.',
    feeText: null,
    targetText: null,
    linkUrl: 'https://www.example.com/events/504',
  },
  509: {
    programText: '이미 끝난 행사예요. 상세 화면 확인용.',
    feeText: null,
    targetText: '누구나',
    linkUrl: 'https://www.example.com/events/509',
  },
}
