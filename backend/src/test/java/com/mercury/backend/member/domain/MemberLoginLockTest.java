package com.mercury.backend.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/* 로그인 5번 틀리면 5분 잠금 (NFR-08) */
class MemberLoginLockTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 14, 14, 0, 0);

    private Member newMember() {
        return Member.createLocal("reader@example.com", "{bcrypt}x", "책읽는호롱이",
                Gender.FEMALE, AgeGroup.TWENTIES, true, now);
    }

    @Test
    void 네_번까지는_안_잠기고_다섯_번째에_잠긴다() {
        Member m = newMember();
        for (int i = 0; i < 4; i++) {
            assertThat(m.recordLoginFailure(now)).isFalse();
        }
        assertThat(m.getFailedLoginCount()).isEqualTo(4);

        assertThat(m.recordLoginFailure(now)).isTrue();          // 5번째
        assertThat(m.getFailedLoginCount()).isZero();            // 횟수는 0으로
        assertThat(m.getLockedUntil()).isEqualTo(now.plusMinutes(5));
    }

    @Test
    void 오분이_지나면_풀린다() {
        Member m = newMember();
        for (int i = 0; i < 5; i++) {
            m.recordLoginFailure(now);
        }
        assertThat(m.isLocked(now.plusMinutes(4).plusSeconds(59))).isTrue();
        assertThat(m.isLocked(now.plusMinutes(5))).isFalse();
    }

    @Test
    void 성공하면_기록이_지워진다() {
        Member m = newMember();
        m.recordLoginFailure(now);
        m.resetLoginFailures();
        assertThat(m.getFailedLoginCount()).isZero();
        assertThat(m.getLockedUntil()).isNull();
    }

    @Test
    void 알림_동의_안_하면_알림_3개_다_꺼짐() {
        Member m = Member.createLocal("a@b.com", "{bcrypt}x", "호롱", Gender.MALE, AgeGroup.TEENS, false, now);
        assertThat(m.isPushEventEnabled()).isFalse();
        assertThat(m.isPushPopularEnabled()).isFalse();
        assertThat(m.isPushReviewEnabled()).isFalse();
        assertThat(m.getProvider()).isEqualTo(Provider.LOCAL);
        assertThat(m.getRole()).isEqualTo(Role.USER);
    }
}