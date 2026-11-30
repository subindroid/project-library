package com.mercury.backend.external.webpush;

/*
 * [7.5] 한 구독에 보낸 결과
 * SENT   = 푸시 서버가 받음 (201). 실제로 폰에 뜨는지는 서버가 알 수 없음 (꺼진 폰은 켜질 때 받음)
 * GONE   = 404, 410: 이 구독은 끝남 (사용자가 알림 권한을 끄거나 앱을 지움) -> 구독 행을 지우기 (ERD 4-16)
 * FAILED = 그 밖의 실패 (429 너무 많이 보냄, 5xx 푸시 서버 문제, 연결 안 됨, 403 VAPID 키 안 맞음 등). 구독은 남김
 */
public enum WebPushResult {
    SENT, GONE, FAILED
}
