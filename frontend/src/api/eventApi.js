import { events, toDateText } from '../mocks/events'

// API-EVT-01 행사 목록. 응답 data = { items, page, size, totalCount }
// TODO(API 6.1·EVT-01): 서버가 나오면 아래 가짜 getEvents를 지우고 이 한 줄로 바꿈 (+ client import)
//   export const getEvents = (params) => client.get('/events', { params })
// 지금은 서버 규칙(API 목록 v2 2-4)을 흉내 내서 가짜 데이터를 거름
export function getEvents({ kind = 'EVENT', status = 'ONGOING', target, fee, libraryId, page = 0, size = 20 } = {}) {
  const today = toDateText(0)
  const matched = events
    .filter((e) => e.kind === kind)
    // 진행 중 = 시작일 ≤ 오늘 ≤ 끝나는 날 / 진행 예정 = 시작일 > 오늘 (끝난 행사는 어디에도 없음)
    .filter((e) => (status === 'ONGOING' ? e.startDate <= today && today <= e.endDate : e.startDate > today))
    // 대상: BOTH(누구나)는 어린이·성인 어느 쪽을 골라도 나옴
    .filter((e) => !target || e.targetGroup === target || e.targetGroup === 'BOTH')
    // 요금: 빈칸(null)은 무료·유료 어느 쪽에도 안 나옴
    .filter((e) => !fee || (fee === 'FREE' ? e.free === true : e.free === false))
    .filter((e) => libraryId == null || e.libraryId === libraryId)
    // 정렬: 진행 중은 끝나는 날 빠른 순, 진행 예정은 시작일 빠른 순
    .sort((a, b) =>
      status === 'ONGOING' ? a.endDate.localeCompare(b.endDate) : a.startDate.localeCompare(b.startDate),
    )
  const items = matched.slice(page * size, page * size + size)
  // 서버처럼 조금 기다렸다 줌 (스켈레톤 확인용)
  return new Promise((resolve) => {
    setTimeout(() => resolve({ items, page, size, totalCount: matched.length }), 300)
  })
}
