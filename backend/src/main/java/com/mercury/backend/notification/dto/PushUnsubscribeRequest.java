package com.mercury.backend.notification.dto;

/* [7.5] API-PUSH-03 요청: 지울 기기 구독 주소 { "endpoint": "https://..." } */
public record PushUnsubscribeRequest(String endpoint) {
}
