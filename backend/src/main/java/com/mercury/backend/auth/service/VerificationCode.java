package com.mercury.backend.auth.service;

import java.security.SecureRandom;

/*
 * 인증 코드 만들기
 * - 코드: 000000~999999 중 하나. 맞히기 어렵게 SecureRandom (Random은 다음 값을 짐작할 수 있음)
 * - 해시는 VerificationCodeHasher (11/18 멘토링 #6: SHA-256 → 비밀 키 + 이메일을 섞는 HMAC)
 */
public final class VerificationCode {

    private static final SecureRandom RANDOM = new SecureRandom();

    private VerificationCode() {
    }

    /* "004821"처럼 늘 6자리 (앞자리 0도 남김) */
    public static String generate() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }
}
