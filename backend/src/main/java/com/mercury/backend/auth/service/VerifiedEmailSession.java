package com.mercury.backend.auth.service;

import com.mercury.backend.auth.domain.VerificationPurpose;

import jakarta.servlet.http.HttpSession;

/*
 * "이 브라우저가 인증을 끝낸 이메일"을 세션에 적어 두고 꺼내기 (API v2 AUTH-11 제안)
 * 왜: 가입 마무리(AUTH-04) 요청의 email만 믿으면, 남이 인증한 이메일을 적어서 가입할 수 있음
 *     → 코드를 맞힌 그 브라우저(세션)만 그 이메일로 가입하게
 * 세션 칸 이름: VERIFIED_EMAIL_SIGNUP, VERIFIED_EMAIL_PASSWORD_RESET
 */
public final class VerifiedEmailSession {

    private static final String PREFIX = "VERIFIED_EMAIL_";

    private VerifiedEmailSession() {
    }

    public static void save(HttpSession session, VerificationPurpose purpose, String email) {
        session.setAttribute(PREFIX + purpose.name(), email);
    }

    /* 없으면 null */
    public static String get(HttpSession session, VerificationPurpose purpose) {
        return (String) session.getAttribute(PREFIX + purpose.name());
    }

    public static void clear(HttpSession session, VerificationPurpose purpose) {
        session.removeAttribute(PREFIX + purpose.name());
    }
}