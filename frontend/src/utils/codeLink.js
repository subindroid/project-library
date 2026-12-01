// A2 코드 연결 확인 (ADM-10·11) 화면 공통 값

export const SOURCE_TEXT = { SEOUL: '서울', D4L: '정보나루', NLK: '국립중앙' }
export const KIND_TEXT = { NEW: '새 코드', CHANGED: '이름·주소 변경', MISSING: '사라진 코드' }

// 줄 종류 → 버튼이 이걸로 갈림
// 후보(SUGGESTED)면 새 코드, 연결된 줄(CONFIRMED)이면 사유(CHANGED · MISSING)
export const kindOf = (link) => (link.status === 'SUGGESTED' ? 'NEW' : link.reviewReason)

// 처리 뒤 토스트
export function doneText(link, action) {
  if (action === 'REJECT') return kindOf(link) === 'NEW' ? '이 코드를 무시했어요' : '연결을 해제했어요'
  return {
    CONFIRM: '연결했어요',
    CHANGE: '고른 도서관에 연결했어요',
    APPLY: '새 값으로 바꿨어요',
    ACKNOWLEDGE: '확인했어요',
  }[action]
}
