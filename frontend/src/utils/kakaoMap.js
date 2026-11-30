// 카카오 지도 스크립트를 한 번만 불러오는 함수 (S2·S3 공통)
// autoload=false: 스크립트를 받은 뒤 kakao.maps.load()로 "준비 끝"을 직접 받음
// libraries=clusterer: S2에서 가까운 마커를 묶을 때 씀 (API 노트 10/29)
// libraries=services: 좌표 → 구 이름 (마법사 "현재 위치: 00구", 11/30)
const KAKAO_MAP_KEY = import.meta.env.VITE_KAKAO_MAP_KEY

// 한 번 부르기 시작하면 여기 기억해 뒀다가 다음부턴 그대로 돌려줌 (두 번 안 받음)
let loadingPromise = null

export function loadKakaoMap() {
  if (loadingPromise) return loadingPromise

  loadingPromise = new Promise((resolve, reject) => {
    if (!KAKAO_MAP_KEY) {
      reject(new Error('카카오 지도 키 없음 (frontend/.env.local의 VITE_KAKAO_MAP_KEY)'))
      return
    }
    const script = document.createElement('script')
    script.src = `https://dapi.kakao.com/v2/maps/sdk.js?appkey=${KAKAO_MAP_KEY}&autoload=false&libraries=clusterer,services`
    script.onload = () => {
      if (!window.kakao?.maps) {
        reject(new Error('카카오 지도 스크립트가 이상함'))
        return
      }
      window.kakao.maps.load(() => resolve(window.kakao))
    }
    script.onerror = () => reject(new Error('카카오 지도 스크립트를 못 불러옴 (키·도메인·인터넷 확인)'))
    document.head.appendChild(script)
  }).catch((error) => {
    loadingPromise = null // 실패했으면 다음에 다시 시도할 수 있게 비움
    throw error
  })

  return loadingPromise
}

// 좌표 → 구 이름 ("마포구"). 카카오 coord2RegionCode는 x=경도(lng), y=위도(lat) 순서
// 못 찾으면 null (화면은 구 이름 없이 원래 문구)
export function getDistrictName({ lat, lng }) {
  return loadKakaoMap().then(
    (kakao) =>
      new Promise((resolve) => {
        const geocoder = new kakao.maps.services.Geocoder()
        geocoder.coord2RegionCode(lng, lat, (result, status) => {
          if (status !== kakao.maps.services.Status.OK) {
            resolve(null)
            return
          }
          resolve(result[0]?.region_2depth_name || null)
        })
      }),
  )
}
