// 시각 → 시간대 (동틀 녘 05시 · 아침 06~11시 · 낮 12~17시 · 노을 18시 · 밤 19~04시)
// S00 스플래시 · S1 홈 히어로 공통
export function getTimeSlot(hour) {
  if (hour >= 19 || hour < 5) return 'night'
  if (hour < 6) return 'dawn'
  if (hour < 12) return 'morning'
  if (hour < 18) return 'day'
  return 'dusk'
}
