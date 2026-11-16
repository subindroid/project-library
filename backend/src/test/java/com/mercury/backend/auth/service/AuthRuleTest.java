package com.mercury.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/* 이메일·비밀번호 모양, 인증 코드 만들기·해시 테스트 */
class AuthRulesTest {

    @Test
    void 이메일은_공백_빼고_소문자로_맞춘다() {
        assertThat(EmailRules.normalize("  Reader@Example.COM ")).isEqualTo("reader@example.com");
    }

    @Test
    void 이메일_모양() {
        assertThat(EmailRules.isValid("reader@example.com")).isTrue();
        assertThat(EmailRules.isValid("reader@example")).isFalse();      // 점(.) 없음
        assertThat(EmailRules.isValid("reader example.com")).isFalse();  // @ 없음
        assertThat(EmailRules.isValid(null)).isFalse();
    }

    @Test
    void 비밀번호는_8자_이상_영문과_숫자() {
        assertThat(PasswordRules.isValid("book2026!")).isTrue();
        assertThat(PasswordRules.isValid("book2026")).isTrue();
        assertThat(PasswordRules.isValid("bk2026")).isFalse();      // 6자
        assertThat(PasswordRules.isValid("abcdefgh")).isFalse();    // 숫자 없음
        assertThat(PasswordRules.isValid("12345678")).isFalse();    // 영문 없음
        assertThat(PasswordRules.isValid("a1".repeat(33))).isFalse(); // 66자
    }

    @Test
    void 코드는_늘_숫자_6자리() {
        for (int i = 0; i < 1000; i++) {
            assertThat(VerificationCode.generate()).matches("\\d{6}");
        }
    }

    @Test
    void 해시는_64글자이고_같은_코드면_맞다() {
        String hash = VerificationCode.hash("482913");
        assertThat(hash).hasSize(64);
        assertThat(VerificationCode.matches("482913", hash)).isTrue();
        assertThat(VerificationCode.matches("482914", hash)).isFalse();
    }
}