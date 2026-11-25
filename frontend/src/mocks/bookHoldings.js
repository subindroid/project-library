import { toDateText } from './dateText'

// TODO(API BOOK-05): 소장 도서관 API가 나오면 이 파일은 지움 (bookApi.js의 getBookLibraries만 바꾸면 됨)
// 도서관은 우리 seed(02_library.sql)의 진짜 번호·이름·좌표 → 줄을 누르면 S3에 같은 도서관이 뜸
// 확인용 ISBN
//   9791100000001 소년이 온다: OK, 9곳 (국립중앙 포함) → 5곳 + [더 보기]
//   9791100000002 불편한 편의점: OK, 0곳
//   9791100000003 아몬드: TIMEOUT + 3일 전 결과 2곳
//   9791100000007 모순: SERVICE_LIMIT + 이틀 전 결과 3곳 (#65 리뷰)
//   9791100000008 급류: ERROR, 예전 결과 없음 → [다시 시도]
//   그 밖의 책: SERVICE_LIMIT, 예전 결과 없음 → 문구만

const LIBRARIES = [
  { id: 2, name: '서울특별시교육청정독도서관', districtCode: '0017', districtName: '종로구', lat: 37.58103147, lng: 126.983694, lendingType: 'LENDABLE', openNow: true, homepageUrl: 'http://jdlib.sen.go.kr' },
  { id: 4, name: '서울특별시교육청남산도서관', districtCode: '0012', districtName: '용산구', lat: 37.55255227, lng: 126.9821555, lendingType: 'LENDABLE', openNow: true, homepageUrl: 'http://nslib.sen.go.kr' },
  { id: 5, name: '서울특별시교육청용산도서관', districtCode: '0012', districtName: '용산구', lat: 37.55200494, lng: 126.9801399, lendingType: 'LENDABLE', openNow: false, homepageUrl: 'http://yslib.sen.go.kr' },
  { id: 7, name: '서울특별시교육청도봉도서관', districtCode: '0023', districtName: '도봉구', lat: 37.65253218, lng: 127.0127628, lendingType: 'LENDABLE', openNow: true, homepageUrl: 'http://dblib.sen.go.kr/' },
  { id: 10, name: '서울특별시교육청마포평생학습관', districtCode: '0011', districtName: '마포구', lat: 37.5543221, lng: 126.9242045, lendingType: 'LENDABLE', openNow: true, homepageUrl: 'http://mpllc.sen.go.kr' },
  { id: 20, name: '서울특별시교육청송파도서관', districtCode: '0009', districtName: '송파구', lat: 37.49999503, lng: 127.1348515, lendingType: 'LENDABLE', openNow: false, homepageUrl: 'http://splib.sen.go.kr' },
  { id: 40, name: '관악중앙도서관', districtCode: '0005', districtName: '관악구', lat: 37.46759816, lng: 126.9448714, lendingType: 'LENDABLE', openNow: true, homepageUrl: 'http://lib.gwanak.go.kr' },
  { id: 791, name: '마포중앙도서관', districtCode: '0011', districtName: '마포구', lat: 37.56379606, lng: 126.9082023, lendingType: 'LENDABLE', openNow: true, homepageUrl: 'http://www.mplib.mapo.go.kr' },
  { id: 1337, name: '국립중앙도서관', districtCode: '0007', districtName: '서초구', lat: 37.497687, lng: 127.002828, lendingType: 'IN_LIBRARY_ONLY', openNow: true, homepageUrl: 'https://www.nl.go.kr' },
]

// 두 좌표 사이 거리(km). 진짜는 서버가 계산함
function distanceKm(a, b) {
  const rad = (deg) => (deg * Math.PI) / 180
  const dLat = rad(b.lat - a.lat)
  const dLng = rad(b.lng - a.lng)
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(dLng / 2) ** 2
  return Math.round(6371 * 2 * Math.asin(Math.sqrt(h)) * 10) / 10 // 소수 첫째 자리
}

// API 응답 모양으로 + 서버 정렬 흉내: 위치 있으면 가까운 순(같으면 지금 열린 곳 먼저), 없으면 구 이름순 → 도서관 이름순
function toResponse(libraries, location) {
  const rows = libraries.map(({ lat, lng, ...rest }) => ({
    ...rest,
    distanceKm: location ? distanceKm(location, { lat, lng }) : null,
    openAtChosenTime: null, // 마법사에서 온 게 아니라서
    visitable: false,
    favorite: false,
  }))
  if (location) return rows.sort((a, b) => a.distanceKm - b.distanceKm || Number(b.openNow) - Number(a.openNow))
  return rows.sort((a, b) => a.districtName.localeCompare(b.districtName, 'ko') || a.name.localeCompare(b.name, 'ko'))
}

export function makeHoldings(isbn13, location) {
  if (isbn13 === '9791100000001') {
    return { status: 'OK', checkedAt: toDateText(0), editions: [isbn13], libraries: toResponse(LIBRARIES, location) }
  }
  if (isbn13 === '9791100000002') {
    return { status: 'OK', checkedAt: toDateText(0), editions: [isbn13], libraries: [] }
  }
  if (isbn13 === '9791100000003') {
    const old = LIBRARIES.filter((l) => l.id === 2 || l.id === 791)
    return { status: 'TIMEOUT', checkedAt: toDateText(-3), editions: [isbn13], libraries: toResponse(old, location) }
  }
    if (isbn13 === '9791100000007') {
    const old = LIBRARIES.filter((l) => [4, 20, 1337].includes(l.id))
    return { status: 'SERVICE_LIMIT', checkedAt: toDateText(-2), editions: [isbn13], libraries: toResponse(old, location) }
  }
  if (isbn13 === '9791100000008') {
    return { status: 'ERROR', checkedAt: null, editions: [isbn13], libraries: [] }
  }
  return { status: 'SERVICE_LIMIT', checkedAt: null, editions: [isbn13], libraries: [] }
}
