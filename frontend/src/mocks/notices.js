// S16 공지 mock (API-COMMON-05 GET /api/notices 가 생기기 전까지)
// 칸은 DB 표 notice 기준: id, title, content, createdAt (visible=false인 공지는 서버가 빼고 줄 것)
// 응답 모양은 다른 목록 API처럼 { items, page, size, totalCount }, 최신순
const items = [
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

export function makeNoticePage(page = 0, size = 20) {
  return { items: items.slice(page * size, (page + 1) * size), page, size, totalCount: items.length }
}
