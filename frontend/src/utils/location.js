// 서버가 받는 서울 범위 (LibrarySearchFilter와 같음). 밖이면 서버가 400이라 화면에서 먼저 막음
export function isInSeoul({ lat, lng }) {
  return lat >= 37.4 && lat <= 37.72 && lng >= 126.7 && lng <= 127.3
}

// 기기 위치 한 번 받기. 브라우저는 "성공 함수, 실패 함수"를 받는 방식이라
// Promise로 감싸서 API처럼 .then / .catch로 쓰게 함 (S2 · S12-2 공통)
export function getMyLocation() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error('위치 기능 없음'))
      return
    }
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({ lat: position.coords.latitude, lng: position.coords.longitude }),
      (error) => reject(error), // 거부·시간 초과·못 찾음
      { timeout: 10000, maximumAge: 60000 }, // 10초 기다림, 1분 안에 받은 위치는 다시 씀
    )
  })
}
