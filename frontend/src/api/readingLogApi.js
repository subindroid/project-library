import client from './client'

// 내 서재 (API-LOG-01~04). 회원만, 비로그인이면 401 LOGIN_REQUIRED
// 응답 한 줄 = { id, rating, review, createdAt } (LOG-02·03)

// API-LOG-01 내 서재 목록 (최근에 읽은 것부터). params = { page, size }
// data = { items: [{ id, isbn13, title, author, publisher, coverUrl, rating, review, createdAt }], page, size, totalCount }
export const getMyReadingLogs = (params) => client.get('/me/reading-logs', { params })

// API-LOG-02 읽었어요 + 별점(필수)·리뷰(선택, 300자). body = { isbn13, rating, review }
// 같은 책 두 번이면 409, 금칙어면 400 FORBIDDEN_WORD, 우리 DB에 없는 책은 서버가 카카오로 찾아서 저장
export const createReadingLog = (body) => client.post('/me/reading-logs', body)

// API-LOG-03 별점·리뷰 고치기 (보낸 칸만 바뀜). review: null 이면 리뷰 글만 지움
export const updateReadingLog = (logId, body) => client.patch(`/me/reading-logs/${logId}`, body)

// 내 리뷰 삭제 = LOG-03 review: null (별점·내 서재는 그대로, S12 퀴즈 5)
export const deleteMyReview = (logId) => client.patch(`/me/reading-logs/${logId}`, { review: null })

// API-LOG-04 내 서재에서 빼기 (별점·리뷰 같이 지워짐). data = null
export const deleteReadingLog = (logId) => client.delete(`/me/reading-logs/${logId}`)
