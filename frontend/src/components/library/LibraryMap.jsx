import { useEffect, useRef, useState } from 'react'
import { loadKakaoMap } from '../../utils/kakaoMap'

// 도서관 위치 지도: 마커 1개, 화면 폭 정사각형 + 오른쪽 +/− 버튼 (SB S3 ②, #53 리뷰·멘토링 11/20)
// 밀기·휠·두 손가락 확대는 계속 끔 → S3를 위아래로 쓸 때 손가락이 지도에 걸려 화면이 멈추지 않게
// 마커가 가운데라서 +/−만으로 "어느 역 근처인지" 볼 수 있음 (밀 필요 없음)
export default function LibraryMap({ lat, lng }) {
  const mapRef = useRef(null) // 카카오가 지도를 그릴 진짜 <div>
  const [failed, setFailed] = useState(false)
  const hasLocation = lat != null && lng != null

  useEffect(() => {
    if (!hasLocation) return
    let ignore = false
    loadKakaoMap()
      .then((kakao) => {
        if (ignore || !mapRef.current) return
        const position = new kakao.maps.LatLng(lat, lng)
        const map = new kakao.maps.Map(mapRef.current, {
          center: position,
          level: 3, // 숫자가 작을수록 가까이 (3 = 동네 골목 보일 정도)
          draggable: false, // 밀어서 이동 안 됨
          scrollwheel: false, // 마우스 휠 확대 안 됨
          disableDoubleClickZoom: true, // 두 번 눌러 확대 안 됨
        })
        map.setZoomable(false) // 두 손가락 확대도 막음
                // +/− 버튼 (카카오가 만들어 둔 것). 버튼은 setZoomable(false)와 상관없이 됨
        map.addControl(new kakao.maps.ZoomControl(), kakao.maps.ControlPosition.RIGHT)
        const marker = new kakao.maps.Marker({ position })
        marker.setMap(map)
      })
      .catch(() => {
        if (!ignore) setFailed(true)
      })
    return () => {
      ignore = true
    }
  }, [hasLocation, lat, lng])

  // 문구표 11/16: 좌표 없음 / 지도 못 불러옴 → 같은 회색 자리에 글자
  const placeholderClass =
    'flex aspect-square w-full items-center justify-center rounded-lg bg-[#EEEEEE] text-sm text-[#9E9E9E]'
  if (!hasLocation) return <div className={placeholderClass}>위치 정보 없음</div>
  if (failed) return <div className={placeholderClass}>지도를 불러오지 못했어요</div>

  return (
    <div ref={mapRef} aria-label="도서관 위치 지도" className="aspect-square w-full overflow-hidden rounded-lg bg-[#EEEEEE]" />
  )
}
