import client from './client'

// LIB-03 도서관 상세 (없는 id면 404 LIBRARY_NOT_FOUND)
export const getLibrary = (id) => client.get(`/libraries/${id}`)

// LIB-01 도서관 찾기 (조건은 params로, 응답 data = { items, page, size, totalCount })
export const searchLibraries = (params) => client.get('/libraries', { params })

// API-LIB-02 지도 마커 (조건은 목록이랑 같음, page·size 안 씀)
export const getLibraryMarkers = (params) => client.get('/libraries/markers', { params })

// API-LIB-04 갈 수 있는 도서관 (마법사 결과 S10-2). params = { days, slots, lat, lng } 또는 { days, slots, districts }
// days·slots는 둘 다 꼭 (상관없음이면 전부). data = { basis: LOCATION | DISTRICT, libraries: [{ id, name, districtName, distanceKm, matchedSlots, todayHours }] }
export const getVisitableLibraries = (params) => client.get('/libraries/visitable', { params })

// API-AI-01 말로 검색 (S2 ②). body = { sentence } (200자까지)
// data = { conditions: { days, from, to, quick, district, keyword }, summary }. 실패하면 503 AI_FAILED
// AI라 기본 10초로는 모자람 → 35초
export const getSearchConditions = (sentence) =>
  client.post('/ai/search-conditions', { sentence }, { timeout: 35000 })
