import client from './client'

// API-ME-01 내 정보 (비로그인이면 401 LOGIN_REQUIRED)
export const getMe = () => client.get('/me')

// API-AUTH-05 이메일 로그인 → 응답 = 내 정보 / API-AUTH-06 로그아웃
export const login = (email, password) => client.post('/auth/login', { email, password })
export const logout = () => client.post('/auth/logout')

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
