// API-LOG-03 별점·리뷰 수정. review: null 이면 리뷰 글만 지움 (별점·내 서재는 그대로, 퀴즈 5)
// TODO(API LOG-03): 서버가 나오면 아래 가짜를 지우고 이 한 줄로 (+ import client from './client')
//   export const deleteMyReview = (logId) => client.patch(`/me/reading-logs/${logId}`, { review: null })
export function deleteMyReview(logId) {
  return new Promise((resolve) => setTimeout(() => resolve({ id: logId, review: null }), 300))
}
