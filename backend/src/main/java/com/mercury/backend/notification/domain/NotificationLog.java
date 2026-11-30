package com.mercury.backend.notification.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/*
 * [7.5] notification_log: 보낸 알림 기록 (ERD v9 4-17). 한 번 보내기(묶음) = 한 줄
 * (notification_type, ref_key) UQ → 같은 종류를 같은 날(같은 달) 두 줄 못 넣음
 *   인기 도서 월 1회(NOTI-02), 공지 푸시 하루 1회(ADM-16)를 DB가 직접 막아 줘요
 * 숫자 3개 = 보낸 횟수 / 성공 / 실패. 한 구독에 알림 2개를 보냈으면 2로 셈 (NOTI-01은 도서관별로 따로 가서)
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private NotificationType notificationType;

    private String refKey;
    private String title;
    private String body;          // 사람마다 문구가 다르면 대표 문구만
    private Long noticeId;        // 공지 푸시(ADM-16)만. 나머지는 null
    private int targetCount;
    private int successCount;
    private int failCount;
    private Long sentBy;          // 보낸 관리자. 자동 발송(NOTI-01·02)은 null
    private LocalDateTime createdAt;

    public static NotificationLog start(NotificationType type, String refKey, String title, String body,
            Long noticeId, Long sentBy, LocalDateTime now) {
        NotificationLog log = new NotificationLog();
        log.notificationType = type;
        log.refKey = refKey;
        log.title = title;
        log.body = body;
        log.noticeId = noticeId;
        log.sentBy = sentBy;
        log.createdAt = now;
        return log;              // 숫자 3개는 0에서 시작 (DB DEFAULT 0과 같게)
    }

    /* 보낸 결과 더하기. 같은 날 두 번째 발송(관리자가 행사 수집을 또 돌림)도 같은 줄에 더해요 */
    public void add(int target, int success, int fail) {
        this.targetCount += target;
        this.successCount += success;
        this.failCount += fail;
    }
}
