// 카카오 본인 확인은 앱 밖(카카오)에 갔다 와서 화면 상태가 사라짐
// → 나가기 전에 뭘 하려던 건지('edit' | 'withdraw') 이 탭에 맡겨 둠 (returnTo.js와 같은 이유, 퀴즈 2)
const KEY = 'reauthPurpose'

export function saveReauthPurpose(purpose) {
  try {
    sessionStorage.setItem(KEY, purpose)
  } catch {
    // 못 쓰면 돌아와서 마이페이지에 그대로 남음 (다시 누르면 됨)
  }
}

// 꺼내면서 지움 (한 번만 씀)
export function takeReauthPurpose() {
  try {
    const purpose = sessionStorage.getItem(KEY)
    sessionStorage.removeItem(KEY)
    return purpose
  } catch {
    return null
  }
}
