package com.mercury.backend.notification.dto;

/*
 * [7.5] API-PUSH-01 응답
 * { "enabled": true,  "publicKey": "BEl6...87자" }  → 화면은 이 값으로 브라우저 구독을 만듦
 * { "enabled": false, "publicKey": null }          → 서버에 VAPID 키가 없음 (승은 PC 등). 화면은 [알림 받기]를 숨기거나 안내
 */
public record PushPublicKeyResponse(boolean enabled, String publicKey) {
}
