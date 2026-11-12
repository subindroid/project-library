// TODO(API): 5.4 API-LIB-01 나오면 이 파일 대신 서버에서 받기
// 칸 이름은 API 초안 LIB-01 응답과 같게 (수빈 리뷰 3): 연결할 때 이 파일만 바꾸면 됨
// 상태 확인용: 3번 = 지금 운영 안 함, 4번 = 오늘 휴관, 6번 = 휴관 중(CLOSED_TEMP), 7번 = 운영시간 확인 필요(null)
export const libraries = [
  { id: 1, name: '역삼푸른솔도서관', districtName: '강남구', address: '서울 강남구 테헤란로7길 21', lat: 37.4995, lng: 127.0331, distanceKm: 0.6, libraryType: 'PUBLIC', status: 'OPEN', openNow: true, todayHours: '09:00~22:00', hoursParseOk: true },
  { id: 2, name: '강남구립논현도서관', districtName: '강남구', address: '서울 강남구 학동로 169', lat: 37.5143, lng: 127.0302, distanceKm: 1.1, libraryType: 'PUBLIC', status: 'OPEN', openNow: true, todayHours: '09:00~21:00', hoursParseOk: true },
  { id: 3, name: '개포하늘꿈도서관', districtName: '강남구', address: '서울 강남구 개포로 110', lat: 37.4772, lng: 127.0466, distanceKm: 1.4, libraryType: 'PUBLIC', status: 'OPEN', openNow: false, todayHours: '09:00~18:00', hoursParseOk: true },
  { id: 4, name: '대치1동작은도서관', districtName: '강남구', address: '서울 강남구 남부순환로 2936', lat: 37.4927, lng: 127.0583, distanceKm: 1.7, libraryType: 'SMALL', status: 'OPEN', openNow: false, todayHours: null, hoursParseOk: true },
  { id: 5, name: '정다운도서관', districtName: '서초구', address: '서울 서초구 동광로 42', lat: 37.4890, lng: 126.9960, distanceKm: 1.9, libraryType: 'PUBLIC', status: 'OPEN', openNow: true, todayHours: '09:00~18:00', hoursParseOk: true },
  { id: 6, name: '마포중앙도서관', districtName: '마포구', address: '서울 마포구 성미산로 128', lat: 37.5636, lng: 126.9084, distanceKm: 8.3, libraryType: 'PUBLIC', status: 'CLOSED_TEMP', openNow: false, todayHours: null, hoursParseOk: true },
  { id: 7, name: '망원작은도서관', districtName: '마포구', address: '서울 마포구 포은로 52', lat: 37.5568, lng: 126.9046, distanceKm: 9.0, libraryType: 'SMALL', status: 'OPEN', openNow: null, todayHours: null, hoursParseOk: false },
]
