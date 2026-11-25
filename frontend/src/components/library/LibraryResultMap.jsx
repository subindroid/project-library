import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { getLibraryMarkers } from '../../api/libraryApi'
import { loadKakaoMap } from '../../utils/kakaoMap'
import LibraryName from './LibraryName'

// 처음 중심을 못 정할 때(내 위치 없음 + 마커 0개) 쓰는 서울시청
const SEOUL_CITY_HALL = { lat: 37.5666, lng: 126.9784 }

// 작은 목록 상태 글자 (문구표 '도서관 상태'와 같은 말)
const openNowText = (openNow) => {
  if (openNow === true) return '운영 중'
  if (openNow === false) return '지금 운영 안 함'
  return '운영시간 확인 필요'
}

// S2 지도 보기 (SB ⑩⑪)
// params: 지금 결과를 만든 조건 (목록이랑 같음) / center: 내 위치 (없으면 null)
export default function LibraryResultMap({ params, center }) {
  const mapRef = useRef(null) // 카카오가 지도를 그릴 진짜 <div>
  const navigate = useNavigate()
  const [status, setStatus] = useState('loading') // loading | ready | mapFailed | markersFailed
  const [errorMessage, setErrorMessage] = useState('')
  const [picked, setPicked] = useState(null) // 누른 마커 (같은 건물 2곳 이상일 때)
  const [reloadKey, setReloadKey] = useState(0) // [다시 시도] 누르면 +1 → 아래 effect 다시 돎

  useEffect(() => {
    let ignore = false

    async function draw() {
      // 1) 지도 스크립트
      let kakao
      try {
        kakao = await loadKakaoMap()
      } catch {
        if (!ignore) setStatus('mapFailed')
        return
      }

      // 2) 마커 (서버가 같은 좌표를 이미 하나로 묶어 줌: count, libraries)
      let markers
      try {
        markers = await getLibraryMarkers(params)
      } catch (err) {
        if (!ignore) {
          setErrorMessage(err.message)
          setStatus('markersFailed')
        }
        return
      }
      if (ignore || !mapRef.current) return

      // 3) 지도 그리기 (다시 그릴 때 예전 지도가 겹치지 않게 비우고 시작)
      mapRef.current.innerHTML = ''
      const start = center ?? SEOUL_CITY_HALL
      const map = new kakao.maps.Map(mapRef.current, {
        center: new kakao.maps.LatLng(start.lat, start.lng),
        level: center ? 5 : 8, // 내 주변이면 동네 크기, 아니면 서울 크기
      })

      // 4) 마커 만들기 + 눌렀을 때
      const kakaoMarkers = markers.map((item) => {
        const marker = new kakao.maps.Marker({
          position: new kakao.maps.LatLng(item.lat, item.lng),
        })
        kakao.maps.event.addListener(marker, 'click', () => {
          if (item.count === 1) {
            navigate(`/libraries/${item.libraries[0].id}`) // 1곳이면 바로 S3
          } else {
            setPicked(item) // 2곳 이상이면 지도 아래 작은 목록
          }
        })
        return marker
      })

      // 5) 클러스터러: 가까운 마커를 숫자 동그라미로 묶음 (누르면 확대돼서 풀림)
      const clusterer = new kakao.maps.MarkerClusterer({
        map,
        averageCenter: true, // 동그라미 위치 = 묶인 마커들 가운데
        minLevel: 6, // 이것보다 멀리 볼 때만 묶음
      })
      clusterer.addMarkers(kakaoMarkers)

      // 6) 처음 중심: 내 위치가 있으면 그대로 / 없으면 결과가 다 보이게 맞춤 (구 골랐으면 그 구가 보임)
      if (!center && markers.length > 0) {
        const bounds = new kakao.maps.LatLngBounds()
        markers.forEach((item) => bounds.extend(new kakao.maps.LatLng(item.lat, item.lng)))
        map.setBounds(bounds)
      }

      // 빈 곳 누르면 작은 목록 닫기
      kakao.maps.event.addListener(map, 'click', () => setPicked(null))

      setPicked(null)
      setStatus('ready')
    }

    draw()
    return () => {
      ignore = true
    }
  }, [params, center, reloadKey, navigate])

  const handleRetry = () => {
    setStatus('loading')
    setReloadKey((key) => key + 1)
  }

  // 지도 <div>는 늘 그려 두고(ref가 있어야 그림), 로딩·실패 글자는 그 위에 덮음
  const overlayClass =
    'absolute inset-0 flex flex-col items-center justify-center gap-3 rounded-lg bg-[#EEEEEE] text-sm text-[#9E9E9E]'

  return (
    <div className="mt-3">
      <div className="relative h-80">
        <div ref={mapRef} aria-label="결과 도서관 지도" className="h-full overflow-hidden rounded-lg bg-[#EEEEEE]" />

        {status === 'loading' && <div className={`${overlayClass} animate-pulse`} />}
        {status === 'mapFailed' && <div className={overlayClass}>지도를 불러오지 못했어요</div>}
        {status === 'markersFailed' && (
          <div className={overlayClass}>
            <p className="whitespace-pre-line text-[#212121]">{errorMessage}</p>
            <button
              type="button"
              onClick={handleRetry}
              className="rounded-lg border border-[#D9D9D9] bg-white px-4 py-2 text-sm font-medium text-[#212121]"
            >
              다시 시도
            </button>
          </div>
        )}
      </div>

      {/* ⑪ 같은 건물 도서관 작은 목록 → 줄 누르면 S3 */}
      {picked && (
        <div className="mt-2 rounded-lg border border-[#D9D9D9] bg-white px-3">
          <p className="pt-3 text-xs text-[#9E9E9E]">같은 건물 도서관 {picked.count}곳</p>
          <ul>
            {picked.libraries.map((library) => (
              <li key={library.id} className="border-b border-[#EEEEEE] last:border-b-0">
                <Link to={`/libraries/${library.id}`} className="block py-3">
                  <p className="break-keep text-sm font-medium text-[#212121] wrap-anywhere">
                    <LibraryName name={library.name} />
                  </p>
                  <p className="mt-1 text-xs text-[#616161]">{openNowText(library.openNow)}</p>
                </Link>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  )
}
