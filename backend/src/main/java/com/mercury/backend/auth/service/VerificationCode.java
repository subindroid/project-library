package com.mercury.backend.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

/*
 * 인증 코드 만들기 + 해시
 * - 코드: 000000~999999 중 하나. 맞히기 어렵게 SecureRandom (Random은 다음 값을 짐작할 수 있음)
 * - 저장: 코드 원문 대신 SHA-256 해시 64글자 (DB가 새어 나가도 코드를 바로 못 씀)
 *   BCrypt가 아니라 SHA-256인 이유: 10분만 쓰는 6자리 코드라 느린 해시가 필요 없고, 칸이 CHAR(64)
 */
public final class VerificationCode {

    private static final SecureRandom RANDOM = new SecureRandom();

    private VerificationCode() {
    }

    /* "004821"처럼 늘 6자리 (앞자리 0도 남김) */
    public static String generate() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }

    /* "482913" → "a3f1...(64글자)" */
    public static String hash(String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(code.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256을 쓸 수 없어요", e);   // 자바에 늘 있어서 실제로는 안 남
        }
    }

    /* 입력한 코드가 저장된 해시와 같은가. 비교 시간이 글자마다 달라지지 않게 MessageDigest.isEqual */
    public static boolean matches(String code, String savedHash) {
        if (code == null || savedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(
                hash(code).getBytes(StandardCharsets.UTF_8),
                savedHash.getBytes(StandardCharsets.UTF_8));
    }
}