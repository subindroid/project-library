import { findNotice, makeNoticePage } from '../mocks/notices'

// 공지 (누구나). 서버가 나오면 mocks/notices.js 지우고 아래 TODO 두 줄로 (+ import client from './client')
const wait = (ms) => new Promise((resolve) => setTimeout(resolve, ms))

// 목록 (최신순, content 없음). params = { page, size }
// TODO(API): export const getNotices = (params) => client.get('/notices', { params })
export function getNotices({ page = 0, size = 20 } = {}) {
  return wait(300).then(() => makeNoticePage(page, size))
}

// 상세. 숨긴 공지·없는 번호면 404 NOTICE_NOT_FOUND
// TODO(API): export const getNotice = (id) => client.get(`/notices/${id}`)
export function getNotice(id) {
  return wait(300).then(() => {
    const notice = findNotice(id)
    return (
      notice ??
      Promise.reject({ code: 'NOTICE_NOT_FOUND', message: '공지를 찾을 수 없어요.', detail: null, status: 404 })
    )
  })
}
