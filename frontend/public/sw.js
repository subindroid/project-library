// 서로 서비스 워커 (S1-1 PWA · 7.9 푸시)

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
