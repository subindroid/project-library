// 비밀번호 규칙: 8~64자, 영문+숫자 (서버 PasswordRules와 같음, #48)
export const PASSWORD_MAX = 64

export const isLongEnough = (pw) => pw.length >= 8
export const hasLetterAndNumber = (pw) => /[A-Za-z]/.test(pw) && /\d/.test(pw)
export const isValidPassword = (pw) => isLongEnough(pw) && hasLetterAndNumber(pw) && pw.length <= PASSWORD_MAX
