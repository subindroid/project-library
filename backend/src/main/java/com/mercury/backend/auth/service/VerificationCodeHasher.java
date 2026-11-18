package com.mercury.backend.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.mercury.backend.auth.domain.VerificationPurpose;

import lombok.extern.slf4j.Slf4j;

/*
 * 인증 코드 해시 (멘토링 #6 피드백 ①, 11/18)
 *
 * 전: SHA-256(코드)            → 6자리라 경우의 수가 100만 개뿐. DB가 새면 100만 번 계산(1초 안)으로 코드가 나옴
 * 후: HMAC-SHA256(비밀 키, 용도:이메일:코드)
 *   - 비밀 키(pepper): DB에 없는 값. DB만 새어서는 계산을 시작할 수도 없음
 *   - 용도:이메일 (salt 역할): 줄마다 다름 → 같은 코드라도 이메일이 다르면 해시가 다름
 *   - 결과는 여전히 64글자(16진수) → DB 칸 CHAR(64) 그대로, schema.sql 안 바꿈
 *
 * 비밀 키는 app.auth.code-secret (.env의 VERIFICATION_CODE_SECRET)
 *   - 비어 있으면 서버가 켜질 때 무작위로 하나 만듦 → 서버를 다시 켜면 그 전에 보낸 코드는 안 맞음
 *     (코드는 10분만 쓰니까 개발·서버 1대에서는 괜찮음 [제안])
 */
@Slf4j
@Component
public class VerificationCodeHasher {

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    public VerificationCodeHasher(@Value("${app.auth.code-secret:}") String secret) {
        byte[] keyBytes;
        if (secret == null || secret.isBlank()) {
            keyBytes = new byte[32];                       // 32바이트 = 256비트
            new SecureRandom().nextBytes(keyBytes);
            log.warn("app.auth.code-secret이 비어 있어 임시 키를 만들었어요. 서버를 다시 켜면 그 전에 보낸 인증 코드는 안 맞아요.");
        } else {
            keyBytes = Base64.getDecoder().decode(secret.trim());   // .env에는 Base64 글자로 넣음
        }
        this.key = new SecretKeySpec(keyBytes, ALGORITHM);
    }

    /* (SIGNUP, "reader@example.com", "482913") → "9c1e...(64글자)" */
    public String hash(VerificationPurpose purpose, String email, String code) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);          // Mac은 여러 요청이 같이 쓰면 안 돼서 매번 새로
            mac.init(key);
            String message = purpose.name() + ":" + email + ":" + code;
            byte[] bytes = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256을 쓸 수 없어요", e);   // 자바에 늘 있어서 실제로는 안 남
        }
    }

    /* 입력한 코드가 저장된 해시와 같은가. 비교 시간이 글자마다 달라지지 않게 MessageDigest.isEqual */
    public boolean matches(VerificationPurpose purpose, String email, String code, String savedHash) {
        if (code == null || savedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(
                hash(purpose, email, code).getBytes(StandardCharsets.UTF_8),
                savedHash.getBytes(StandardCharsets.UTF_8));
    }
}
