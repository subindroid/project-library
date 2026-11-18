package com.mercury.backend.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.mercury.backend.auth.domain.VerificationPurpose;

/* 인증 코드 HMAC + 비밀번호 BCrypt salt 확인 (멘토링 #6 피드백 ①) */
class VerificationCodeHasherTest {

    // 테스트용 키 (진짜 키 아님). 32바이트를 Base64로
    private static final String TEST_SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    private final VerificationCodeHasher hasher = new VerificationCodeHasher(TEST_SECRET);

    @Test
    void 해시는_64글자이고_같은_코드면_맞다() {
        String hash = hasher.hash(VerificationPurpose.SIGNUP, "reader@example.com", "482913");

        assertThat(hash).hasSize(64);
        assertThat(hasher.matches(VerificationPurpose.SIGNUP, "reader@example.com", "482913", hash)).isTrue();
        assertThat(hasher.matches(VerificationPurpose.SIGNUP, "reader@example.com", "482914", hash)).isFalse();
    }

    @Test
    void 같은_코드라도_이메일이나_용도가_다르면_해시가_다르다() {
        String a = hasher.hash(VerificationPurpose.SIGNUP, "a@example.com", "482913");
        String b = hasher.hash(VerificationPurpose.SIGNUP, "b@example.com", "482913");
        String c = hasher.hash(VerificationPurpose.PASSWORD_RESET, "a@example.com", "482913");

        assertThat(a).isNotEqualTo(b).isNotEqualTo(c);
        // 다른 사람 코드로는 통과 못 함
        assertThat(hasher.matches(VerificationPurpose.SIGNUP, "b@example.com", "482913", a)).isFalse();
    }

    @Test
    void 키가_다르면_같은_입력이라도_해시가_다르다() {
        VerificationCodeHasher other = new VerificationCodeHasher(
                Base64.getEncoder().encodeToString("another-test-key-32-bytes-long!!".getBytes()));

        assertThat(other.hash(VerificationPurpose.SIGNUP, "a@example.com", "482913"))
                .isNotEqualTo(hasher.hash(VerificationPurpose.SIGNUP, "a@example.com", "482913"));
    }

    @Test
    void 키를_안_주면_임시_키로_만들어도_동작한다() {
        VerificationCodeHasher noKey = new VerificationCodeHasher("");
        String hash = noKey.hash(VerificationPurpose.SIGNUP, "a@example.com", "000001");

        assertThat(noKey.matches(VerificationPurpose.SIGNUP, "a@example.com", "000001", hash)).isTrue();
    }

    @Test
    void 비밀번호_BCrypt는_이미_salt가_들어_있다() {
        PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

        String first = encoder.encode("book2026");
        String second = encoder.encode("book2026");

        // 같은 비밀번호인데 저장값이 다름 = 매번 다른 salt
        assertThat(first).isNotEqualTo(second);
        // 모양: {bcrypt}$2a$10$ + salt 22글자 + 해시 31글자
        assertThat(first).startsWith("{bcrypt}$2a$10$").hasSize("{bcrypt}".length() + 60);
        // 그래도 둘 다 원래 비밀번호와 맞음 (salt가 저장값 안에 있어서)
        assertThat(encoder.matches("book2026", first)).isTrue();
        assertThat(encoder.matches("book2026", second)).isTrue();
    }
}
