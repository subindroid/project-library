// PWA 설치 신호 보관함 (앱 전체 공용)
// 크롬은 "설치할 수 있어요" 신호(beforeinstallprompt)를 페이지가 열릴 때 한 번 보냄 → 놓치면 다시 안 옴 (퀴즈 1)
// 그래서 main.jsx에서 앱 켤 때 바로 받아 두고, 처음 팝업 · 마이페이지 [앱으로 설치하기]가 꺼내 씀
let deferredPrompt = null
const listeners = new Set()
const notify = () => listeners.forEach((fn) => fn())

export function initInstallPrompt() {
  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault() // 크롬 자체 안내 대신 우리 버튼으로 (퀴즈 2)
    deferredPrompt = e
    notify()
  })
  window.addEventListener('appinstalled', () => {
    deferredPrompt = null
    notify()
  })
}

// 지금 쓸 수 있는 신호 (없으면 null: 아이폰 · 다른 브라우저 · 이미 설치됨)
export const getInstallPrompt = () => deferredPrompt

// 신호가 생기거나 없어질 때 알려 달라고 등록 → 끊는 함수를 돌려줌 (useSyncExternalStore 모양)
export function subscribeInstallPrompt(fn) {
  listeners.add(fn)
  return () => listeners.delete(fn)
}

// 크롬 설치 창 띄우기. 한 번 쓴 신호는 다시 못 써서 비움. 결과 'accepted' | 'dismissed' | null
export async function promptInstall() {
  const e = deferredPrompt
  if (!e) return null
  e.prompt()
  const { outcome } = await e.userChoice
  deferredPrompt = null
  notify()
  return outcome
}

// 홈 화면 앱으로 열었나 (그럼 설치 안내는 안 보여 줌, 퀴즈 3)
export const isStandalone = () =>
  window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone === true

export const isIOS = () => /iPhone|iPad|iPod/i.test(navigator.userAgent)
