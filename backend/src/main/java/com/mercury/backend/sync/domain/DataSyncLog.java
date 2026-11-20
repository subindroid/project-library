package com.mercury.backend.sync.domain;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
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
 * data_sync_log: 수집 한 번 = 한 줄 (ERD 4-19, 데이터 점검 규칙 0-3)
 * 시작할 때 RUNNING으로 만들고, 끝나면 SUCCESS/FAILED + 건수를 채워요
 * created_at/updated_at 칸이 없는 표라 BaseTimeEntity를 안 물려받아요
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DataSyncLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private SyncType syncType; // 수집 종류

    @Enumerated(EnumType.STRING)
    private TriggerType triggerType; // 수동 or 자동

    private Long triggeredBy;          // 수동 실행한 관리자 번호 (자동이면 null)

    private LocalDateTime startedAt;

    private LocalDateTime endedAt;

    @Enumerated(EnumType.STRING)
    private SyncStatus status;

    private int retryCount;            // 이번 수집에서 다시 부른 횟수 합

    private int receivedCount;         // 받은 줄 수

    private int savedCount;            // 저장(갱신·후보 등록)한 줄 수

    private int fixedCount;            // 고쳐서 저장한 줄 수 (R3·R5·R9)

    private int excludedCount;         // 뺀 줄 수 (R1·R2)

    private int deactivatedCount;      // 숨긴 도서관 수 (R10)

    private int parseFailCount;        // 운영시간 파싱 실패 수 (R7)

    private String detail;             // 요약 한 줄 (300자)

    @Column(columnDefinition = "TEXT")
    private String errorMessage;       // 실패 원인

    /* 시작: RUNNING 한 줄 */
    public static DataSyncLog start(SyncType type, TriggerType trigger, Long triggeredBy, LocalDateTime now) {
        DataSyncLog log = new DataSyncLog();
        log.syncType = type;
        log.triggerType = trigger;
        log.triggeredBy = triggeredBy;
        log.startedAt = now;
        log.status = SyncStatus.RUNNING;
        return log;
    }

    /* 성공: 건수 채우기 */
    public void succeed(SyncCounts counts, LocalDateTime now) {
        this.status = SyncStatus.SUCCESS;
        this.endedAt = now;
        this.retryCount = counts.retryCount();
        this.receivedCount = counts.receivedCount();
        this.savedCount = counts.savedCount();
        this.fixedCount = counts.fixedCount();
        this.excludedCount = counts.excludedCount();
        this.deactivatedCount = counts.deactivatedCount();
        this.parseFailCount = counts.parseFailCount();
        this.detail = cut(counts.detail(), 300);
    }

    /* 실패: DB(도서관 표)는 안 바뀐 상태. 원인만 남김 */
    public void fail(int retryCount, int receivedCount, String message, LocalDateTime now) {
        this.status = SyncStatus.FAILED;
        this.endedAt = now;
        this.retryCount = retryCount;
        this.receivedCount = receivedCount;
        this.errorMessage = message;
    }

    /* 2시간 넘게 RUNNING = 수집 중에 서버가 꺼진 것 → FAILED로 정리 (11/9 결정 D2) */
    public boolean isStale(LocalDateTime now) {
        return status == SyncStatus.RUNNING && startedAt.plusHours(2).isBefore(now);
    }

    private static String cut(String s, int max) {
        return (s == null || s.length() <= max) ? s : s.substring(0, max);
    }
}