import { genreKeywords, genres } from '../mocks/recommend'

// 가짜는 서버처럼 조금 기다렸다 줌 (스켈레톤 확인용)
const later = (data, ms = 300) => new Promise((resolve) => setTimeout(() => resolve(data), ms))

// API-COMMON-01 장르 목록 (마법사 1/4 칩)
// TODO(API COMMON-01): 서버가 나오면 이 한 줄로 (+ client import)
//   export const getGenres = () => client.get('/genres')
export const getGenres = () => later(genres)

// API-COMMON-04 고른 장르의 키워드 칩 (마법사 2/4)
// TODO(API COMMON-04): 서버가 나오면 이 한 줄로
//   export const getGenreKeywords = (genreIds) => client.get('/genre-keywords', { params: { genreIds: genreIds.join(',') } })
export const getGenreKeywords = (genreIds) =>
  later(
    genreIds.map((id) => ({
      genreId: id,
      genreName: genres.find((g) => g.id === id)?.name ?? '',
      keywords: genreKeywords[id] ?? [],
    })),
  )

// AI-02 추천·LIB-04 갈 수 있는 도서관은 다음 PR(S10)에서
