package com.mercury.backend.auth.service;

import java.util.Locale;
import java.util.regex.Pattern;

/*
 * 이메일 모양 검사 + 저장 모양 맞추기
 * - 저장·비교는 앞뒤 공백 빼고 소문자로 [제안] → "Reader@Example.com"과 "reader@example.com"을 같은 사람으로
 * - 모양: 무엇@무엇.무엇, 100자 이하 (member.email VARCHAR(100))
 */
public final class EmailRules {

    private static final Pattern SHAPE = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private EmailRules() {
    }

    public static String normalize(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    public static boolean isValid(String email) {
        return email != null && email.length() <= 100 && SHAPE.matcher(email).matches();
    }
}