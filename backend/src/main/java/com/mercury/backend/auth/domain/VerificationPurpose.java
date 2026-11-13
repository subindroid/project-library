package com.mercury.backend.auth.domain;

/* email_verification.purpose: 인증 코드를 어디에 쓰나 */
public enum VerificationPurpose {
    SIGNUP,          // 이메일 가입
    PASSWORD_RESET   // 비밀번호 찾기
}