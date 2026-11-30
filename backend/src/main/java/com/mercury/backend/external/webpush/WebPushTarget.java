package com.mercury.backend.external.webpush;

/* [7.5] 보낼 곳 하나 = 구독 하나의 세 값 (external은 notification 엔티티를 몰라도 되게 따로 둠) */
public record WebPushTarget(String endpoint, String p256dh, String auth) {
}
