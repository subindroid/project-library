// 서로 서비스 워커 (S1-1 PWA · 7.9 푸시)
// 지금은 '설치할 수 있게'만 함. 캐시는 안 함 → 화면·데이터가 늘 최신 (옛날 화면이 남는 문제 방지)
// 오프라인 화면이 필요해지면 여기에 캐시를 넣기
// 새 sw.js가 오면 열린 탭을 기다리지 않고 바로 바꿔 낌 → 옛 sw.js(푸시 처리 없음)가 남지 않게 (#112 수빈 리뷰)
self.addEventListener('install', () => self.skipWaiting())
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()))
// 예전 안드로이드 크롬은 fetch 처리기가 있어야 설치 가능으로 봐서 둠 (아무것도 안 하면 브라우저가 평소처럼 받음)
self.addEventListener('fetch', () => {})

// 7.9 푸시가 오면 알림 띄우기 (서버가 보내는 모양 { title, body, url, tag }, 수빈 md 3)
// 꼭 showNotification 해야 함 (안 하면 크롬이 "백그라운드에서 업데이트됨" 알림을 대신 띄움)
self.addEventListener('push', (event) => {
  let data = {}
  try {
    data = event.data ? event.data.json() : {}
  } catch {
    data = { body: event.data ? event.data.text() : '' }
  }
  event.waitUntil(
    self.registration.showNotification(data.title || '서로', {
      body: data.body || '',
      tag: data.tag, // 같은 tag면 새 알림이 옛 알림을 덮음
      icon: '/pwa/icon-192.png',
      badge: '/pwa/icon-192.png',
      data: { url: data.url || '/' },
    }),
  )
})

// 알림을 누르면: 열린 서로 창이 있으면 그 창을 앞으로 + 주소 이동, 없으면 새 창 (창이 쌓이지 않게, 퀴즈 6)
self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = new URL(event.notification.data?.url || '/', self.location.origin).href
  event.waitUntil(
    self.clients.matchAll({ type: 'window' }).then((wins) => {
      const win = wins[0]
      if (win) return win.focus().then((w) => w.navigate(url))
      return self.clients.openWindow(url)
    }),
  )
})
