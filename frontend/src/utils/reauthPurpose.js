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

// 본인 확인 통과 시각 (수빈 #PR 리뷰 1): 서버는 10분 기억 → 화면은 9분 안이면 확인 화면 건너뜀
// 9분 = 경계에서 화면은 "아직"인데 서버는 "지남"이 되지 않게 조금 짧게. 그래도 지나면 서버가 REAUTH_REQUIRED → 지금처럼 확인 화면
// 회원 id도 같이 적음 (같은 탭에서 다른 계정으로 바꿔 로그인한 경우 대비)
const PASSED_KEY = 'reauthPassedAt'
const FRESH_MS = 9 * 60 * 1000

export function saveReauthPassed(memberId) {
  try {
    sessionStorage.setItem(PASSED_KEY, JSON.stringify({ memberId, at: Date.now() }))
  } catch {
    // 못 쓰면 다음에 또 물어볼 뿐
  }
}

export function isReauthFresh(memberId) {
  try {
    const saved = JSON.parse(sessionStorage.getItem(PASSED_KEY))
    return saved?.memberId === memberId && Date.now() - saved.at < FRESH_MS
  } catch {
    return false
  }
}

export function clearReauthPassed() {
  try {
    sessionStorage.removeItem(PASSED_KEY)
  } catch {
    // 괜찮음
  }
}
