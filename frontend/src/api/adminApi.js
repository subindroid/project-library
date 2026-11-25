import client from './client'

// A4 회원 목록·검색 (API-ADM-19). params = { keyword, role, page, size }
// 응답 data = { items: [{ id, nickname, email, provider, role, createdAt }], page, size, totalCount }
// 탈퇴한 회원은 서버가 빼고 보냄
export const getAdminMembers = (params) => client.get('/admin/members', { params })

// A4 역할 바꾸기 (API-ADM-23). role = 'USER' | 'ADMIN'
// 응답 data = 바뀐 회원 한 줄 (목록 한 줄과 같은 모양)
// 내 역할을 USER로 바꾸려 하면 409 SELF_ROLE_CHANGE
export const changeMemberRole = (id, role) => client.patch(`/admin/members/${id}/role`, { role })
