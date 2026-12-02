import { savePushSubscription, deletePushSubscription } from '../api/pushApi'

// 7.9 웹 푸시: 브라우저 쪽 일 (권한 · 구독). 서버 요청은 api/pushApi.js

// 이 브라우저가 푸시를 쓸 수 있나 (아이폰 사파리 탭은 PushManager가 없음 → 설치 안내, NOTI-03 ③)
export const isPushSupported = () =>
  'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window

// 등록된 서비스 워커 (없으면 undefined). serviceWorker.ready는 등록이 없으면 영원히 안 끝나서 안 씀
const getRegistration = () => navigator.serviceWorker.getRegistration()

// 이 기기의 지금 구독 (없으면 null)
async function getSubscription() {
  const reg = await getRegistration()
  return reg ? reg.pushManager.getSubscription() : null
}

// 글자(base64url) 공개키 → 브라우저가 원하는 바이트 배열 (수빈 md 2-1)
function urlBase64ToUint8Array(base64) {
  const padding = '='.repeat((4 - (base64.length % 4)) % 4)
  const raw = atob((base64 + padding).replace(/-/g, '+').replace(/_/g, '/'))
  return Uint8Array.from(raw, (c) => c.charCodeAt(0))
}

// S15에 들어올 때: UNSUPPORTED | DENIED | ON | OFF
export async function getPushStatus() {
  if (!isPushSupported()) return 'UNSUPPORTED'
  if (Notification.permission === 'denied') return 'DENIED'
  const sub = await getSubscription()
  return sub && Notification.permission === 'granted' ? 'ON' : 'OFF'
}

// [알림 받기] → ON | DENIED | UNSUPPORTED
// publicKey는 S15가 미리 받아 둠 → 클릭하자마자 권한부터 (아이폰은 클릭 직후가 아니면 막을 수 있음, 퀴즈 1)
export async function turnOnPush(publicKey) {
  const permission = await Notification.requestPermission()
  if (permission === 'denied') return 'DENIED' // 차단: 브라우저가 다시 안 물음 → 안내만
  if (permission !== 'granted') return 'OFF' // 창을 그냥 닫음(default): 다시 물을 수 있어서 버튼 그대로
  const reg = await getRegistration()
  if (!reg) return 'UNSUPPORTED'
  const sub = await reg.pushManager.subscribe({
    userVisibleOnly: true, // "받으면 꼭 알림을 보여 준다"는 약속 (크롬 필수)
    applicationServerKey: urlBase64ToUint8Array(publicKey),
  })
  await savePushSubscription(sub.toJSON())
  return 'ON'
}

// [이 기기에서 알림 모두 끄기] · 로그아웃 직전 (NOTI-03 ④): 서버 구독 지우고 브라우저 구독도 끊음
export async function turnOffPush() {
  if (!isPushSupported()) return
  const sub = await getSubscription()
  if (!sub) return
  await deletePushSubscription(sub.endpoint)
  await sub.unsubscribe()
}

// 로그인 상태로 앱을 켤 때: 구독이 있으면 한 번 더 저장 → 주인(지금 회원)·키가 최신으로 (수빈 md 2-2)
export async function resyncPush() {
  if (!isPushSupported() || Notification.permission !== 'granted') return
  const sub = await getSubscription()
  if (sub) await savePushSubscription(sub.toJSON())
}
