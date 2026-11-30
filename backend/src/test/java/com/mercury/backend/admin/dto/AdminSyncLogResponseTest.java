package com.mercury.backend.admin.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.mercury.backend.sync.domain.DataSyncLog;
import com.mercury.backend.sync.domain.SyncType;
import com.mercury.backend.sync.domain.TriggerType;

/* [8.2] 수집 기록 한 줄 응답: +09:00 시각, 2시간 넘은 RUNNING = stale */
class AdminSyncLogResponseTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 11, 30, 4, 30);

    @Test
    void 시각에_09시간대가_붙는다() {
        DataSyncLog log = DataSyncLog.start(SyncType.LIBRARY_SMALL, TriggerType.SCHEDULED, null, START);

        AdminSyncLogResponse res = AdminSyncLogResponse.from(log, START.plusMinutes(1));

        assertThat(res.startedAt().toString()).isEqualTo("2026-11-30T04:30+09:00");
        assertThat(res.endedAt()).isNull();     // 아직 도는 중
        assertThat(res.stale()).isFalse();
    }

    @Test
    void 두시간_넘게_도는_중이면_stale() {
        DataSyncLog log = DataSyncLog.start(SyncType.POPULAR, TriggerType.MANUAL, 1L, START);

        AdminSyncLogResponse res = AdminSyncLogResponse.from(log, START.plusHours(3));

        assertThat(res.stale()).isTrue();
        assertThat(res.triggeredBy()).isEqualTo(1L);
    }

    @Test
    void 실패하면_원인과_끝난_시각이_보인다() {
        DataSyncLog log = DataSyncLog.start(SyncType.EVENT, TriggerType.SCHEDULED, null, START);
        log.fail(2, 0, "ERROR-500", START.plusMinutes(1));

        AdminSyncLogResponse res = AdminSyncLogResponse.from(log, START.plusHours(3));

        assertThat(res.stale()).isFalse();      // 끝난 기록은 stale 아님
        assertThat(res.errorMessage()).isEqualTo("ERROR-500");
        assertThat(res.retryCount()).isEqualTo(2);
        assertThat(res.endedAt().toString()).isEqualTo("2026-11-30T04:31+09:00");
    }
}
