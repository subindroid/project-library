// 카카오 로그인은 카카오 사이트에 갔다 오느라 화면 상태가 사라져서, 원래 주소를 이 탭에 맡겨 둠 (퀴즈 2)
// sessionStorage: 같은 탭이면 남고, 탭을 닫으면 지워짐
const KEY = 'loginReturnTo'

export const saveReturnTo = (path) => {
  try {
    sessionStorage.setItem(KEY, path)
  } catch {
    // 저장 못 하면 그냥 홈으로 돌아감
  }
}

export const peekReturnTo = () => {
  try {
    return sessionStorage.getItem(KEY)
  } catch {
    return null
  }
}

export const clearReturnTo = () => {
  try {
    sessionStorage.removeItem(KEY)
  } catch {
    // 무시
  }
}
