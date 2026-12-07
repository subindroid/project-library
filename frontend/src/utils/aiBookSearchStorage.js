// S14-2 AI 책찾기가 기기에 남기는 것 (키 이름을 한 곳에)
// 최근 검색 = localStorage, 마지막 결과 = sessionStorage
export const AI_BOOK_RECENT_KEY = 'aiBookSearchRecent'
export const AI_BOOK_LAST_KEY = 'aiBookSearchLast'
// S14 [제목·저자로] 최근 검색어 (기기 저장, SB S14 ③). 로그아웃·탈퇴 때 같이 지움 (12/7 QA BUG-08)
export const TITLE_RECENT_KEY = 'bookTitleRecent'

// 로그아웃·탈퇴 때 지움 (한 기기를 여러 사람이 쓰면 앞사람 글이 보여서, #105 리뷰)
export function clearAiBookSearch() {
  try {
    localStorage.removeItem(AI_BOOK_RECENT_KEY)
    localStorage.removeItem(TITLE_RECENT_KEY)
    sessionStorage.removeItem(AI_BOOK_LAST_KEY)
  } catch {
    // 못 지워도 로그아웃은 그대로
  }
}
