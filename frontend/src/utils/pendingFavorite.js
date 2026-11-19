// 비회원이 ☆ → 로그인하러 감 → 돌아오면 즐겨찾기 이어서 (SB 노출 정책, 퀴즈 6)
// 카카오 로그인은 앱 밖에 갔다 와서 화면 상태가 사라짐 → 이 탭에 도서관 번호만 맡겨 둠 (returnTo.js와 같은 이유)
const KEY = 'pendingFavoriteLibraryId'

export const savePendingFavorite = (libraryId) => {
  try {
    sessionStorage.setItem(KEY, String(libraryId))
  } catch {
    // 저장 못 하면 자동 완료만 안 됨 (로그인 뒤 다시 누르면 됨)
  }
}

export const peekPendingFavorite = () => {
  try {
    return sessionStorage.getItem(KEY)
  } catch {
    return null
  }
}

export const clearPendingFavorite = () => {
  try {
    sessionStorage.removeItem(KEY)
  } catch {
    // 무시
  }
}
