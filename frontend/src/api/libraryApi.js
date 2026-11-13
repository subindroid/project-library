import client from './client'

// LIB-03 도서관 상세 (없는 id면 404 LIBRARY_NOT_FOUND)
export const getLibrary = (id) => client.get(`/libraries/${id}`)
