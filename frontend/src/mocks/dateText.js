// mocks 공통: 오늘 + offset일 → "2026-11-19"
// 날짜를 "오늘 기준 며칠 뒤"로 계산해서, 언제 열어도 mocks 날짜가 자연스럽게 보이게
// (toISOString은 UTC라 밤 9시 전후로 하루 밀려서 안 씀)
// 11/25: mocks/events.js를 지우면서 여기로 옮김 (책 mocks 3개가 씀)
export function toDateText(offset = 0) {
  const d = new Date()
  d.setDate(d.getDate() + offset)
  const mm = String(d.getMonth() + 1).padStart(2, '0')
  const dd = String(d.getDate()).padStart(2, '0')
  return `${d.getFullYear()}-${mm}-${dd}`
}
