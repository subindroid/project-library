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
