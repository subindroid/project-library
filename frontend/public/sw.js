// 서로 서비스 워커 (S1-1 PWA)
// 지금은 '설치할 수 있게'만 함. 캐시는 안 함 → 화면·데이터가 늘 최신 (옛날 화면이 남는 문제 방지)
// 오프라인 화면이 필요해지면 여기에 캐시를 넣기
self.addEventListener('install', () => self.skipWaiting())
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()))
// 예전 안드로이드 크롬은 fetch 처리기가 있어야 설치 가능으로 봐서 둠 (아무것도 안 하면 브라우저가 평소처럼 받음)
self.addEventListener('fetch', () => {})
