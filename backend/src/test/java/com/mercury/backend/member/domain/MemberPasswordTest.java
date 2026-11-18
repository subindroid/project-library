package com.mercury.backend.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/* 비밀번호 찾기로 새 비밀번호 저장 (API-AUTH-12) */
class MemberPasswordTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 11, 18, 14, 0, 0);

    @Test
    void 새_비밀번호로_바뀌고_잠금도_풀린다() {
        Member m = Member.createLocal("reader@example.com", "{bcrypt}old", "책읽는호롱이",
                Gender.FEMALE, AgeGroup.TWENTIES, true, now);
        for (int i = 0; i < 5; i++) {
            m.recordLoginFailure(now);                     // 5번 틀려서 5분 잠김
        }
        assertThat(m.isLocked(now)).isTrue();

        m.changePassword("{bcrypt}new");

        assertThat(m.getPassword()).isEqualTo("{bcrypt}new");
        assertThat(m.isLocked(now)).isFalse();             // 바로 로그인할 수 있음
        assertThat(m.getFailedLoginCount()).isZero();
        assertThat(m.getLockedUntil()).isNull();
    }
}