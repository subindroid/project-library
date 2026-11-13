package com.mercury.backend.auth.service;

import java.util.regex.Pattern;

/*
 * 비밀번호 모양 (MEM-01 ⑥): 8자 이상, 영문과 숫자가 둘 다 들어 있어야 함
 * 64자까지만 받는 이유 [제안]: BCrypt는 72바이트까지만 쓰고, 넘으면 Spring Security 7은 오류를 냄
 * 가입(AUTH-04)과 새 비밀번호(AUTH-12, 5.6)가 같이 씀
 */
public final class PasswordRules {

    // (?=.*[A-Za-z]) 영문이 어딘가에 하나 이상, (?=.*\d) 숫자가 하나 이상, .{8,64} 전체 8~64자
    private static final Pattern SHAPE = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,64}$");

    private PasswordRules() {
    }

    public static boolean isValid(String password) {
        return password != null && SHAPE.matcher(password).matches();
    }
}