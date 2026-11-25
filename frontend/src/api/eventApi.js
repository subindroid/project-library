import client from './client'

// API-EVT-01 행사 목록 (S4, 홈 행사 수). 응답 data = { items, page, size, totalCount }
// - kind·status를 안 보내면 서버 기본값 EVENT·ONGOING (#68)
// - 안 고른 칩(undefined·null)은 axios가 주소에서 빼 줌 → 서버는 '전체'로 봄 (퀴즈 1)
// - size는 0~100. 0이면 items = [], totalCount만 (홈 행사 수, 퀴즈 2)
// - 정렬은 서버: 진행 중 = 끝나는 날 순, 진행 예정 = 시작일 순
export const getEvents = (params) => client.get('/events', { params })

// API-EVT-02 행사 상세 (S5). 없는 번호면 404 EVENT_NOT_FOUND (끝난 행사도 상세는 열림)
// 목록 칸 + programText·feeText·targetText·linkUrl·lat·lng (lat·lng는 지금 화면에서 안 씀)
export const getEvent = (id) => client.get(`/events/${id}`)
