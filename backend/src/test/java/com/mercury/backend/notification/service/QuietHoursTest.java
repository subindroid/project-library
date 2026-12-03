package com.mercury.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalTime;

import org.junit.jupiter.api.Test;

/* [8.3] 2단계: 밤 9시~아침 9시 (경계 시각 4개가 핵심) */
class QuietHoursTest {

    @Test
    void 밤_9시부터_아침_9시_전까지만_조용() {
        assertThat(QuietHours.isQuiet(LocalTime.of(20, 59))).isFalse();
        assertThat(QuietHours.isQuiet(LocalTime.of(21, 0))).isTrue();     // 21:00 정각부터 막음
        assertThat(QuietHours.isQuiet(LocalTime.of(23, 59))).isTrue();
        assertThat(QuietHours.isQuiet(LocalTime.MIDNIGHT)).isTrue();
        assertThat(QuietHours.isQuiet(LocalTime.of(8, 59, 59))).isTrue();
        assertThat(QuietHours.isQuiet(LocalTime.of(9, 0))).isFalse();     // 09:00 정각은 보냄 (NOTI-01이 09:00에 도는 것과 같게)
        assertThat(QuietHours.isQuiet(LocalTime.NOON)).isFalse();
    }
}
