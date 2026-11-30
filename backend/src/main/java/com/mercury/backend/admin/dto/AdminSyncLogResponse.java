package com.mercury.backend.admin.dto;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import com.mercury.backend.global.config.TimeConfig;
import com.mercury.backend.sync.domain.DataSyncLog;
import com.mercury.backend.sync.domain.SyncStatus;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;

/*
 * [8.2] 수집 기록 한 줄 (API-ADM-02). 칸 이름은 승은 mock(frontend/src/mocks/syncLogs.js)과 같게
 * stale = 2시간 넘게 RUNNING (서버가 꺼졌던 것, 11/9 D2) → 화면 "확인 필요". 서버가 계산해서 줌
 */
public record AdminSyncLogResponse(
        Long id,
        SyncType syncType,
        TriggerType triggerType,
        Long triggeredBy,          // 수동 실행한 관리자 번호 (자동이면 null)
        SyncStatus status,
        boolean stale,
        OffsetDateTime startedAt,  // "2026-11-30T04:30:00+09:00"
        OffsetDateTime endedAt,    // 아직 도는 중이면 null
        int retryCount,
        int receivedCount,
        int savedCount,
        int fixedCount,
        int excludedCount,
        int deactivatedCount,
        int parseFailCount,
        String detail,
        String errorMessage) {

    public static AdminSyncLogResponse from(DataSyncLog l, LocalDateTime now) {
        return new AdminSyncLogResponse(
                l.getId(), l.getSyncType(), l.getTriggerType(), l.getTriggeredBy(), l.getStatus(),
                l.isStale(now),
                seoul(l.getStartedAt()), seoul(l.getEndedAt()),
                l.getRetryCount(), l.getReceivedCount(), l.getSavedCount(), l.getFixedCount(),
                l.getExcludedCount(), l.getDeactivatedCount(), l.getParseFailCount(),
                l.getDetail(), l.getErrorMessage());
    }

    /* DB의 LocalDateTime(서울 시각) → +09:00 붙은 시각. null이면 null */
    static OffsetDateTime seoul(LocalDateTime t) {
        return t == null ? null : t.atZone(TimeConfig.SEOUL).toOffsetDateTime();
    }
}
