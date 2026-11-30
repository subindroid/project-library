import client from './client'

// API-COMMON-01 장르 목록 (마법사 1/4 칩). data = [{ id, name }] (12개, seed 06)
export const getGenres = () => client.get('/genres')

// API-COMMON-04 고른 장르의 키워드 칩 (마법사 2/4)
// data = [{ genreId, genreName, keywords: ['우주', ...] }]. genreIds가 비면 400
export const getGenreKeywords = (genreIds) =>
  client.get('/genre-keywords', { params: { genreIds: genreIds.join(',') } })

// API-AI-02 AI 추천 (회원). body = { genreIds, keywords, gender, ageGroup } (안 골랐으면 'NONE', 빠지면 400)
// data = { books: [{ isbn13, title, author, publisher, coverUrl, reason, filledBy: 'AI' | 'POPULAR' }], generatedAt }
// 서버가 최대 약 58초 걸려서 이 요청만 65초까지 기다림 (기본 10초면 끊김). 실패 503 AI_FAILED
export const getRecommendations = (body) => client.post('/ai/recommendations', body, { timeout: 65000 })
