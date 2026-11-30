package com.mercury.backend.notification.domain;

/*
 * [7.5] 알림 종류 (notification_log.notification_type, ERD v9 4-17 CHECK 4개 값)
 * ref_key(중복 막는 키)를 무엇으로 쓰는지도 같이 적어 둠
 */
public enum NotificationType {
    EVENT_NEW,        // NOTI-01 관심 도서관 새 행사. ref_key = 보낸 날짜 "2026-12-01"
    POPULAR_MONTHLY,  // NOTI-02 월 1회 인기 도서. ref_key = 보낸 달 "2026-12"
    NOTICE,           // ADM-16 공지 전체 푸시 (8.3에서). ref_key = 보낸 날짜 → 하루 1회
    REVIEW_REMIND     // NOTI-04 리뷰 알림 (선택, 나중에)
}
