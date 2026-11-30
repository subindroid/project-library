package com.mercury.backend.external.webpush;

/*
 * [7.5] 웹 푸시 한 통 보내기 (인터페이스)
 * 왜 인터페이스? 발송 서비스 테스트에서 가짜로 바꾸려고 (수빈 PC Mockito 규칙: 인터페이스만 가짜로)
 * 진짜는 HttpWebPushClient
 */
public interface WebPushClient {

    /* 켜져 있나 (VAPID 키가 있나). 꺼져 있으면 보내지 말기 */
    boolean isEnabled();

    /* payload = 알림 내용 JSON 바이트 (암호화 전). ttlSeconds = 폰이 꺼져 있으면 푸시 서버가 들고 기다리는 시간 */
    WebPushResult send(WebPushTarget target, byte[] payload, int ttlSeconds);
}
