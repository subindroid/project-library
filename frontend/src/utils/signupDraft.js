// S17-1(이메일 가입) → S7(추가 정보)로 가입 정보를 잠깐 들고 가는 곳
// 메모리에만 있어서 새로고침하면 사라짐 (비밀번호를 주소·localStorage에 안 남기려고, 11/18)
let draft = null

export const setSignupDraft = (value) => {
  draft = value
}
export const getSignupDraft = () => draft
export const clearSignupDraft = () => {
  draft = null
}
