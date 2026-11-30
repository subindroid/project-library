package com.mercury.backend.notification.dto;

/*
 * [7.5] API-PUSH-02 요청 = 브라우저 구독을 JSON으로 바꾼 모양 그대로
 * 화면: const sub = await registration.pushManager.subscribe(...)
 *       body = JSON.stringify(sub)   ← sub.toJSON()이 바로 이 모양 (expirationTime은 와도 무시)
 * {
 *   "endpoint": "https://fcm.googleapis.com/fcm/send/...",
 *   "keys": { "p256dh": "BNc...87자", "auth": "tBH...22자" }
 * }
 */
public record PushSubscribeRequest(String endpoint, Keys keys) {

    public record Keys(String p256dh, String auth) {
    }
}
