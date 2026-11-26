import client from './client'

// API-COMMON-01 장르 목록 (마법사 1/4 칩). data = [{ id, name }] (12개, seed 06)
export const getGenres = () => client.get('/genres')

// API-COMMON-04 고른 장르의 키워드 칩 (마법사 2/4)
// data = [{ genreId, genreName, keywords: ['우주', ...] }]. genreIds가 비면 400
export const getGenreKeywords = (genreIds) =>
  client.get('/genre-keywords', { params: { genreIds: genreIds.join(',') } })

// AI-02 추천 · LIB-04 갈 수 있는 도서관은 S10에서
