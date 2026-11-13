// 도서관 운영 상태 문구 (S2·S3 공통, 문구표 '도서관 상태', 결정 로그 11/12)
// TODO(보류): "곧 닫아요 / 운영 전"은 서버 상태 값(todayCloseTime 등) 생기면 추가

// new Date().getDay()는 일요일 = 0 이라서 일요일부터
const DAY_CODES = ['SUN', 'MON', 'TUE', 'WED', 'THU', 'FRI', 'SAT']

// 상세 API hours(요일별) → 오늘 운영시간 "09:00~18:00" / 구간 둘이면 "10:00~13:00, 14:00~18:00" (오늘 휴관이면 null)
// S2 목록 API는 todayHours를 바로 주니까 이건 S3에서만 씀
// TODO: 자정 넘김 구간(예: 1157 "00:00~01:00")은 전날 영업분이라 오늘 시간처럼 보일 수 있음. 서버 todayHours 생기면 그걸로
export function getTodayHours(hours, now = new Date()) {
  const today = hours?.find((h) => h.day === DAY_CODES[now.getDay()])
  if (!today || today.periods.length === 0) return null
    // 구간이 둘이면 "10:00~13:00, 14:00~18:00" (S2 목록 API todayHours와 같은 모양, 수빈 리뷰)
  return today.periods.map((p) => `${p.open}~${p.close}`).join(', ')
}

// 위에서부터 보고 맞으면 바로 return (순서 중요: 휴관 중이 제일 먼저)
export function getStatusText({ status, openNow, todayHours }) {
  if (status === 'CLOSED_TEMP') return '휴관 중'
  if (openNow === null) return '운영시간 확인 필요'
  if (openNow) {
    // 구간이 두 개("10:00~13:00, 14:00~18:00")면 맨 마지막 닫는 시각
    const closeTime = todayHours?.split('~').at(-1)    
    return closeTime ? `운영 중 · ${closeTime}까지` : '운영 중'
  }
  if (!todayHours) return '오늘 휴관'
  return `지금 운영 안 함 · 오늘 ${todayHours}`
}
