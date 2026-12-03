import client from './client'

// API-COMMON-05 공지 (누구나, #120). 보이는 공지만
// 목록 (최신순, content 없음). params = { page, size } → { items: [{ id, title, createdAt }], page, size, totalCount }
export const getNotices = (params) => client.get('/notices', { params })

// 상세 { id, title, content, createdAt }. 숨긴 공지·없는 번호면 404 NOTICE_NOT_FOUND
export const getNotice = (id) => client.get(`/notices/${id}`)
