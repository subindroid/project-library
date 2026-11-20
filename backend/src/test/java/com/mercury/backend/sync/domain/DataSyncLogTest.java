package com.mercury.backend.sync.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/* [5.2b] 2시간 넘은 RUNNING은 "멈춘 것"으로 봄 (11/9 결정 D2) */
class DataSyncLogTest {

    private final LocalDateTime start = LocalDateTime.of(2026, 11, 23, 4, 0);

    @Test
    void 두시간_안이면_아직_도는_중() {
        DataSyncLog log = DataSyncLog.start(SyncType.LIBRARY_PUBLIC, TriggerType.SCHEDULED, null, start);

        assertThat(log.isStale(start.plusMinutes(119))).isFalse();
    }

    @Test
    void 두시간이_넘으면_멈춘_것() {
        DataSyncLog log = DataSyncLog.start(SyncType.LIBRARY_PUBLIC, TriggerType.SCHEDULED, null, start);

        assertThat(log.isStale(start.plusMinutes(121))).isTrue();
    }

    @Test
    void 끝난_기록은_멈춘_것이_아님() {
        DataSyncLog log = DataSyncLog.start(SyncType.LIBRARY_PUBLIC, TriggerType.SCHEDULED, null, start);
        log.fail(0, 0, "테스트", start.plusMinutes(1));

        assertThat(log.isStale(start.plusHours(5))).isFalse();
        assertThat(log.getStatus()).isEqualTo(SyncStatus.FAILED);
    }
}
