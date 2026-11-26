// S16 공지 mock (API가 생기기 전까지). 수빈 #PR 리뷰: 목록·상세 두 개
// 목록 GET /api/notices?page=&size= → { items: [{ id, title, createdAt }], page, size, totalCount } (content 없음, 최신순)
// 상세 GET /api/notices/{id} → { id, title, content, createdAt }, 숨긴 공지·없는 번호면 404 NOTICE_NOT_FOUND
const notices = [
  {
    id: 4,
    title: '공지 화면이 바뀌었어요',
    content: '공지를 누르면 이제 창으로 크게 볼 수 있어요.\n최근 3일 안에 올라온 공지에는 NEW가 붙어요.',
    createdAt: '2026-11-26T09:00:00+09:00', // NEW 확인용 (72시간 안)
  },
  {
    id: 3,
    title: '서로 서비스 오픈 안내',
    content:
      '서로(書路)가 문을 열었어요.\n지금 갈 수 있는 도서관과 내 취향에 맞는 책을 찾아보세요.\n\n궁금한 점이나 불편한 점이 있으면 언제든 알려 주세요.',
    createdAt: '2026-11-20T10:00:00+09:00',
  },
  {
    id: 2,
    title: '도서관 운영시간 데이터 갱신',
    content: '서울시 도서관 운영시간 정보를 새로 받아왔어요.\n일부 도서관은 운영시간이 바뀌었을 수 있어요.',
    createdAt: '2026-11-18T09:00:00+09:00',
  },
  {
    id: 1,
    title: '추천 기능 점검 안내',
    content: '11월 10일 오전 2시부터 4시까지 책 추천 기능을 점검해요.\n점검 중에는 추천을 받을 수 없어요.',
    createdAt: '2026-11-10T18:00:00+09:00',
  },
]

// 목록: content 빼고
export function makeNoticePage(page = 0, size = 20) {
  const items = notices.slice(page * size, (page + 1) * size).map(({ id, title, createdAt }) => ({ id, title, createdAt }))
  return { items, page, size, totalCount: notices.length }
}

// 상세: 없으면 null
export function findNotice(id) {
  return notices.find((n) => n.id === id) ?? null
}
