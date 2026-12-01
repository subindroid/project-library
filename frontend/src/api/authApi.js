import client from './client'
import { clearAiBookSearch } from '../utils/aiBookSearchStorage'
import { turnOffPush } from '../utils/webPush'

// API-ME-01 내 정보 (비로그인이면 401 LOGIN_REQUIRED)
export const getMe = () => client.get('/me')

// API-AUTH-05 이메일 로그인 → 응답 = 내 정보 / API-AUTH-06 로그아웃
export const login = (email, password) => client.post('/auth/login', { email, password })
// 누르자마자 기기 기록부터 지움 (서버가 실패해도 비회원 화면으로 가니까, #105 리뷰 2)
// 7.9 로그인이 살아 있을 때 이 기기 푸시 구독부터 지움 (안 지우면 로그아웃 뒤에도 이 폰에 알림이 감). 실패해도 로그아웃은 함
export const logout = () => {
  clearAiBookSearch()
  return turnOffPush()
    .catch(() => {})
    .then(() => client.post('/auth/logout'))
}

// API-AUTH-07·08 확인 → { result: AVAILABLE | DUPLICATE | FORBIDDEN | INVALID }
export const checkEmail = (email) => client.get('/auth/email-check', { params: { email } })
export const checkNickname = (nickname) => client.get('/auth/nickname-check', { params: { nickname } })

// API-AUTH-10·11 인증 코드 (purpose: SIGNUP | PASSWORD_RESET)
export const sendEmailCode = (email, purpose) => client.post('/auth/email-codes', { email, purpose })
export const verifyEmailCode = (email, purpose, code) =>
  client.post('/auth/email-codes/verify', { email, purpose, code })

// API-AUTH-04 가입 마무리 (S17-1 이메일·비밀번호 + S7 정보 한 번에) → 응답 = 내 정보
export const signup = (body) => client.post('/auth/signup', body)

// API-AUTH-03 카카오 가입 마무리 (이메일 가입에서 email·password 뺀 것) → 응답 = 내 정보
export const kakaoSignup = (body) => client.post('/auth/kakao/signup', body)

// API-AUTH-12 비밀번호 찾기 마지막: 새 비밀번호 저장 (인증한 이메일만, 로그인은 안 시킴)
export const resetPassword = (email, newPassword) => client.post('/auth/password-reset', { email, newPassword })

// API-AUTH-09 본인 확인 (이메일 회원: 비밀번호). 맞으면 data null, 서버 세션에 '방금 확인함' (수정 10분 · 탈퇴 5분)
// 틀리면 지금은 401 LOGIN_FAILED (11/9 결정은 400 PASSWORD_MISMATCH → 수빈께 말함). 화면은 둘 다 "비밀번호가 맞지 않아요."
export const reauth = (password) => client.post('/auth/reauth', { password })

// 카카오 회원 본인 확인: fetch가 아니라 이 주소로 페이지를 옮김 → 카카오 → /me?reauth=ok | fail (퀴즈 1)
export const KAKAO_REAUTH_URL = '/api/auth/kakao/login?purpose=reauth'

// API-ME-03 탈퇴 (본인 확인 5분 안, 넘으면 403 REAUTH_REQUIRED). 성공하면 서버가 세션을 끊음
// 탈퇴는 성공했을 때만 지움 (실패하면 계속 회원이라서)
export const withdraw = () =>
  client.delete('/me').then((data) => {
    clearAiBookSearch()
    return data
  })


// API-ME-02 내 정보 수정 (보낸 칸만 바뀜, 퀴즈 1). 프로필 칸은 본인 확인 10분 안, 넘으면 403 REAUTH_REQUIRED
// body 예) { gender: 'MALE' } · { nickname, profileType, profileColor }. 응답 = /api/me와 같은 모양 (퀴즈 4)
export const updateMe = (body) => client.patch('/me', body)


// API-ME-04 내 사진 올리기 (본인 확인 10분 안). FormData에 file, Content-Type은 안 적음 (브라우저가 경계까지 적음, 퀴즈 2)
// 서버가 512 정사각형 jpg로 줄이고 OpenAI로 검사 → 통과하면 프로필이 PHOTO. data = { profile: { type, color, imageUrl } }
// 오류: 400 IMAGE_INVALID(형식·5MB) / 400 IMAGE_REJECTED(부적절) / 502 EXTERNAL_API_ERROR(검사 못 함) / 403 REAUTH_REQUIRED
// 검사(약 4초)가 있어서 30초까지 기다림
export const uploadProfileImage = (file) => {
  const form = new FormData()
  form.append('file', file)
  return client.post('/me/profile-image', form, { timeout: 30000 })
}
