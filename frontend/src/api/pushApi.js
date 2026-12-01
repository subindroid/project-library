import client from './client'

// API-PUSH-01 서버 공개키 (누구나) → { enabled, publicKey }. enabled=false = 서버 .env에 VAPID 키 없음
export const getPushPublicKey = () => client.get('/push/public-key')

// API-PUSH-02 이 기기 구독 저장 (회원). 몸통 = 브라우저 구독 그대로(sub.toJSON()). 같은 기기면 몇 번 보내도 줄 하나
export const savePushSubscription = (subscription) => client.post('/me/push-subscriptions', subscription)

// API-PUSH-03 이 기기 구독 지우기 (회원). axios는 DELETE 몸통을 data로 보냄. 이미 없어도 200
export const deletePushSubscription = (endpoint) =>
  client.delete('/me/push-subscriptions', { data: { endpoint } })
