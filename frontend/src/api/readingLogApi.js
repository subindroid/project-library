import { createMyLog, removeMyReview, updateMyLog } from '../mocks/bookDetails'

// 내 서재 (API-LOG-02·03). 가짜는 mocks/bookDetails.js에 저장해 둠
const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

// 확인용 가짜 금칙어: 리뷰에 '바보'가 있으면 FORBIDDEN_WORD (진짜는 서버가 금칙어 표로 검사)
function forbiddenError(review) {
  if (review && review.includes('바보')) {
    return { code: 'FORBIDDEN_WORD', message: '사용할 수 없는 단어가 들어가 있어요.', detail: null, status: 400 }
  }
  return null
}

// API-LOG-02 읽었어요 + 별점(필수)·리뷰(선택). 같은 책 두 번이면 409 READING_LOG_DUPLICATED
// TODO(API LOG-02): 서버가 나오면 이 한 줄로 (+ import client from './client')
//   export const createReadingLog = (body) => client.post('/me/reading-logs', body)
export function createReadingLog({ isbn13, rating, review }) {
  return wait(400).then(() => {
    const forbidden = forbiddenError(review)
    if (forbidden) return Promise.reject(forbidden)
    const log = createMyLog(isbn13, rating, review)
    return log ?? Promise.reject({ code: 'BOOK_NOT_FOUND', message: '책을 찾을 수 없어요.', detail: null, status: 404 })
  })
}

// API-LOG-03 별점·리뷰 수정 (보낸 칸만 바뀜). review: null 이면 리뷰 글만 지움
// TODO(API LOG-03): export const updateReadingLog = (logId, body) => client.patch(`/me/reading-logs/${logId}`, body)
export function updateReadingLog(logId, { rating, review }) {
  return wait(400).then(() => {
    const forbidden = forbiddenError(review)
    if (forbidden) return Promise.reject(forbidden)
    const log = updateMyLog(logId, rating, review)
    return log ?? Promise.reject({ code: 'NOT_FOUND', message: '기록을 찾을 수 없어요.', detail: null, status: 404 })
  })
}

// 내 리뷰 삭제 = LOG-03 review: null (별점·내 서재는 그대로, S12 퀴즈 5)
// TODO(API LOG-03): export const deleteMyReview = (logId) => client.patch(`/me/reading-logs/${logId}`, { review: null })
export function deleteMyReview(logId) {
  return wait(300).then(() => {
    removeMyReview(logId)
    return { id: logId, review: null }
  })
}
