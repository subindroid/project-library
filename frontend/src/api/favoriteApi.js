import client from './client'

// API-FAV-01 내 즐겨찾기 목록 (최근 것부터, 페이지 아닌 배열). S8 앞 3개 · S8-4 전체
export const getFavorites = () => client.get('/me/favorites')

// API-FAV-02 추가 (이미 있어도 200). 응답 { libraryId, favorite: true }
export const addFavorite = (libraryId) => client.put(`/me/favorites/${libraryId}`)

// API-FAV-03 해제 (없어도 200). 응답 { libraryId, favorite: false }
export const removeFavorite = (libraryId) => client.delete(`/me/favorites/${libraryId}`)
