// TODO(API): 5.4 API-LIB-01 나오면 이 파일 대신 서버에서 받기
// 운영 상태(isOpen·closeTime)와 거리(distanceKm)는 원래 서버·기기 위치로 계산하는 값. 지금은 고정값
export const libraries = [
  { id: 1, name: '역삼푸른솔도서관', type: '공공도서관', district: '강남구', address: '서울 강남구 테헤란로7길 21', isOpen: true, closeTime: '22:00', distanceKm: 0.6 },
  { id: 2, name: '강남구립논현도서관', type: '공공도서관', district: '강남구', address: '서울 강남구 학동로 169', isOpen: true, closeTime: '21:00', distanceKm: 1.1 },
  { id: 3, name: '개포하늘꿈도서관', type: '공공도서관', district: '강남구', address: '서울 강남구 개포로 110', isOpen: true, closeTime: '22:00', distanceKm: 1.4 },
  { id: 4, name: '대치1동작은도서관', type: '작은도서관', district: '강남구', address: '서울 강남구 남부순환로 2936', isOpen: false, closeTime: null, distanceKm: 1.7 },
  { id: 5, name: '정다운도서관', type: '공공도서관', district: '서초구', address: '서울 서초구 동광로 42', isOpen: true, closeTime: '18:00', distanceKm: 1.9 },
  { id: 6, name: '마포중앙도서관', type: '공공도서관', district: '마포구', address: '서울 마포구 성미산로 128', isOpen: true, closeTime: '22:00', distanceKm: 8.3 },
  { id: 7, name: '망원작은도서관', type: '작은도서관', district: '마포구', address: '서울 마포구 포은로 52', isOpen: false, closeTime: null, distanceKm: 9.0 },
]
