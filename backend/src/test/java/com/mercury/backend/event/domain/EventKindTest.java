package com.mercury.backend.event.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/* [6.3] 행사/프로그램 구분: 시작일·끝나는 날 둘 다 세서 14일 이하면 EVENT */
class EventKindTest {

    private static final LocalDate D = LocalDate.of(2026, 11, 1);

    @Test
    void 하루짜리는_행사() {
        assertThat(EventKind.of(D, D)).isEqualTo(EventKind.EVENT);                 // 1일
    }

    @Test
    void 열나흘까지는_행사() {
        assertThat(EventKind.of(D, D.plusDays(13))).isEqualTo(EventKind.EVENT);    // 11/1~11/14 = 14일
    }

    @Test
    void 보름부터는_프로그램() {
        assertThat(EventKind.of(D, D.plusDays(14))).isEqualTo(EventKind.PROGRAM);  // 11/1~11/15 = 15일
    }
}
