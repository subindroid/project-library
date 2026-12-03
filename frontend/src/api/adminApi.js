import client from './client'

// A4 회원 목록·검색 (API-ADM-19). params = { keyword, role, page, size }
// 응답 data = { items: [{ id, nickname, email, provider, role, createdAt }], page, size, totalCount }
// 탈퇴한 회원은 서버가 빼고 보냄
export const getAdminMembers = (params) => client.get('/admin/members', { params })

// A4 역할 바꾸기 (API-ADM-23). role = 'USER' | 'ADMIN'
// 응답 data = 바뀐 회원 한 줄 (목록 한 줄과 같은 모양)
// 내 역할을 USER로 바꾸려 하면 409 SELF_ROLE_CHANGE
export const changeMemberRole = (id, role) => client.patch(`/admin/members/${id}/role`, { role })

// A1 수동 실행 (API-ADM-04). type = LIBRARY | EVENT | POPULAR | TRENDING | HOLIDAY
// 202 = 받았고 뒤에서 도는 중 (끝난 게 아님). 같은 종류가 도는 중이면 409 SYNC_RUNNING
export const requestSyncJob = (type) => client.post('/admin/sync-jobs', { type })

// A1 최근 30일 수집 기록 (API-ADM-02). params = { type, status, page, size } (다 없어도 됨, 기본 30건)
// 응답 data = { items, page, size, totalCount }, 한 줄에 stale(2시간 넘게 RUNNING = 확인 필요)을 서버가 계산해서 줌
export const getSyncLogs = (params) => client.get('/admin/sync-logs', { params })

// A1 기록 하나의 제외·보정 목록 (API-ADM-03)
// 응답 data = [{ id, issueType: EXCLUDED | FIXED, ruleCode, targetKey, rawValue, reason }]
export const getSyncIssues = (id) => client.get(`/admin/sync-logs/${id}/issues`)


// ── A2 도서관 관리 ──

// API-ADM-05 목록. params = { keyword, districtCode, type, active, parseFail, page, size } (다 없어도 됨, 기본 20건)
// 한 줄 = { id, name, libraryType, source, districtName, address, status, active, hoursParseOk, hoursManual, updatedAt }
export const getAdminLibraries = (params) => client.get('/admin/libraries', { params })

// API-ADM-06 상세 (운영시간 원문·요일별 구간·휴관 규칙·연결 코드까지). 없는 id면 404 LIBRARY_NOT_FOUND
export const getAdminLibrary = (id) => client.get(`/admin/libraries/${id}`)

// API-ADM-08 수정 = 보낸 칸만 바뀜. 숨김 { active: false }, 지우기는 '' (전화·홈페이지·안내), 좌표는 lat·lng 둘 다
// 응답 data = 바뀐 도서관 상세 (ADM-06과 같은 모양)
export const updateAdminLibrary = (id, body) => client.patch(`/admin/libraries/${id}`, body)

// API-ADM-07 직접 등록 → 201 + 새 도서관 상세. 필수 name·libraryType·districtCode·address
export const createAdminLibrary = (body) => client.post('/admin/libraries', body)

// API-ADM-09 운영시간 통째로 바꾸기 (안 보낸 요일은 운영 구간이 없어짐, closedWeekdays도 안 보내면 비워짐)
// body = { hours: [{ day, periods: [{ open, close }] }], closedWeekdays, closedOnHoliday, closedNthRule }
export const replaceLibraryHours = (id, body) => client.put(`/admin/libraries/${id}/hours`, body)

// API-ADM-18 주소 → 좌표 후보 최대 5개 (저장 안 함). 한 줄 = { address, roadAddress, lat, lng, inSeoul }
export const geocodeAddress = (address) => client.get('/admin/geocode', { params: { address } })

// A1 첫 화면 요약 (API-ADM-01)
// data = { apiUsage: [{ apiName, callCount, dailyLimit, stoppedAt, warning }], naruTotal: { callCount, warnAt, stopAt, warning },
//          todo: { parseFail, unmatchedEvents, feeUnknownEvents, codeLinkReview }, lastSync: [...] }
// warning = 한도의 80% 이상 (서버 계산). 오늘 한 번도 안 부른 API는 apiUsage에 없음
export const getAdminDashboard = () => client.get('/admin/dashboard')

// ── A3 행사 관리 ──

// API-ADM-12 목록. params = { keyword, matchStatus, feeUnknown, libraryId, from, to, hidden, page, size }
// 숨긴 행사·끝난 행사도 나옴. 한 줄 = { id, title, libraryId, libraryName, matchStatus, placeRaw, startDate, endDate,
//   timeText, target, targetGroup, effectiveTargetGroup, free, feeRaw, category, linkUrl, hidden, manualOverride, … }
export const getAdminEvents = (params) => client.get('/admin/events', { params })

// API-ADM-13 보정 = 보낸 칸만. 지우기는 null (free: null = 다시 '확인 필요', targetGroup: null = 규칙으로,
// libraryId: null = 연결 풀기). 도서관(ADM-08)의 '' 지우기와 다름. 응답 = 바뀐 행사 한 줄
export const updateAdminEvent = (id, body) => client.patch(`/admin/events/${id}`, body)

// [8.4] A2 코드 연결 확인 (API-ADM-10). params = { source, reason, page, size } → { items, page, size, totalCount }
// source = SEOUL | D4L | NLK, reason = NEW_CODE | CHANGED | MISSING (안 보내면 전체)
export const getAdminCodeLinks = (params) => client.get('/admin/code-links', { params })

// API-ADM-11 처리. body = { action: CONFIRM | APPLY | ACKNOWLEDGE | REJECT } 또는 { action: 'CHANGE', libraryId }
// 응답 = 처리한 뒤 그 줄. 409 CODE_LINK_TAKEN = 그 도서관에 같은 출처 코드가 이미 있음
export const handleAdminCodeLink = (id, body) => client.patch(`/admin/code-links/${id}`, body)

// ── A5 공지 · 전체 알림 (#120) ──

// API-ADM-15 공지 목록 (숨긴 공지도, 최신순). params = { keyword, page, size }
// 한 줄 = { id, title, content, visible, createdBy, updatedBy, createdAt, updatedAt } (본문까지 와서 목록에서 바로 고치기 가능)
export const getAdminNotices = (params) => client.get('/admin/notices', { params })

// API-ADM-15 작성 → 201 + 새 공지. body = { title(100자), content(5000자), visible(안 보내면 true) }
export const createAdminNotice = (body) => client.post('/admin/notices', body)

// API-ADM-15 수정 = 보낸 칸만. 숨기기만 { visible: false }. 빈 글자는 400
export const updateAdminNotice = (id, body) => client.patch(`/admin/notices/${id}`, body)

// API-ADM-15 삭제 (진짜로 지움, 보낸 알림 기록은 남음). 잠깐 내리기만 하려면 visible=false
export const deleteAdminNotice = (id) => client.delete(`/admin/notices/${id}`)

// API-ADM-16 공지 전체 알림 → 보낸 기록 한 줄 { targetCount, successCount, failCount, … }
// 하루 1회(날짜 기준). 숨긴 공지 400 / 밤 9시~아침 9시 409 PUSH_QUIET_HOURS / 오늘 이미 보냄 409 NOTICE_PUSH_ALREADY_SENT
// / 서버에 알림 키 없음 503 PUSH_UNAVAILABLE → 화면은 서버 message를 그대로 보여 줌
export const pushAdminNotice = (id) => client.post(`/admin/notices/${id}/push`)

// API-ADM-17 보낸 알림 기록 (자동 알림 포함, 최신순). params = { type: EVENT_NEW | POPULAR_MONTHLY | NOTICE | REVIEW_REMIND, page, size }
export const getAdminNotifications = (params) => client.get('/admin/notifications', { params })

// ── A5 금칙어 · 장르 · 키워드 칩 (#121) ──

// API-ADM-21 금칙어 목록. params = { keyword, page, size } → { items: [{ id, word, createdBy, createdAt }], page, size, totalCount }
export const getAdminForbiddenWords = (params) => client.get('/admin/forbidden-words', { params })

// API-ADM-21 추가 → 201. body = { word(50자) }. 서버가 공백 빼고 영어는 소문자로 저장. 이미 있으면 409 DUPLICATED
export const addAdminForbiddenWord = (word) => client.post('/admin/forbidden-words', { word })

// API-ADM-21 삭제 (고치기는 없음: 지우고 다시 넣기)
export const deleteAdminForbiddenWord = (id) => client.delete(`/admin/forbidden-words/${id}`)

// API-ADM-14 장르 목록 (쪽 나누기 없음) → [{ id, name, sortOrder, kdcPrefixes, keywordCount, updatedBy, updatedAt }]
export const getAdminGenres = () => client.get('/admin/genres')

// API-ADM-14 장르 추가 → 201. body = { name(20자), sortOrder(안 보내면 맨 뒤), kdcPrefixes(숫자 1~3자리, 최대 10개) }
export const createAdminGenre = (body) => client.post('/admin/genres', body)

// API-ADM-14 장르 수정 = 보낸 칸만. kdcPrefixes를 보내면 통째로 바꿈 ([] = 연결 다 풀기)
export const updateAdminGenre = (id, body) => client.patch(`/admin/genres/${id}`, body)

// API-ADM-22 그 장르의 칩 (순서대로) → [{ id, genreId, keyword, sortOrder, updatedBy, updatedAt }]
export const getAdminGenreKeywords = (genreId) => client.get(`/admin/genres/${genreId}/keywords`)

// API-ADM-22 칩 추가 → 201. body = { keyword(30자), sortOrder(안 보내면 맨 뒤) }. 같은 장르에 같은 칩이면 409
export const addAdminGenreKeyword = (genreId, body) => client.post(`/admin/genres/${genreId}/keywords`, body)

// API-ADM-22 칩 수정 = 보낸 칸만 { keyword } / { sortOrder }
export const updateAdminGenreKeyword = (id, body) => client.patch(`/admin/genre-keywords/${id}`, body)

// API-ADM-22 칩 삭제. 그 장르의 마지막 칩이면 400 {field: lastKeyword} (마법사 2/5가 비면 안 돼서)
export const deleteAdminGenreKeyword = (id) => client.delete(`/admin/genre-keywords/${id}`)
