import { makeNoticePage } from '../mocks/notices'

// API-COMMON-05 공지 목록 (누구나, 최신순). params = { page, size }
// data = { items: [{ id, title, content, createdAt }], page, size, totalCount }
// TODO(API COMMON-05): 서버가 나오면 mocks/notices.js 지우고 이 한 줄로 (+ import client from './client')
//   export const getNotices = (params) => client.get('/notices', { params })
export function getNotices({ page = 0, size = 20 } = {}) {
  return new Promise((resolve) => setTimeout(() => resolve(makeNoticePage(page, size)), 300))
}
