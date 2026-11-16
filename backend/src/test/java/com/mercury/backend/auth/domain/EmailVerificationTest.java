package com.mercury.backend.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/* 인증 코드 규칙 (10분, 60초, 5번) 테스트. 시각을 직접 넣어서 기다리지 않고 확인 */
class EmailVerificationTest {

    private final LocalDateTime sent = LocalDateTime.of(2026, 11, 14, 14, 0, 0);

    private EmailVerification newCode() {
        return EmailVerification.create("reader@example.com", VerificationPurpose.SIGNUP, "x".repeat(64), sent);
    }

    @Test
    void 십분_동안만_쓸_수_있다() {
        EmailVerification v = newCode();
        assertThat(v.isUsable(sent.plusMinutes(9).plusSeconds(59))).isTrue();
        assertThat(v.isUsable(sent.plusMinutes(10))).isFalse();
    }

    @Test
    void 육십초_안에는_다시_못_보낸다() {
        EmailVerification v = newCode();
        assertThat(v.canResend(sent.plusSeconds(59))).isFalse();
        assertThat(v.canResend(sent.plusSeconds(60))).isTrue();
    }

    @Test
    void 다섯_번_틀리면_못_쓴다() {
        EmailVerification v = newCode();
        for (int i = 4; i >= 1; i--) {
            assertThat(v.recordFailure()).isEqualTo(i);   // 남은 기회 4,3,2,1
        }
        assertThat(v.isUsable(sent.plusMinutes(1))).isTrue();
        assertThat(v.recordFailure()).isZero();          // 5번째
        assertThat(v.isUsable(sent.plusMinutes(1))).isFalse();
    }

    @Test
    void 다시_보내면_틀린_횟수와_인증이_처음으로() {
        EmailVerification v = newCode();
        v.recordFailure();
        v.markVerified(sent.plusMinutes(1));
        v.renew("y".repeat(64), sent.plusMinutes(2));
        assertThat(v.getFailCount()).isZero();
        assertThat(v.getVerifiedAt()).isNull();
        assertThat(v.getExpiresAt()).isEqualTo(sent.plusMinutes(12));
    }

    @Test
    void 인증하고_삼십분_안인지() {
        EmailVerification v = newCode();
        assertThat(v.isVerifiedWithin(sent, Duration.ofMinutes(30))).isFalse();   // 아직 인증 안 함
        v.markVerified(sent.plusMinutes(1));
        assertThat(v.isVerifiedWithin(sent.plusMinutes(30), Duration.ofMinutes(30))).isTrue();
        assertThat(v.isVerifiedWithin(sent.plusMinutes(31), Duration.ofMinutes(30))).isFalse();
    }
}