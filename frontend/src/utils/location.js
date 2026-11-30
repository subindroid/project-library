// 서버가 받는 서울 범위 (LibrarySearchFilter와 같음). 밖이면 서버가 400이라 화면에서 먼저 막음
export function isInSeoul({ lat, lng }) {
  return lat >= 37.4 && lat <= 37.72 && lng >= 126.7 && lng <= 127.3
}

// 기기 위치 한 번 받기. 브라우저는 "성공 함수, 실패 함수"를 받는 방식이라
// Promise로 감싸서 API처럼 .then / .catch로 쓰게 함 (S2 · S12-2 공통)
// timeout·maximumAge를 바꿀 수 있음 (홈은 짧게 기다리고 예전 위치도 씀, #78 리뷰 4). 기본값은 S2·S12-2 그대로
export function getMyLocation({ timeout = 10000, maximumAge = 60000 } = {}) {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error('위치 기능 없음'))
      return
    }
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({ lat: position.coords.latitude, lng: position.coords.longitude }),
      (error) => reject(error), // 거부·시간 초과·못 찾음
      { timeout, maximumAge }, // 기본: 10초 기다림, 1분 안에 받은 위치는 다시 씀
    )
  })
}
// 위치 거부일 때 쓸 "마지막으로 고른 구" (탭을 닫아도 남게 localStorage, 결정 로그 11/4)
// S2 구 드롭다운 · S12-2 소장 시트 공통 → 한 곳에서 고르면 다른 곳도 그 구로 시작
const LAST_DISTRICT_KEY = 'lastDistrict'

export function loadLastDistrict() {
  try {
    return localStorage.getItem(LAST_DISTRICT_KEY) ?? ''
  } catch {
    return ''
  }
}

export function saveLastDistrict(code) {
  try {
    localStorage.setItem(LAST_DISTRICT_KEY, code)
  } catch {
    // 저장 못 하는 브라우저면 넘어감
  }
}

// 추천 마법사 5/5 '어디서' 지난번 답 ('NEAR' 내 위치 근처 / 'DISTRICT' 구 고르기 / 'ANY' 상관없음)
// 기기에만 저장 → 다음엔 미리 체크해 둠 (11/25: 위치 묻기 화면을 '어디서' 질문으로 합침, 결정 로그 11/4 보완)
// 브라우저 권한 상태로 판단하지 않음 (크롬 '이번만 허용', 사파리 재질문 때문)
const WIZARD_LOCATION_KEY = 'wizardLocationChoice'

export function loadWizardLocationChoice() {
  try {
    return localStorage.getItem(WIZARD_LOCATION_KEY)
  } catch {
    return null
  }
}

export function saveWizardLocationChoice(choice) {
  try {
    localStorage.setItem(WIZARD_LOCATION_KEY, choice)
  } catch {
    // 저장 못 하는 브라우저면 다음에 또 물음
  }
}
