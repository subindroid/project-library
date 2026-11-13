import client from './client'

// LIB-03 도서관 상세 (없는 id면 404 LIBRARY_NOT_FOUND)
export const getLibrary = (id) => client.get(`/libraries/${id}`)

// LIB-01 도서관 찾기 (조건은 params로, 응답 data = { items, page, size, totalCount })
export const searchLibraries = (params) => client.get('/libraries', { params })
